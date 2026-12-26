package com.vijayabaskar.nlauncher.icons

import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

// Plain Kotlin with no Android imports: turns an app's icon into a one-colour glyph for themed
// icons, for apps that ship no monochrome layer. Pixels are ARGB ints, not premultiplied, as
// Bitmap.getPixels returns them.

/** Colour distances under this (0 to 1) are the same colour; over [INK_CONTRAST_HIGH], clearly ink. */
private const val INK_CONTRAST_LOW = 0.10f
private const val INK_CONTRAST_HIGH = 0.24f

/** Alpha under this is a shadow or a glow, not part of the mark. */
private const val SOLID_ALPHA_LOW = 0.3f
private const val SOLID_ALPHA_HIGH = 0.7f

/** A glyph must cover at least this much of the icon, or it is a speck, and at most [MAX_COVERAGE], or it is a blob. */
private const val MIN_COVERAGE = 0.012f
private const val MAX_COVERAGE = 0.5f

/** A bare logo, not a plate: its silhouette covers less than this. */
private const val BARE_LOGO_COVERAGE = 0.45f

/** Ink this strong counts towards the bounds; anything fainter is a shadow, not the mark. */
private const val BOUNDS_INK = 0.25f

/** Colours are pooled by their top 4 bits per channel to find an edge's main colour. */
private const val COLOUR_BUCKET_SHIFT = 4

/**
 * The longer side of an outline glyph, as a share of the plate. Nothing Launcher's glyphs measure
 * 0.31 to 0.46 of their plate, 0.37 in the middle, on Home, in folders and in its app list alike.
 */
private const val LINE_GLYPH_SCALE = 0.42f

/** A glyph that fills its box (a disc, a square) reads heavier, so it is drawn smaller. */
private const val SOLID_GLYPH_SCALE = 0.36f

/** How much of its box an outline glyph fills at most, and a solid one at least; between, the size slides. */
private const val LINE_FILL = 0.4f
private const val SOLID_FILL = 0.8f

private val MAX_RGB_DISTANCE = sqrt(3f)

/** Two parts of a mark this different in colour get a seam between them, so one tone does not merge them. */
private const val SEAM_CONTRAST = 0.28f

/** Colours closer than this count as one flat part of a mark. */
private const val SEAM_FLAT = 0.06f

/** How far apart, as a share of the side, two pixels are compared for a seam; also the seam's width. */
private const val SEAM_REACH = 0.014f

/** Where the ink lies, in pixels, right and bottom exclusive. */
data class GlyphBounds(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
}

/** A glyph's opacity per pixel, 0 to 1, row by row, with the box around its ink. */
class ExtractedGlyph(val width: Int, val height: Int, val alpha: FloatArray, val bounds: GlyphBounds) {
    /** How much of its own box the ink fills. */
    val fill: Float
        get() {
            var sum = 0f
            for (y in bounds.top until bounds.bottom) for (x in bounds.left until bounds.right) sum += alpha[y * width + x]
            return sum / (bounds.width * bounds.height)
        }
}

/**
 * The mark of an icon whose visible area is [foreground] over [background], or of a legacy icon
 * (no [background]) drawn alone. Ink is what stands out from what is behind it:
 *
 * 1. With layers, each foreground pixel against the background pixel under it. A light glyph on a
 *    coloured or gradient plate, or a red button with a white hole on white, comes out right.
 * 2. Against the main colour along the drawing's own edge: a foreground that paints its own plate,
 *    or a legacy icon on a plate of its own.
 * 3. The silhouette, for a bare logo with nothing behind it.
 *
 * The first that gives a glyph of a sensible size wins. Where two clearly different colours meet
 * inside the mark (a multicolour logo's petals), a thin seam keeps them apart, as a hand-drawn
 * monochrome icon would. Faint pixels (shadows, glows) are never ink, and the result is sharpened so the mark reads as one tone, not a muddy wash. Null when no
 * step finds a glyph, such as for a plain square of one colour.
 */
