package com.vijayabaskar.nlauncher.notes

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.Spannable
import android.text.Spanned
import android.text.TextPaint
import android.text.style.CharacterStyle
import android.text.style.LeadingMarginSpan
import android.text.style.LineBackgroundSpan
import android.text.style.LineHeightSpan
import android.text.style.MetricAffectingSpan
import android.text.style.ReplacementSpan
import android.text.style.UpdateAppearance
import android.text.style.UpdateLayout
import com.vijayabaskar.nlauncher.notes.text.LineKind
import com.vijayabaskar.nlauncher.notes.text.Mark
import com.vijayabaskar.nlauncher.notes.text.NoteDoc
import com.vijayabaskar.nlauncher.notes.text.Style
import com.vijayabaskar.nlauncher.notes.text.pieces
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2_GLYPH_STROKE
import com.vijayabaskar.nlauncher.ui.components.toAndroidPath
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Everything the words are drawn with, in pixels and colour ints. A change draws the whole note again.
 * [size] and [row] are the usual text size and line height, before [scale].
 */
internal data class NoteLook(
    val text: Int,
    val quiet: Int,
    val faint: Int,
    val plate: Int,
    val marked: Int,
    val inverse: Int,
    val onInverse: Int,
    val regular: Typeface,
    val medium: Typeface,
    val bold: Typeface,
    val mono: Typeface,
    val size: Float,
    val row: Float,
    val density: Float,
    val pageWidth: Int,
    val missingPicture: String,
    /** What a picture without a description is called. */
    val picture: String = "",
    val scale: Float = 1f,
) {
    val textSize: Float get() = size * scale
    val lineHeight: Float get() = row * scale
    val padSide: Int get() = dp(18f).toInt()
    val padTop: Int get() = dp(24f).toInt()

    /** Room for the foot, which covers the last words otherwise. */
    val padBottom: Int get() = dp(72f).toInt()

    /** How wide the words may be. */
    val wordsWidth: Int get() = (pageWidth - 2 * padSide).coerceAtLeast(1)

    private val metrics: Paint.FontMetrics by lazy {
        Paint().apply {
            typeface = regular
            textSize = 100f
        }.fontMetrics
    }

    fun dp(value: Float): Float = value * density

    fun textSizeOf(kind: LineKind): Float = textSize * when ((kind as? LineKind.Heading)?.level) {
        null -> 1f
        1 -> 1.45f
        2 -> 1.22f
        else -> 1.06f
    }

    fun rowHeightOf(kind: LineKind): Float = when ((kind as? LineKind.Heading)?.level) {
        1 -> textSizeOf(kind) * 1.3f
        2 -> textSizeOf(kind) * 1.35f
        else -> lineHeight
    }

    /** The least a line takes, which gives a heading of one row more room under it. */
    fun lineMinimum(kind: LineKind): Float = if (kind is LineKind.Heading) textSizeOf(kind) * 1.5f else 0f

    fun ascent(textSize: Float): Float = metrics.ascent * textSize / 100

    fun descent(textSize: Float): Float = metrics.descent * textSize / 100

    /** Where the middle of a row is from its baseline: above it, so negative. */
    fun middle(textSize: Float): Float = (ascent(textSize) + descent(textSize)) / 2

    /** Where a list item's mark starts. Its words come [MARK] later. */
    fun markIndent(level: Int): Int = dp(28f * level).toInt()

    fun itemIndent(level: Int): Int = markIndent(level) + dp(MARK).toInt()

    companion object {
        /** The room a list mark takes, in dp. */
        const val MARK = 32f
    }
}

/** One of ours, taken off when its line is styled again. The keyboard's own spans stay. */
internal interface NoteSpan

/** Words on a plate, which [drawPlates] draws under the text. */
internal interface PlateSpan {
    val plate: Int?

    /** In dp. */
    val corner: Float
}

/**
 * Styles line [index] of [doc] in [target], which holds the same text with a line break after each line. How far
 * it stands from its neighbours depends on what those are.
 */
