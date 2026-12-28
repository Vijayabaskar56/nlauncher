package com.vijayabaskar.nlauncher.icons

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.vijayabaskar.nlauncher.settings.IconSettings
import com.vijayabaskar.nlauncher.settings.IconShape
import kotlin.math.max
import kotlin.math.roundToInt

/** Lawnicons insets its own monochrome layer by 28% of the adaptive layer on each side. */
private const val BARE_GLYPH_LAYER_SIDE = 1f - 2 * 0.28f

/** A monochrome layer or a pack's foreground is drawn over the whole adaptive layer. */
private const val WHOLE_LAYER_SIDE = 1f

/** Android's own launcher puts legacy icons on white, the background they were designed against. */
private const val LEGACY_PLATE_ARGB = Color.WHITE
private const val PERCENT = 100f

/** An icon ready to draw: either the two layers of an adaptive icon or a single legacy drawable. */
internal sealed interface IconArt {
    class Adaptive(val drawable: AdaptiveIconDrawable) : IconArt

    class Legacy(val drawable: Drawable) : IconArt
}

internal fun Drawable.toArt(): IconArt = if (this is AdaptiveIconDrawable) IconArt.Adaptive(this) else IconArt.Legacy(this)

/** Turns drawables into the bitmaps the launcher shows. Every call draws into a new bitmap. */
internal object IconPainter {
    /** The drawable's monochrome layer, sized and tinted on a plate. Null below Android 13, or when it has none or an empty one. */
    fun monochromeArt(drawable: Drawable, style: IconStyle): IconArt? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || drawable !is AdaptiveIconDrawable) return null
        val monochrome = drawable.monochrome ?: return null
        return sizedGlyph(monochrome, WHOLE_LAYER_SIDE, style)
    }

    /**
     * A drawable from a themed pack, whose icons are all glyphs meant to be tinted. Below Android 13
     * the monochrome layer is not read, so the foreground layer, then the whole drawable, stand in.
     */
    fun themedPackArt(drawable: Drawable, style: IconStyle): IconArt {
        monochromeArt(drawable, style)?.let { return it }
        val foreground = (drawable as? AdaptiveIconDrawable)?.foreground
        foreground?.let { layer -> sizedGlyph(layer, WHOLE_LAYER_SIDE, style) }?.let { return it }
        return glyphArt(drawable, style)
    }

    /** A bare monochrome glyph, sized, tinted and centred on a plate; an empty one leaves the plate bare. */
    fun glyphArt(glyph: Drawable, style: IconStyle): IconArt =
        sizedGlyph(glyph, BARE_GLYPH_LAYER_SIDE, style) ?: plate(tinted(glyph, style.themedForegroundArgb), style)

    private fun sizedGlyph(drawing: Drawable, shippedSide: Float, style: IconStyle): IconArt? {
        val tinted = tinted(drawing, style.themedForegroundArgb)
        val glyph = GlyphMeter.measure(tinted) ?: return null
        return plate(PlacedDrawable(tinted, placeGlyph(glyph, shippedSide)), style)
    }

    /**
     * Draws [art] at [sizePx]. [IconShape.System] draws it as the device would; any other shape clips
     * an adaptive icon's layers to the shape, and fits a legacy icon inside a plate of it.
     */
    fun render(art: IconArt, sizePx: Int, shape: IconShape): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val outline = shape.asComposeShape()
        when (art) {
            is IconArt.Adaptive -> if (outline == null) {
                art.drawable.setBounds(0, 0, sizePx, sizePx)
                art.drawable.draw(canvas)
            } else {
                drawAdaptiveInShape(canvas, art.drawable, sizePx, outline)
            }

            is IconArt.Legacy -> if (outline == null) {
                drawFitted(canvas, art.drawable, 0f, sizePx.toFloat())
            } else {
                drawLegacyOnPlate(canvas, art.drawable, sizePx, outline, shape)
            }
        }
        return bitmap
    }

    /**
     * An icon pack's look for an app it has no icon for: [base] shrunk by [scale], with [mask]'s
     * opaque pixels cut out, [upon] drawn over it and [back] drawn behind it.
     */
    fun applyTreatment(base: Drawable, sizePx: Int, scale: Float, back: Drawable?, mask: Drawable?, upon: Drawable?): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val inset = sizePx * (1f - scale) / 2f
        drawFitted(canvas, base, inset, sizePx - 2 * inset)
        mask?.let { composite(canvas, it, sizePx, PorterDuff.Mode.DST_OUT) }
        upon?.let { composite(canvas, it, sizePx, PorterDuff.Mode.SRC_OVER) }
        back?.let { composite(canvas, it, sizePx, PorterDuff.Mode.DST_OVER) }
        return bitmap
    }

    fun plate(foreground: Drawable, style: IconStyle): IconArt.Adaptive = plate(foreground, style.themedBackgroundArgb)

    fun plate(foreground: Drawable, plateArgb: Int): IconArt.Adaptive =
        IconArt.Adaptive(AdaptiveIconDrawable(ColorDrawable(plateArgb), foreground))

    /**
     * An app's own legacy icon on a white plate of the icon's shape, like Android's own launcher
     * draws one: fitted inside the largest square the shape holds, less [insetPercent] of it. With
     * [IconShape.System] the plate takes the device's mask, which may be a circle, so the icon is
     * fitted as for a circle.
     */
    fun legacyOnPlate(drawable: Drawable, shape: IconShape, insetPercent: Int): IconArt.Adaptive {
        val fitShape = if (shape == IconShape.System) IconShape.Circle else shape
        val visibleShare = inscribedSquareFraction(fitShape) * (1f - insetPercent.coerceIn(0, IconSettings.MAX_LEGACY_ICON_INSET) / PERCENT)
        return plate(FittedDrawable(drawable, visibleShare / ADAPTIVE_LAYER_SIDE), LEGACY_PLATE_ARGB)
    }

    // A colour filter rather than setTint: some drawables, such as bitmaps with their own tint
    // mode, ignore tint but every drawable honours a colour filter.
    private fun tinted(drawable: Drawable, argb: Int): Drawable = drawable.mutate().apply {
        colorFilter = PorterDuffColorFilter(argb, PorterDuff.Mode.SRC_IN)
    }

    private fun drawAdaptiveInShape(canvas: Canvas, drawable: AdaptiveIconDrawable, sizePx: Int, shape: Shape) {
        val layers = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val layerCanvas = Canvas(layers)
        val overhang = (sizePx * ADAPTIVE_LAYER_OVERHANG).roundToInt()
        for (layer in listOfNotNull(drawable.background, drawable.foreground)) {
            layer.setBounds(-overhang, -overhang, sizePx + overhang, sizePx + overhang)
            layer.draw(layerCanvas)
        }
        // Filling the outline with the layers as a shader gives anti-aliased edges; clipPath on a
        // bitmap canvas would leave them jagged.
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            shader = BitmapShader(layers, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        }
        canvas.drawPath(shapePath(shape, sizePx), paint)
        layers.recycle()
    }

    private fun drawLegacyOnPlate(canvas: Canvas, drawable: Drawable, sizePx: Int, outline: Shape, shape: IconShape) {
        val platePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = LEGACY_PLATE_ARGB }
        canvas.drawPath(shapePath(outline, sizePx), platePaint)
        val side = sizePx * inscribedSquareFraction(shape)
        drawFitted(canvas, drawable, (sizePx - side) / 2f, side)
    }

    private fun shapePath(shape: Shape, sizePx: Int): android.graphics.Path {
        val size = Size(sizePx.toFloat(), sizePx.toFloat())
        val outline = shape.createOutline(size, LayoutDirection.Ltr, Density(1f))
        return Path().apply { addOutline(outline) }.asAndroidPath()
    }

    /** Draws [drawable] centred in the square at ([offset], [offset]) of [side], keeping its aspect ratio. */
    private fun drawFitted(canvas: Canvas, drawable: Drawable, offset: Float, side: Float) {
        val width = drawable.intrinsicWidth
        val height = drawable.intrinsicHeight
        val hasIntrinsicSize = width > 0 && height > 0
        val scale = if (hasIntrinsicSize) side / max(width, height) else 1f
        val drawnWidth = if (hasIntrinsicSize) width * scale else side
        val drawnHeight = if (hasIntrinsicSize) height * scale else side
        val left = offset + (side - drawnWidth) / 2f
        val top = offset + (side - drawnHeight) / 2f
        drawable.setBounds(
            left.roundToInt(),
            top.roundToInt(),
            (left + drawnWidth).roundToInt(),
            (top + drawnHeight).roundToInt(),
        )
        drawable.draw(canvas)
    }

    private fun composite(canvas: Canvas, drawable: Drawable, sizePx: Int, mode: PorterDuff.Mode) {
        val layer = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        drawable.setBounds(0, 0, sizePx, sizePx)
        drawable.draw(Canvas(layer))
        val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply { xfermode = PorterDuffXfermode(mode) }
        canvas.drawBitmap(layer, 0f, 0f, paint)
        layer.recycle()
    }
}