fun extractGlyph(foreground: IntArray, background: IntArray?, width: Int, height: Int): ExtractedGlyph? {
    require(foreground.size == width * height) { "foreground is not $width by $height" }
    require(background == null || background.size == width * height) { "background is not $width by $height" }
    val composite = if (background == null) foreground else IntArray(foreground.size) { i -> over(foreground[i], background[i]) }
    val silhouette = FloatArray(composite.size) { i -> solid(alphaOf(composite[i])) }
    val attempts = buildList<Pair<IntArray, () -> FloatArray>> {
        if (background != null) add(foreground to { againstLayer(foreground, background) })
        val bareLogo = background == null && silhouette.average() < BARE_LOGO_COVERAGE
        if (bareLogo) add(composite to { silhouette })
        add(composite to { againstEdge(composite, silhouette, width, height) })
        if (!bareLogo) add(composite to { silhouette })
    }
    for ((colours, attempt) in attempts) {
        val ink = sharpened(withSeams(attempt(), colours, width, height))
        val coverage = ink.average()
        if (coverage < MIN_COVERAGE || coverage > MAX_COVERAGE) continue
        val bounds = boundsOf(ink, width, height) ?: continue
        return ExtractedGlyph(width, height, ink, bounds)
    }
    return null
}

/** The mark in [pixels], a drawing that is all one tone, such as a monochrome layer. Null when it is empty. */
fun glyphIn(pixels: IntArray, width: Int, height: Int): ExtractedGlyph? {
    require(pixels.size == width * height) { "pixels are not $width by $height" }
    val ink = FloatArray(pixels.size) { i -> alphaOf(pixels[i]) }
    val bounds = boundsOf(ink, width, height) ?: return null
    return ExtractedGlyph(width, height, ink, bounds)
}

/** The glyph's longer side as a share of the icon's side: smaller for a solid shape, so every glyph reads at one weight. */
fun glyphScaleFor(glyph: ExtractedGlyph): Float {
    val solidity = ((glyph.fill - LINE_FILL) / (SOLID_FILL - LINE_FILL)).coerceIn(0f, 1f)
    return LINE_GLYPH_SCALE + (SOLID_GLYPH_SCALE - LINE_GLYPH_SCALE) * solidity
}

private fun againstLayer(foreground: IntArray, background: IntArray): FloatArray = FloatArray(foreground.size) { i ->
    solid(alphaOf(foreground[i])) * contrast(colourDistance(foreground[i], background[i]))
}

private fun againstEdge(composite: IntArray, silhouette: FloatArray, width: Int, height: Int): FloatArray {
    val reference = edgeColour(composite, silhouette, width, height) ?: return FloatArray(composite.size)
    return FloatArray(composite.size) { i -> silhouette[i] * contrast(colourDistance(composite[i], reference)) }
}

/**
 * The main colour of the drawing's outline: solid pixels at the image's border or next to a clear
 * one. Pooled by rough colour, then averaged within the largest pool, so anti-aliasing does not tint it.
 */
private fun edgeColour(pixels: IntArray, silhouette: FloatArray, width: Int, height: Int): Int? {
    fun isSolid(x: Int, y: Int) = x in 0 until width && y in 0 until height && silhouette[y * width + x] > 0.5f
    val pools = HashMap<Int, MutableList<Int>>()
    for (y in 0 until height) for (x in 0 until width) {
        if (!isSolid(x, y)) continue
        val onEdge = !isSolid(x - 1, y) || !isSolid(x + 1, y) || !isSolid(x, y - 1) || !isSolid(x, y + 1)
        if (!onEdge) continue
        val colour = pixels[y * width + x]
        val bucket = ((red(colour) shr COLOUR_BUCKET_SHIFT) shl 8) or
            ((green(colour) shr COLOUR_BUCKET_SHIFT) shl 4) or
            (blue(colour) shr COLOUR_BUCKET_SHIFT)
        pools.getOrPut(bucket) { mutableListOf() } += colour
    }
    val main = pools.values.maxByOrNull { pool -> pool.size } ?: return null
    return opaque(main.sumOf(::red) / main.size, main.sumOf(::green) / main.size, main.sumOf(::blue) / main.size)
}

