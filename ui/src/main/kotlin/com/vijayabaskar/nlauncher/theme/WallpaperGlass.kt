package com.vijayabaskar.nlauncher.theme

import android.graphics.Bitmap
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.neverEqualPolicy
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntSize
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * What Home's plates need to look like frosted glass. An app cannot blur the real wallpaper behind
 * one plate, so each plate draws its own part of [image], a small blurred copy of the wallpaper.
 * No pixel of it is darker than [darkest] or lighter than [lightest] in any channel. [dim] is the
 * "Dim wallpaper" alpha.
 */
@Immutable
data class WallpaperGlass(val image: ImageBitmap, val darkest: Color, val lightest: Color, val dim: Float = 0f)

/** The glass Home's widget plates draw, or null for their ordinary fill. */
val LocalWallpaperGlass = staticCompositionLocalOf<WallpaperGlass?> { null }

/** The copy's height in pixels. It is stretched over the screen, so the blur grows with the screen. */
const val WALLPAPER_GLASS_HEIGHT = 216

/** Box radius in the copy's pixels. Three passes read as a gaussian, about 20 dp wide on a phone. */
private const val BlurRadius = 4
private const val BlurPasses = 3

/** The blur greys colours a little; this puts the wallpaper's own strength back. */
private const val Saturation = 1.15f

/** How much of the ordinary plate's colour lies over the picture, in percent: more only where ink would not read. */
private const val BaseTintPercent = 60
private const val TintStepPercent = 2
private const val SolidPercent = 100

private const val Ink2Alpha = 0.94f
private const val Ink3Alpha = 0.88f
private const val DotOffAlpha = 0.16f
private const val NestedPlateAlpha = 0.1f

/** The glass for [wallpaper]. Slow: call it off the main thread. */
fun wallpaperGlassFrom(wallpaper: Bitmap): WallpaperGlass {
    val width = (wallpaper.width * WALLPAPER_GLASS_HEIGHT / wallpaper.height).coerceAtLeast(1)
    val small = Bitmap.createScaledBitmap(wallpaper, width, WALLPAPER_GLASS_HEIGHT, true)
    val pixels = IntArray(width * WALLPAPER_GLASS_HEIGHT)
    small.getPixels(pixels, 0, width, 0, 0, width, WALLPAPER_GLASS_HEIGHT)
    val blurred = saturate(boxBlur(pixels, width, WALLPAPER_GLASS_HEIGHT, BlurRadius, BlurPasses), Saturation)
    val image = Bitmap.createBitmap(blurred, width, WALLPAPER_GLASS_HEIGHT, Bitmap.Config.ARGB_8888)
    val (darkest, lightest) = channelRange(blurred)
    return WallpaperGlass(image.asImageBitmap(), Color(darkest), Color(lightest))
}

/** [passes] of a box blur over opaque ARGB [pixels]. Edge pixels repeat outward, so borders never darken. */
internal fun boxBlur(pixels: IntArray, width: Int, height: Int, radius: Int, passes: Int): IntArray {
    var current = pixels
    repeat(passes) {
        current = blurLines(current, lines = height, length = width, lineStride = width, step = 1, radius = radius)
        current = blurLines(current, lines = width, length = height, lineStride = 1, step = width, radius = radius)
    }
    return current
}

private fun blurLines(source: IntArray, lines: Int, length: Int, lineStride: Int, step: Int, radius: Int): IntArray {
    val blurred = IntArray(source.size)
    val window = radius * 2 + 1
    for (line in 0 until lines) {
        val start = line * lineStride
        fun at(index: Int) = source[start + index.coerceIn(0, length - 1) * step]
        var red = 0
        var green = 0
        var blue = 0
        for (index in -radius..radius) {
            val pixel = at(index)
            red += pixel.red
            green += pixel.green
            blue += pixel.blue
        }
        for (index in 0 until length) {
            blurred[start + index * step] = opaque((red + radius) / window, (green + radius) / window, (blue + radius) / window)
            val entering = at(index + radius + 1)
            val leaving = at(index - radius)
            red += entering.red - leaving.red
            green += entering.green - leaving.green
            blue += entering.blue - leaving.blue
        }
    }
    return blurred
}

private fun saturate(pixels: IntArray, amount: Float): IntArray = IntArray(pixels.size) { index ->
    val pixel = pixels[index]
    val grey = 0.213f * pixel.red + 0.715f * pixel.green + 0.072f * pixel.blue
    fun channel(value: Int) = (grey + (value - grey) * amount).roundToInt().coerceIn(0, 255)
    opaque(channel(pixel.red), channel(pixel.green), channel(pixel.blue))
}