internal fun styleLine(target: Spannable, doc: NoteDoc, index: Int, look: NoteLook, pictures: NotePictures) {
    val line = doc.lines[index]
    val start = doc.startOf(index)
    // With the line break, so that an empty line has something to carry its look.
    val end = doc.endOf(index) + 1
    target.getSpans(start, end, NoteSpan::class.java).forEach { span ->
        // A neighbour's spans touch this line's ends.
        if (target.getSpanStart(span) in start until end) target.removeSpan(span)
    }
    val kind = line.kind
    if (kind is LineKind.Image) {
        target.setSpan(PictureSpan(kind, look, pictures), start, start + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        return
    }
    val isFirst = !kind.joins(doc.lines.getOrNull(index - 1)?.kind)
    val isLast = !kind.joins(doc.lines.getOrNull(index + 1)?.kind)
    target.setSpan(RowSpan(kind, look, isFirst, isLast), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    if (kind != LineKind.Text && kind !is LineKind.Heading) {
        target.setSpan(LineSpan(kind, line.level, look, isFirst, isLast), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
    var at = start
    val pieces = line.pieces().ifEmpty { listOf("" to Style.Plain) }
    pieces.forEachIndexed { position, (words, style) ->
        val until = if (position == pieces.lastIndex) end else at + words.length
        if (style != Style.Plain || kind is LineKind.Heading || kind is LineKind.Code || kind == LineKind.Quote || kind == LineKind.Task(true)) {
            target.setSpan(WordsSpan(kind, style, look), at, until, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        at = until
    }
}

/** Whether a line of this kind and a neighbour are one quote, or one block of code. */
private fun LineKind.joins(neighbour: LineKind?): Boolean = (this == LineKind.Quote || this is LineKind.Code) && this == neighbour

/** The room over and under a line, in dp. */
private fun roomOver(kind: LineKind, isFirst: Boolean): Float = when (kind) {
    LineKind.Heading(2) -> 12f
    is LineKind.Heading -> if (kind.level == 1) 2f else 8f
    LineKind.Quote -> if (isFirst) 8f else 2f
    is LineKind.Code -> if (isFirst) CODE_MARGIN + CODE_PADDING else 0f
    else -> 2f
}

private fun roomUnder(kind: LineKind, isLast: Boolean): Float = when (kind) {
    LineKind.Heading(1) -> 8f
    LineKind.Quote -> if (isLast) 8f else 2f
    is LineKind.Code -> if (isLast) CODE_MARGIN + CODE_PADDING else 0f
    else -> 2f
}

private const val CODE_MARGIN = 10f
private const val CODE_PADDING = 10f
private const val CODE_SIDE = 14f
private const val QUOTE_MARGIN = 8f

/** Makes every row of a line as high as it should be, whatever its letters, with the line's room over and under it. */
private class RowSpan(kind: LineKind, look: NoteLook, isFirst: Boolean, isLast: Boolean) : LineHeightSpan, UpdateLayout, NoteSpan {
    private val over = look.dp(roomOver(kind, isFirst)).roundToInt()
    private val under = look.dp(roomUnder(kind, isLast)).roundToInt()
    private val height = look.rowHeightOf(kind).roundToInt()
    private val minimum = look.lineMinimum(kind).roundToInt()
    private val ascent = (look.middle(look.textSizeOf(kind)) - height / 2f).roundToInt()

    override fun chooseHeight(text: CharSequence, start: Int, end: Int, spanTop: Int, top: Int, metrics: Paint.FontMetricsInt) {
        val spanned = text as Spanned
        metrics.ascent = ascent
        metrics.descent = ascent + height
        val isFirstRow = start == spanned.getSpanStart(this)
        val isLastRow = end >= spanned.getSpanEnd(this)
        if (isFirstRow && isLastRow) metrics.descent += (minimum - height).coerceAtLeast(0)
        if (isFirstRow) metrics.ascent -= over
        if (isLastRow) metrics.descent += under
        metrics.top = metrics.ascent
        metrics.bottom = metrics.descent
    }
}

/** How a run of words looks, from its line and its marks together. */
private class WordsSpan(private val kind: LineKind, private val style: Style, private val look: NoteLook) :
    MetricAffectingSpan(), NoteSpan, PlateSpan {
    private val isCode = kind is LineKind.Code || Mark.Code in style.marks
    override val plate: Int? = when {
        Mark.Highlight in style.marks -> look.marked
        Mark.Code in style.marks -> look.plate
        else -> null
    }
    override val corner: Float = if (Mark.Highlight in style.marks) 4f else 6f

    override fun updateMeasureState(paint: TextPaint) {
        val isBold = Mark.Bold in style.marks
        if (kind is LineKind.Heading) paint.textSize = look.textSizeOf(kind)
        if (isCode) paint.textSize *= if (kind is LineKind.Code) MONO_SIZE else INLINE_CODE_SIZE
        when {
            isCode -> paint.typeface = look.mono
            isBold -> paint.typeface = look.bold
            kind is LineKind.Heading -> paint.typeface = look.medium
        }
        if (isCode && isBold) paint.isFakeBoldText = true
        if (Mark.Italic in style.marks) paint.textSkewX = SLANT
    }

    override fun updateDrawState(paint: TextPaint) {
        updateMeasureState(paint)
        if (kind == LineKind.Quote || kind == LineKind.Task(true)) paint.color = look.quiet
        paint.isUnderlineText = Mark.Underline in style.marks || style.link != null
        paint.isStrikeThruText = Mark.Strikethrough in style.marks || kind == LineKind.Task(true)
    }

    private companion object {
        const val INLINE_CODE_SIZE = 0.88f
        const val SLANT = -0.2f
    }
}

private const val MONO_SIZE = 0.84f

/** Draws what lies under marked words, from [top] to [bottom] of this layout. */
internal fun Layout.drawPlates(canvas: Canvas, look: NoteLook, top: Int, bottom: Int) {
    val words = text as? Spanned ?: return
    if (height == 0) return
    val rows = getLineForVertical(top.coerceAtLeast(0))..getLineForVertical(bottom.coerceAtLeast(0))
    val brush = Paint(Paint.ANTI_ALIAS_FLAG)
    for (span in words.getSpans(getLineStart(rows.first), getLineEnd(rows.last), PlateSpan::class.java)) {
        brush.color = span.plate ?: continue
        val from = words.getSpanStart(span)
        val to = words.getSpanEnd(span)
        for (row in maxOf(rows.first, getLineForOffset(from))..minOf(rows.last, getLineForOffset(to))) {
            val start = maxOf(from, getLineStart(row))
            val end = minOf(to, getLineVisibleEnd(row))
            if (start >= end) continue
            val one = getPrimaryHorizontal(start)
            val other = if (end == getLineEnd(row)) getLineRight(row) else getPrimaryHorizontal(end)
            val baseline = getLineBaseline(row)
            val side = look.dp(2f)
            canvas.drawRoundRect(
                minOf(one, other) - side, baseline + look.ascent(look.textSize), maxOf(one, other) + side, baseline + look.descent(look.textSize),
                look.dp(span.corner), look.dp(span.corner), brush,
            )
        }
    }
}

/** What stands before a line: its bullet, number, checkbox or quote bar. Behind code it draws the plate. */
private class LineSpan(private val kind: LineKind, private val level: Int, private val look: NoteLook, private val isFirst: Boolean, private val isLast: Boolean) :
    LeadingMarginSpan, LineBackgroundSpan, UpdateLayout, NoteSpan {

    private fun numberBrush() = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = look.mono
        textSize = look.textSize * MONO_SIZE
        color = look.quiet
    }

    private val numberWidth: Int by lazy { ceil(numberBrush().measureText("${(kind as? LineKind.Numbered)?.number}")).toInt() }

    override fun getLeadingMargin(first: Boolean): Int = when (kind) {
        // A long number, or large text, pushes the words along rather than being cut off.
        is LineKind.Numbered -> maxOf(look.itemIndent(level), look.markIndent(level) + look.dp(NUMBER_INSET + NUMBER_GAP).toInt() + numberWidth)
        is LineKind.Item -> look.itemIndent(level)
        LineKind.Quote -> look.dp(16f).toInt()
        else -> look.dp(CODE_SIDE).toInt()
    }

    override fun drawLeadingMargin(
        canvas: Canvas, paint: Paint, x: Int, dir: Int, top: Int, baseline: Int, bottom: Int,
        text: CharSequence, start: Int, end: Int, first: Boolean, layout: Layout?,
    ) {
        if (kind == LineKind.Quote) {
            val from = top + if (first && isFirst) look.dp(QUOTE_MARGIN) else 0f
            val to = bottom - if (isLast && isEnd(text, end)) look.dp(QUOTE_MARGIN) else 0f
            draw(canvas, look.marked) { drawRect(x.toFloat(), from, x + dir * look.dp(3f), to, it) }
            return
        }
        if (!first || kind !is LineKind.Item) return
        val middle = baseline + look.middle(look.textSize)
        val left = x + dir * look.markIndent(level).toFloat()
        when (kind) {
            LineKind.Bullet -> draw(canvas, look.quiet) { drawCircle(left + dir * look.dp(10f), middle, look.dp(3f), it) }
            is LineKind.Task -> drawCheckbox(canvas, left + dir * look.dp(BOX / 2), middle, kind.done)
            is LineKind.Numbered -> {
                val inset = look.dp(NUMBER_INSET)
                canvas.drawText("${kind.number}", if (dir > 0) left + inset else left - inset - numberWidth, baseline.toFloat(), numberBrush())
            }
        }
    }

    private fun isEnd(text: CharSequence, end: Int) = end >= (text as Spanned).getSpanEnd(this)

    private fun drawCheckbox(canvas: Canvas, x: Float, y: Float, done: Boolean) {
        val half = look.dp(BOX / 2)
        val corner = look.dp(6f)
        if (!done) {
            // The line lies inside the box.
            val inner = half - look.dp(0.75f)
            draw(canvas, look.faint) { brush ->
                brush.style = Paint.Style.STROKE
                brush.strokeWidth = look.dp(1.5f)
                drawRoundRect(x - inner, y - inner, x + inner, y + inner, corner, corner, brush)
            }
            return
        }
        draw(canvas, look.inverse) { drawRoundRect(x - half, y - half, x + half, y + half, corner, corner, it) }
        draw(canvas, look.onInverse) { brush ->
            brush.style = Paint.Style.STROKE
            brush.strokeWidth = look.dp(1.5f)
            brush.strokeCap = Paint.Cap.ROUND
            brush.strokeJoin = Paint.Join.ROUND
            val tick = Path().apply {
                moveTo(x - half * 0.41f, y + half * 0.03f)
                lineTo(x - half * 0.12f, y + half * 0.32f)
                lineTo(x + half * 0.41f, y - half * 0.29f)
            }
            drawPath(tick, brush)
        }
    }

    override fun drawBackground(
        canvas: Canvas, paint: Paint, left: Int, right: Int, top: Int, baseline: Int, bottom: Int,
        text: CharSequence, start: Int, end: Int, lineNumber: Int,
    ) {
        if (kind !is LineKind.Code) return
        val opens = isFirst && start == (text as Spanned).getSpanStart(this)
        val closes = isLast && isEnd(text, end)
        val corner = look.dp(12f)
        val from = top + if (opens) look.dp(CODE_MARGIN) else 0f
        val to = bottom - if (closes) look.dp(CODE_MARGIN) else 0f
        canvas.save()
        canvas.clipRect(left.toFloat(), from, right.toFloat(), to)
        // Only the block's own ends are round.
        draw(canvas, look.plate) {
            drawRoundRect(left.toFloat(), from - if (opens) 0f else corner, right.toFloat(), to + if (closes) 0f else corner, corner, corner, it)
        }
        canvas.restore()
    }

    private inline fun draw(canvas: Canvas, color: Int, shape: Canvas.(Paint) -> Unit) =
        canvas.shape(Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })

    private companion object {
        /** Before a number, and between it and its words, in dp. */
        const val NUMBER_INSET = 4f
        const val NUMBER_GAP = 6f

        /** A checkbox's side, in dp. */
        const val BOX = 20f
    }
}

/** A picture as wide as the page, with the plate it will stand on while it is being read, or for good when it is gone. */
private class PictureSpan(private val image: LineKind.Image, private val look: NoteLook, private val pictures: NotePictures) :
    ReplacementSpan(), NoteSpan {
    private val width: Int
    private val height: Int
    private val isMissing: Boolean

    init {
        val page = look.wordsWidth
        val size = imageSize(image.path)?.takeIf { pictures.has(image.path) }
        isMissing = size == null
        if (size == null) {
            width = page
            height = look.dp(MISSING_HEIGHT).toInt()
        } else {
            val shown = minOf(page.toFloat(), size.width * look.density)
            // As tall as it is, up to a limit, and then narrower.
            val scale = minOf(shown / size.width, look.dp(MAX_HEIGHT) / size.height)
            width = (size.width * scale).toInt().coerceAtLeast(1)
            height = (size.height * scale).toInt().coerceAtLeast(1)
        }
    }

    override fun getContentDescription(): CharSequence = if (isMissing) look.missingPicture else image.description.ifBlank { look.picture }

    override fun getSize(paint: Paint, text: CharSequence, start: Int, end: Int, metrics: Paint.FontMetricsInt?): Int {
        val room = look.dp(ROOM).toInt()
        metrics?.apply {
            ascent = -height - room
            top = ascent
            descent = room
            bottom = descent
        }
        return width
    }

    override fun draw(canvas: Canvas, text: CharSequence, start: Int, end: Int, x: Float, top: Int, y: Int, bottom: Int, paint: Paint) {
        val box = RectF(x, (y - height).toFloat(), x + width, y.toFloat())
        val corner = look.dp(12f)
        canvas.save()
        canvas.clipPath(Path().apply { addRoundRect(box, corner, corner, Path.Direction.CW) })
        canvas.drawColor(look.plate)
        if (isMissing) {
            drawMissing(canvas, box)
        } else {
            pictures.get(image.path, width)?.let { bitmap -> canvas.drawBitmap(bitmap, null, box, Paint(Paint.FILTER_BITMAP_FLAG)) }
        }
        canvas.restore()
    }

    private fun drawMissing(canvas: Canvas, box: RectF) {
        val brush = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = look.regular
            textSize = look.size * MISSING_TEXT
            color = look.quiet
        }
        val icon = look.dp(22f)
        val gap = look.dp(10f)
        val left = box.centerX() - (icon + gap + brush.measureText(look.missingPicture)) / 2
        canvas.drawText(look.missingPicture, left + icon + gap, box.centerY() - look.middle(brush.textSize), brush)
        // The kit's picture glyph, on its 24 by 24 grid.
        canvas.translate(left, box.centerY() - icon / 2)
        canvas.scale(icon / 24, icon / 24)
        brush.style = Paint.Style.STROKE
        brush.strokeWidth = V2_GLYPH_STROKE
        brush.strokeCap = Paint.Cap.ROUND
        brush.strokeJoin = Paint.Join.ROUND
        canvas.drawPath(V2Glyphs.Gallery.toAndroidPath(), brush)
    }

    private companion object {
        const val ROOM = 8f
        const val MAX_HEIGHT = 420f
        const val MISSING_HEIGHT = 88f
        const val MISSING_TEXT = 14f / 18f
    }
}

/** Behind a match of Find in note. */
internal class MatchSpan(override val plate: Int, private val ink: Int?) : CharacterStyle(), UpdateAppearance, PlateSpan {
    override val corner: Float get() = 4f

    override fun updateDrawState(paint: TextPaint) {
        if (ink != null) paint.color = ink
    }
}