private fun boundsOf(ink: FloatArray, width: Int, height: Int): GlyphBounds? {
    var left = width
    var top = height
    var right = -1
    var bottom = -1
    for (y in 0 until height) for (x in 0 until width) {
        if (ink[y * width + x] <= BOUNDS_INK) continue
        left = min(left, x)
        top = min(top, y)
        right = max(right, x)
        bottom = max(bottom, y)
    }
    return if (right < 0) null else GlyphBounds(left, top, right + 1, bottom + 1)
}

/**
 * [ink] with a gap wherever two filled parts of the mark meet in clearly different colours: each
 * side flat in colour for [SEAM_REACH], so a mark's anti-aliased rim, or the tip of a hole, never
 * reads as a meeting of parts.
 */
private fun withSeams(ink: FloatArray, colours: IntArray, width: Int, height: Int): FloatArray {
    val reach = max(1, (width * SEAM_REACH + 0.5f).toInt())
    val seams = BooleanArray(ink.size)
    fun inked(x: Int, y: Int) = x in 0 until width && y in 0 until height && ink[y * width + x] > 0.5f
    fun colour(x: Int, y: Int) = colours[y * width + x]
    fun meets(x: Int, y: Int, dx: Int, dy: Int): Boolean {
        val steps = (-1..2).map { step -> x + dx * step * reach to y + dy * step * reach }
        if (!steps.all { (px, py) -> inked(px, py) }) return false
        val (before, here, there, beyond) = steps.map { (px, py) -> colour(px, py) }
        val bothFlat = colourDistance(before, here) < SEAM_FLAT && colourDistance(there, beyond) < SEAM_FLAT
        return bothFlat && colourDistance(here, there) > SEAM_CONTRAST
    }
    for (y in 0 until height) for (x in 0 until width) {
        if (!inked(x, y)) continue
        if (meets(x, y, dx = 1, dy = 0)) for (step in 0..reach) seams[y * width + x + step] = true
        if (meets(x, y, dx = 0, dy = 1)) for (step in 0..reach) seams[(y + step) * width + x] = true
    }
    return FloatArray(ink.size) { i -> if (seams[i]) 0f else ink[i] }
}

/** Pushes mid tones out to clear or full, keeping a pixel or so of anti-aliasing at the edge. */
private fun sharpened(ink: FloatArray): FloatArray = FloatArray(ink.size) { i -> smoothstep(0.2f, 0.8f, ink[i]) }

private fun solid(alpha: Float): Float = smoothstep(SOLID_ALPHA_LOW, SOLID_ALPHA_HIGH, alpha)

private fun contrast(distance: Float): Float = smoothstep(INK_CONTRAST_LOW, INK_CONTRAST_HIGH, distance)

private fun colourDistance(first: Int, second: Int): Float {
    val dr = (red(first) - red(second)) / 255f
    val dg = (green(first) - green(second)) / 255f
    val db = (blue(first) - blue(second)) / 255f
    return sqrt(dr * dr + dg * dg + db * db) / MAX_RGB_DISTANCE
}

/** [top] drawn over [bottom], both unpremultiplied. */
private fun over(top: Int, bottom: Int): Int {
    val topAlpha = alphaOf(top)
    val bottomAlpha = alphaOf(bottom) * (1f - topAlpha)
    val alpha = topAlpha + bottomAlpha
    if (alpha <= 0f) return 0
    fun channel(shift: Int) = (((top shr shift and 0xFF) * topAlpha + (bottom shr shift and 0xFF) * bottomAlpha) / alpha).toInt()
    return ((alpha * 255f + 0.5f).toInt() shl 24) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
}

private fun smoothstep(edge0: Float, edge1: Float, value: Float): Float {
    val t = ((value - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun FloatArray.average(): Float = if (isEmpty()) 0f else sum() / size

private fun alphaOf(colour: Int): Float = (colour ushr 24) / 255f
private fun red(colour: Int): Int = colour shr 16 and 0xFF
private fun green(colour: Int): Int = colour shr 8 and 0xFF
private fun blue(colour: Int): Int = colour and 0xFF
private fun opaque(red: Int, green: Int, blue: Int): Int = (0xFF shl 24) or (red shl 16) or (green shl 8) or blue
