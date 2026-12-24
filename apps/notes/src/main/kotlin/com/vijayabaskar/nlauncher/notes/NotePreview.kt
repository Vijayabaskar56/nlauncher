package com.vijayabaskar.nlauncher.notes

import android.graphics.Canvas
import android.graphics.text.LineBreaker
import android.os.Build
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.StaticLayout
import android.text.TextPaint
import com.vijayabaskar.nlauncher.notes.text.NoteDoc
import kotlin.math.ceil

/**
 * A page drawn just as [NoteField] would draw it, without a field: the one that comes up while a page turns, and
 * the words while a pinch changes their size. It lays out only what fits on a page [height] high, from line
 * [first] on, so a long note costs no more than a short one.
 */
internal class NotePreview(doc: NoteDoc, private val look: NoteLook, pictures: NotePictures, height: Int, first: Int = 0) {
    private val first = first.coerceAtMost(doc.lines.lastIndex)
    private val rows = ceil(height / look.lineHeight).toInt() + 1

    /** Its first line keeps its room over it, whatever stood before it. */
    private val shown = NoteDoc(doc.lines.subList(this.first, minOf(doc.lines.size, this.first + rows)))

    val layout: StaticLayout

    init {
        val words = SpannableStringBuilder(shown.text).append('\n')
        shown.lines.indices.forEach { line -> styleLine(words, shown, line, look, pictures) }
        val paint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
            density = look.density
            typeface = look.regular
            textSize = look.textSize
            color = look.text
        }
        layout = StaticLayout.Builder.obtain(words, 0, words.length, paint, look.wordsWidth)
            .setIncludePad(false)
            .setBreakStrategy(LineBreaker.BREAK_STRATEGY_SIMPLE)
            .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE)
            .apply { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) setUseLineSpacingFromFallbacks(true) }
            // A line may be a page long by itself.
            .setMaxLines(rows * 2)
            .build()
    }

    /** How far down the page the words start when the first line has gone [part] of its height past the top. */
    fun topAt(part: Float): Float = -part * layout.getLineBottom(layout.getLineForOffset(shown.endOf(0)))

    /** Draws the page with its words starting [top] down. [hint] is for an empty page. */
    fun draw(canvas: Canvas, top: Float = look.padTop.toFloat(), hint: String = "") {
        canvas.save()
        canvas.translate(look.padSide.toFloat(), top)
        if (first == 0 && shown.isUntouched) {
            val paint = TextPaint(layout.paint).apply { color = look.quiet }
            canvas.drawText(hint, 0f, layout.getLineBaseline(0).toFloat(), paint)
        } else {
            layout.drawPlates(canvas, look, 0, layout.height)
            layout.draw(canvas)
        }
        canvas.restore()
    }
}
