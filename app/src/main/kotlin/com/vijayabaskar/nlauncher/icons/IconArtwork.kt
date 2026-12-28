package com.vijayabaskar.nlauncher.icons

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import java.time.LocalTime
import java.util.Locale
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Side, in pixels, of the visible icon the glyph is found in: the icon's own size, so the mask is
 * never scaled up and soft, within bounds that keep a small icon's marks and a scan quick.
 */
private const val MIN_GLYPH_WORK_SIDE = 144
private const val MAX_GLYPH_WORK_SIDE = 288

/** A live icon's plate and ink when themed icons are off: the white face of a stock clock. */
private const val LIVE_PLATE_ARGB = 0xFFFFFFFF.toInt()
private const val LIVE_INK_ARGB = 0xFF1B1B1B.toInt()

/** Draws [inner] centred in its bounds at [share] of their side, keeping its own aspect ratio. */
internal class FittedDrawable(private val inner: Drawable, private val share: Float) : Drawable() {
    override fun draw(canvas: Canvas) {
        val side = bounds.width() * share
        val width = inner.intrinsicWidth
        val height = inner.intrinsicHeight
        val hasSize = width > 0 && height > 0
        val scale = if (hasSize) side / max(width, height) else 1f
        val drawnWidth = if (hasSize) width * scale else side
        val drawnHeight = if (hasSize) height * scale else side
        val left = bounds.exactCenterX() - drawnWidth / 2f
        val top = bounds.exactCenterY() - drawnHeight / 2f
        inner.setBounds(left.roundToInt(), top.roundToInt(), (left + drawnWidth).roundToInt(), (top + drawnHeight).roundToInt())
        inner.draw(canvas)
    }

    override fun setAlpha(alpha: Int) = inner.setAlpha(alpha)