/** The least and the most of each channel in [pixels]: whatever reads on both reads on every pixel. */
internal fun channelRange(pixels: IntArray): Pair<Int, Int> {
    fun lowest(channel: (Int) -> Int) = pixels.minOf(channel)
    fun highest(channel: (Int) -> Int) = pixels.maxOf(channel)
    return opaque(lowest { it.red }, lowest { it.green }, lowest { it.blue }) to
        opaque(highest { it.red }, highest { it.green }, highest { it.blue })
}

private val Int.red get() = this shr 16 and 0xFF
private val Int.green get() = this shr 8 and 0xFF
private val Int.blue get() = this and 0xFF

private fun opaque(red: Int, green: Int, blue: Int) = 0xFF shl 24 or (red shl 16) or (green shl 8) or blue

/**
 * The ordinary plate's colour as it lies over [glass]: thin enough for the wallpaper to show, and
 * thick enough that [ink]'s faintest text reads wherever on the wallpaper the plate is.
 */
internal fun glassTint(glass: WallpaperGlass, ink: LauncherColors): Color {
    val plate = ink.glass.copy(alpha = 1f)
    val isDarkPlate = plate.luminance() < ink.text.luminance()
    val worst = Color.Black.copy(alpha = glass.dim).compositeOver(if (isDarkPlate) glass.lightest else glass.darkest)
    val percent = (BaseTintPercent until SolidPercent step TintStepPercent).firstOrNull { percent ->
        contrastRatio(ink.text3, plate.copy(alpha = percent / 100f).compositeOver(worst)) >= MIN_TEXT_CONTRAST
    }
    return plate.copy(alpha = (percent ?: SolidPercent) / 100f)
}

/** The plate colours for content on glass, whose greys must hold on a mid tone. */
internal fun LauncherColors.onGlass(): LauncherColors = copy(
    text2 = text.copy(alpha = Ink2Alpha),
    text3 = text.copy(alpha = Ink3Alpha),
    dotOff = text.copy(alpha = DotOffAlpha),
    tile2 = text.copy(alpha = NestedPlateAlpha),
)

/**
 * A plate on Home's wallpaper in [shape]: frosted glass while [LocalWallpaperGlass] holds some, else
 * [plain]. [content] keeps its state when one gives way to the other. Read [LauncherTheme.colors]
 * inside [content], where the ink is the one that reads on the glass, and put a `clickable` inside it
 * too: outside, its press fill lies under the glass.
 */
@Composable
fun WallpaperPlate(
    shape: Shape,
    modifier: Modifier = Modifier,
    plain: Modifier = Modifier.glass(shape),
    content: @Composable BoxScope.() -> Unit,
) {
    val glass = LocalWallpaperGlass.current
    val colors = LauncherTheme.colors
    val ink = remember(glass, colors) { if (glass == null) colors else colors.onGlass() }
    Box(modifier = modifier.clip(shape).then(if (glass == null) plain else Modifier)) {
        if (glass != null) {
            val tint = remember(glass, ink) { glassTint(glass, ink) }
            Box(
                Modifier
                    .matchParentSize()
                    // Its own layer: while pages move only this redraws, not the widget's content.
                    .graphicsLayer {}
                    .wallpaperBehind(glass, tint)
                    .border(GlassHairline, colors.glassLine, shape),
            )
        }
        ProvideLauncherColors(ink) { content() }
    }
}

/**
 * Draws the part of [glass] that lies behind this node in its window, cropped to fill the window as
 * Android draws a wallpaper. The wallpaper stays put while plates move over it, so the part is found
 * again each time the node is placed.
 */
@Composable
private fun Modifier.wallpaperBehind(glass: WallpaperGlass, tint: Color): Modifier {
    // The same coordinates object comes back after every move, so equality must not skip the redraw.
    var placement by remember { mutableStateOf<LayoutCoordinates?>(null, neverEqualPolicy()) }
    return this
        .onGloballyPositioned { coordinates -> placement = coordinates }
        .drawBehind {
            val coordinates = placement?.takeIf(LayoutCoordinates::isAttached) ?: return@drawBehind
            val window = coordinates.findRootCoordinates().size
            val origin = coordinates.localToRoot(Offset.Zero)
            // Edit mode and a lift draw the plate smaller or larger; the wallpaper does not follow.
            val shownScale = (coordinates.localToRoot(Offset(size.width, 0f)).x - origin.x) / size.width
            if (!(shownScale > 0f)) return@drawBehind
            val image = glass.image
            val cover = maxOf(window.width.toFloat() / image.width, window.height.toFloat() / image.height)
            val shown = IntSize(ceil(image.width * cover).toInt(), ceil(image.height * cover).toInt())
            scale(1f / shownScale, pivot = Offset.Zero) {
                translate((window.width - shown.width) / 2f - origin.x, (window.height - shown.height) / 2f - origin.y) {
                    drawImage(image, dstSize = shown)
                }
            }
            if (glass.dim > 0f) drawRect(Color.Black, alpha = glass.dim)
            drawRect(tint)
        }
}