    override fun setColorFilter(colorFilter: ColorFilter?) {
        inner.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

/** Draws [inner] at [placement] in an adaptive layer, at its own resolution, so a vector stays sharp. */
internal class PlacedDrawable(private val inner: Drawable, private val placement: GlyphPlacement) : Drawable() {
    override fun draw(canvas: Canvas) {
        val layerSide = bounds.width()
        val side = (layerSide * placement.side).roundToInt()
        val left = bounds.left + (layerSide * placement.left).roundToInt()
        val top = bounds.top + (layerSide * placement.top).roundToInt()
        inner.setBounds(left, top, left + side, top + side)
        inner.draw(canvas)
    }

    override fun setAlpha(alpha: Int) = inner.setAlpha(alpha)

    override fun setColorFilter(colorFilter: ColorFilter?) {
        inner.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

/** Finds the mark in a one-tone drawing by drawing it once, small. */
internal object GlyphMeter {
    /** Fine enough to place a mark within half a percent, and quick to scan. */
    private const val SIDE = 192

    fun measure(drawing: Drawable): ExtractedGlyph? {
        val bitmap = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888)
        drawing.setBounds(0, 0, SIDE, SIDE)
        drawing.draw(Canvas(bitmap))
        return glyphIn(bitmap.pixels().also { bitmap.recycle() }, SIDE, SIDE)
    }
}

/** A bitmap stretched over the drawable's bounds, as an adaptive layer. */
private class BitmapLayer(private val bitmap: Bitmap) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    override fun draw(canvas: Canvas) = canvas.drawBitmap(bitmap, null, bounds, paint)

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

/** Themed art an app's icon does not ship: made from its pixels, or its initial when no mark can be found. */
internal object GeneratedThemedIcon {
    fun art(drawable: Drawable, style: IconStyle, label: String, sizePx: Int): IconArt.Adaptive {
        val side = sizePx.coerceIn(MIN_GLYPH_WORK_SIDE, MAX_GLYPH_WORK_SIDE)
        val (foreground, background) = layerPixels(drawable, side)
        val glyph = extractGlyph(foreground, background, side, side) ?: return initialArt(label, style)
        return IconPainter.plate(BitmapLayer(glyphLayer(glyph, style.themedForegroundArgb)), style)
    }

    /** The visible icon as pixels: an adaptive icon's two layers apart, a legacy icon alone. */
    private fun layerPixels(drawable: Drawable, side: Int): Pair<IntArray, IntArray?> {
        if (drawable is AdaptiveIconDrawable) {
            val overhang = (side * ADAPTIVE_LAYER_OVERHANG).roundToInt()
            fun pixelsOf(layer: Drawable?): IntArray? = layer?.let {
                val bitmap = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
                it.setBounds(-overhang, -overhang, side + overhang, side + overhang)
                it.draw(Canvas(bitmap))
                bitmap.pixels().also { bitmap.recycle() }
            }
            val foreground = pixelsOf(drawable.foreground) ?: IntArray(side * side)
            return foreground to pixelsOf(drawable.background)
        }
        val bitmap = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        FittedDrawable(drawable, share = 1f).apply { setBounds(0, 0, side, side) }.draw(Canvas(bitmap))
        return bitmap.pixels().also { bitmap.recycle() } to null
    }

    /** A whole adaptive layer with the glyph centred in its visible part, at [glyphScaleFor]'s size. */
    private fun glyphLayer(glyph: ExtractedGlyph, inkArgb: Int): Bitmap {
        val bounds = glyph.bounds
        val ink = inkArgb and 0x00FFFFFF
        val inkAlpha = inkArgb ushr 24
        val crop = IntArray(bounds.width * bounds.height) { i ->
            val x = bounds.left + i % bounds.width
            val y = bounds.top + i / bounds.width
            val alpha = (glyph.alpha[y * glyph.width + x] * inkAlpha).roundToInt().coerceIn(0, 255)
            (alpha shl 24) or ink
        }
        val cropBitmap = Bitmap.createBitmap(crop, bounds.width, bounds.height, Bitmap.Config.ARGB_8888)
        val layerSide = (glyph.width * ADAPTIVE_LAYER_SIDE).roundToInt()
        val layer = Bitmap.createBitmap(layerSide, layerSide, Bitmap.Config.ARGB_8888)
        val scale = glyphScaleFor(glyph) * glyph.width / max(bounds.width, bounds.height)
        val width = bounds.width * scale
        val height = bounds.height * scale
        val target = RectF((layerSide - width) / 2f, (layerSide - height) / 2f, (layerSide + width) / 2f, (layerSide + height) / 2f)
        Canvas(layer).drawBitmap(cropBitmap, null, target, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        cropBitmap.recycle()
        return layer
    }

    private fun initialArt(label: String, style: IconStyle): IconArt.Adaptive =
        IconPainter.plate(InitialDrawable(label, style.themedForegroundArgb), style)
}

/** An app's first letter, for a themed icon when its own icon has no mark to take. */
private class InitialDrawable(label: String, inkArgb: Int) : Drawable() {
    private val letter = label.trim().firstOrNull()?.uppercase(Locale.getDefault()) ?: "?"
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = inkArgb
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }

    override fun draw(canvas: Canvas) {
        val visible = bounds.width() / ADAPTIVE_LAYER_SIDE
        paint.textSize = visible * INITIAL_SHARE
        val bounds = Rect().also { paint.getTextBounds(letter, 0, letter.length, it) }
        canvas.drawText(letter, this.bounds.exactCenterX(), this.bounds.exactCenterY() - bounds.exactCenterY(), paint)
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    private companion object {
        /** Text size; a capital is about seven tenths of it, the size of the glyphs around it. */
        const val INITIAL_SHARE = 0.54f
    }
}

/** The clock app's and calendar app's icons, drawn for the moment they are asked for. */
internal object LiveIconArt {
    /** A themed clock's face shrinks to about half the plate, near the glyphs beside it; its dots still show. */
    private const val THEMED_CLOCK_SHARE = 0.7f

    fun clock(time: LocalTime, style: IconStyle): IconArt.Adaptive {
        val (plate, ink) = colours(style)
        val share = if (style.settings.themedIcons) THEMED_CLOCK_SHARE else 1f
        return IconPainter.plate(ClockFaceDrawable(clockHands(time), ink, share), plate)
    }

    fun calendar(face: CalendarFace, style: IconStyle, dayTypeface: Typeface?): IconArt.Adaptive {
        val (plate, ink) = colours(style)
        return IconPainter.plate(CalendarFaceDrawable(face, ink, dayTypeface), plate)
    }

    /** Theme colours with themed icons on, so it sits among the others; otherwise a stock white face. */
    private fun colours(style: IconStyle): Pair<Int, Int> = if (style.settings.themedIcons) {
        style.themedBackgroundArgb to style.themedForegroundArgb
    } else {
        LIVE_PLATE_ARGB to LIVE_INK_ARGB
    }
}

/** Twelve dots and two hands, over [share] of the visible middle of an adaptive layer. */
private class ClockFaceDrawable(private val hands: ClockHands, inkArgb: Int, private val share: Float) : Drawable() {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = inkArgb }
    private val hand = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = inkArgb
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    override fun draw(canvas: Canvas) {
        val radius = bounds.width() / ADAPTIVE_LAYER_SIDE / 2f * share
        val cx = bounds.exactCenterX()
        val cy = bounds.exactCenterY()
        for (hour in 0 until HOURS) {
            val angle = Math.toRadians(hour * DEGREES_PER_HOUR.toDouble())
            val dot = if (hour % QUARTER == 0) QUARTER_DOT else HOUR_DOT
            fill.alpha = if (hour % QUARTER == 0) OPAQUE else HOUR_DOT_ALPHA
            canvas.drawCircle(cx + (sin(angle) * DOT_RING * radius).toFloat(), cy - (cos(angle) * DOT_RING * radius).toFloat(), dot * radius, fill)
        }
        fill.alpha = OPAQUE
        drawHand(canvas, cx, cy, hands.hourDegrees, HOUR_HAND * radius, HOUR_WIDTH * radius)
        drawHand(canvas, cx, cy, hands.minuteDegrees, MINUTE_HAND * radius, MINUTE_WIDTH * radius)
        canvas.drawCircle(cx, cy, HUB * radius, fill)
    }

    private fun drawHand(canvas: Canvas, cx: Float, cy: Float, degrees: Float, length: Float, width: Float) {
        val angle = Math.toRadians(degrees.toDouble())
        hand.strokeWidth = width
        canvas.drawLine(cx, cy, cx + (sin(angle) * length).toFloat(), cy - (cos(angle) * length).toFloat(), hand)
    }

    override fun setAlpha(alpha: Int) {
        fill.alpha = alpha
        hand.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        fill.colorFilter = colorFilter
        hand.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    private companion object {
        const val HOURS = 12
        const val QUARTER = 3
        const val DEGREES_PER_HOUR = 30f
        const val OPAQUE = 255
        const val HOUR_DOT_ALPHA = 150

        // Shares of the visible radius.
        const val DOT_RING = 0.66f
        const val HOUR_DOT = 0.042f
        const val QUARTER_DOT = 0.062f
        const val HOUR_HAND = 0.36f
        const val HOUR_WIDTH = 0.095f
        const val MINUTE_HAND = 0.54f
        const val MINUTE_WIDTH = 0.07f
        const val HUB = 0.075f
    }
}

/** The short weekday over the day of the month, in the visible middle of an adaptive layer. */
private class CalendarFaceDrawable(private val face: CalendarFace, inkArgb: Int, dayTypeface: Typeface?) : Drawable() {
    private val weekday = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = inkArgb
        alpha = WEEKDAY_ALPHA
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
        letterSpacing = WEEKDAY_TRACKING
    }
    private val day = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = inkArgb
        typeface = dayTypeface ?: Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }

    override fun draw(canvas: Canvas) {
        val visible = bounds.width() / ADAPTIVE_LAYER_SIDE
        val cx = bounds.exactCenterX()
        val cy = bounds.exactCenterY()
        weekday.textSize = visible * WEEKDAY_SIZE
        canvas.drawText(face.weekday, cx, cy - visible * WEEKDAY_RISE, weekday)
        day.textSize = visible * DAY_SIZE
        val glyph = Rect().also { day.getTextBounds(face.day, 0, face.day.length, it) }
        canvas.drawText(face.day, cx, cy + visible * DAY_DROP - glyph.exactCenterY(), day)
    }

    override fun setAlpha(alpha: Int) {
        weekday.alpha = alpha * WEEKDAY_ALPHA / FULL_ALPHA
        day.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        weekday.colorFilter = colorFilter
        day.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    private companion object {
        const val FULL_ALPHA = 255
        const val WEEKDAY_ALPHA = 190
        const val WEEKDAY_TRACKING = 0.08f

        // Shares of the visible side.
        const val WEEKDAY_SIZE = 0.13f
        const val WEEKDAY_RISE = 0.17f
        const val DAY_SIZE = 0.36f
        const val DAY_DROP = 0.08f
    }
}

private fun Bitmap.pixels(): IntArray = IntArray(width * height).also { getPixels(it, 0, width, 0, 0, width, height) }
