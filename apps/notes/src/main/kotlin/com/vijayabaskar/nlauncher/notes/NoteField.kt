package com.vijayabaskar.nlauncher.notes

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.text.LineBreaker
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputConnectionWrapper
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.ScrollView
import com.vijayabaskar.nlauncher.notes.text.EditorState
import com.vijayabaskar.nlauncher.notes.text.Fragment
import com.vijayabaskar.nlauncher.notes.text.LineKind
import com.vijayabaskar.nlauncher.notes.text.NoteDoc

/** What the field asks of whoever holds the note. */
internal interface NoteEditing {
    /** The text from [from] to [to] became [inserted]. Returns what the field must show. */
    fun type(from: Int, to: Int, inserted: String): EditorState
    fun paste(from: Int, to: Int, fragment: Fragment)
    fun select(start: Int, end: Int): EditorState

    /** Whether Backspace took a line's mark. */
    fun backspaceAtLineStart(): Boolean
    fun indent(deeper: Boolean)
    fun undo()
    fun redo()
    fun tick(line: Int)
    fun openLink(link: NotesSheet.Link)

    /** What was to be copied is more than Android passes on. */
    fun tooLong()
}

/**
 * The note as one platform text field, so selecting across lines, composing, autocorrect, spell checking and
 * TalkBack work as they do everywhere, and a long note is laid out again only where it changed.
 *
 * It holds the clean text of [EditorState], and draws marks, bullets and checkboxes with spans. The state is
 * the truth: a change by the keyboard is told to [editing], and [show] brings the field to what comes back.
 * The field ends in one more line break than the note, since Android draws no list mark on an empty last line.
 */
internal class NoteField(context: Context, private val editing: NoteEditing, private val pictures: NotePictures) : EditText(context) {
    private var state: EditorState? = null
    private var noteId: String? = null
    var look: NoteLook? = null
        private set

    /** Set while the field is brought to a state, when its own changes are not the user's. */
    private var isShowing = false
    private var isChanging = false

    /** Where the keyboard has just changed the text, which has pulled at the spans there. */
    private var typedAt: IntRange? = null
    private var hintText = ""
    private var pressedTask: Int? = null
    private var isTouched = false
    private var mayTapLink = false

    /** Called when lines may have moved. */
    var onMoved: () -> Unit = {}
    var onFocused: (Boolean) -> Unit = {}

    init {
        background = null
        includeFontPadding = false
        breakStrategy = LineBreaker.BREAK_STRATEGY_SIMPLE
        hyphenationFrequency = Layout.HYPHENATION_FREQUENCY_NONE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) useBoundsForWidth = false
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or
            InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT
        imeOptions = EditorInfo.IME_FLAG_NO_EXTRACT_UI
        // The store keeps the note. Saved view state would put its text in the system's hands as well.
        isSaveEnabled = false
        importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
        gravity = Gravity.TOP or Gravity.START
        addTextChangedListener(Watcher())
        addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> onMoved() }
    }

    fun setLook(next: NoteLook, hint: String) {
        hintText = hint
        if (next == look) return
        if (look?.scale != next.scale) (parent as? NoteScroller)?.keepPlace()
        look = next
        setTextSize(TypedValue.COMPLEX_UNIT_PX, next.textSize)
        typeface = next.regular
        setTextColor(next.text)
        highlightColor = next.marked
        setPadding(next.padSide, next.padTop, next.padSide, next.padBottom)
        state?.let { shown -> showAll(shown) }
    }

    fun shows(id: String): Boolean = noteId == id

    /** Brings the field to [next], a state of note [id], touching only the lines that differ. */
    fun show(id: String, next: EditorState) {
        val shown = state
        if (look == null) {
            state = next
            noteId = id
            return
        }
        if (shown === next && noteId == id) return
        if (noteId == id && shown?.doc == next.doc && typedAt == null && selectionStart == next.start && selectionEnd == next.end) {
            state = next
            return
        }
        val isOther = noteId != id || shown == null
        state = next
        noteId = id
        if (isOther) {
            showAll(next)
            (parent as? NoteScroller)?.toTop()
        } else {
            showChanges(shown!!.doc, next)
        }
    }

    private fun showAll(next: EditorState) = showing {
        val page = SpannableStringBuilder(next.doc.text).append('\n')
        next.doc.lines.indices.forEach { line -> styleLine(page, next.doc, line, look!!, pictures) }
        setText(page, BufferType.EDITABLE)
        setSelection(next.start, next.end)
    }

    private fun showChanges(old: NoteDoc, next: EditorState) {
        val doc = next.doc
        val same = old.lines.zip(doc.lines).takeWhile { (before, after) -> before === after || before == after }.size
        val sameAtEnd = old.lines.asReversed().zip(doc.lines.asReversed())
            .takeWhile { (before, after) -> before === after || before == after }.size
            .coerceAtMost(minOf(old.lines.size, doc.lines.size) - same)
        val typed = typedAt
        typedAt = null
        // More changed lines are set anew all at once.
        if (doc.lines.size - sameAtEnd - same > MANY_LINES) return showAll(next)
        showing {
            val matched = matchText(doc.text + "\n")
            if (matched != null) {
                // The keyboard has to be told of a change it did not make, or it goes on with the old word.
                BaseInputConnection.removeComposingSpans(editableText)
                context.getSystemService(InputMethodManager::class.java)?.restartInput(this)
            }
            // Of equal lines another may have been edited than the one that differs. The lines around have room for their neighbours.
            val edited = listOfNotNull(typed, matched).flatMap { listOf(it.first, it.last) }.map { at -> doc.lineAt(at.coerceAtMost(doc.text.length)) }
            val first = (edited + same).min() - 1
            val last = (edited + (doc.lines.size - sameAtEnd)).max() + 1
            for (line in first.coerceAtLeast(0)..last.coerceAtMost(doc.lines.lastIndex)) styleLine(editableText, doc, line, look!!, pictures)
            if (selectionStart != next.start || selectionEnd != next.end) setSelection(next.start, next.end)
        }
        if (hasFocus() && next.isCaret && old != doc) bringPointIntoView(next.start)
    }

    /** Makes the field's text [wanted] by replacing only what differs. Returns where that is now, or null when nothing did. */
    private fun matchText(wanted: String): IntRange? {
        val now = editableText
        var start = 0
        val shorter = minOf(now.length, wanted.length)
        while (start < shorter && now[start] == wanted[start]) start++
        if (start == now.length && start == wanted.length) return null
        var end = 0
        while (end < shorter - start && now[now.length - 1 - end] == wanted[wanted.length - 1 - end]) end++
        now.replace(start, now.length - end, wanted, start, wanted.length - end)
        return start..wanted.length - end
    }

    private inline fun showing(change: () -> Unit) {
        isShowing = true
        try {
            change()
        } finally {
            isShowing = false
        }
        invalidate()
        onMoved()
    }

    private inner class Watcher : TextWatcher {
        private var from = 0
        private var to = 0
        private var inserted = ""

        override fun beforeTextChanged(text: CharSequence, start: Int, count: Int, after: Int) {
            isChanging = true
        }

        override fun onTextChanged(text: CharSequence, start: Int, before: Int, count: Int) {
            from = start
            to = start + before
            inserted = text.subSequence(start, start + count).toString()
        }

        override fun afterTextChanged(text: Editable) {
            isChanging = false
            if (isShowing) return
            val id = noteId ?: return
            val length = state?.doc?.text?.length ?: return
            typedAt = from..from + inserted.length
            // Past the note's end is only the field's own line break.
            val next = editing.type(minOf(from, length), minOf(to, length), inserted)
            show(id, next)
            typedAt = null
        }
    }

    override fun onSelectionChanged(start: Int, end: Int) {
        super.onSelectionChanged(start, end)
        val length = state?.doc?.text?.length ?: return
        if (isShowing || isChanging) return
        if (maxOf(start, end) > length) {
            setSelection(minOf(start, length), minOf(end, length))
            return
        }
        state = editing.select(start, end)
    }

    // The keyboard's Backspace before the first letter of an item takes its mark instead of joining two lines.
    override fun onCreateInputConnection(info: EditorInfo): InputConnection? {
        val connection = super.onCreateInputConnection(info) ?: return null
        return object : InputConnectionWrapper(connection, true) {
            override fun deleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean =
                (beforeLength > 0 && afterLength == 0 && editing.backspaceAtLineStart()) || super.deleteSurroundingText(beforeLength, afterLength)

            override fun deleteSurroundingTextInCodePoints(beforeLength: Int, afterLength: Int): Boolean =
                (beforeLength > 0 && afterLength == 0 && editing.backspaceAtLineStart()) ||
                    super.deleteSurroundingTextInCodePoints(beforeLength, afterLength)
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_DEL && event.hasNoModifiers() && editing.backspaceAtLineStart()) return true
        if (keyCode == KeyEvent.KEYCODE_TAB && state?.let { it.doc.lines[it.doc.lineAt(it.start)].isItem } == true) {
            editing.indent(deeper = !event.isShiftPressed)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    /** The field's own Undo knows nothing of styles, and its Copy and Paste nothing of lists. */
    override fun onTextContextMenuItem(id: Int): Boolean {
        val shown = state ?: return super.onTextContextMenuItem(id)
        when (id) {
            android.R.id.undo -> editing.undo()
            android.R.id.redo -> editing.redo()
            android.R.id.copy, android.R.id.cut -> {
                if (shown.isCaret) return true
                val fragment = Fragment.ofSelection(shown)
                if (!context.copy(ClipData.newPlainText(COPIED_HERE, fragment.plain))) {
                    editing.tooLong()
                    return true
                }
                lastCopied = fragment
                if (id == android.R.id.cut) {
                    editableText.delete(shown.start, shown.end)
                    state?.let { left -> lastCopied = fragment.cutFrom(shown, left.doc) }
                } else {
                    setSelection(shown.end)
                }
            }
            android.R.id.paste, android.R.id.pasteAsPlainText -> {
                val clip = context.getSystemService(ClipboardManager::class.java)?.primaryClip?.takeIf { it.itemCount > 0 } ?: return true
                val text = clip.getItemAt(0).coerceToText(context)?.toString().orEmpty()
                // A picture has no plain text, so an empty clip may still be ours.
                val copied = lastCopied?.takeIf { copied -> clip.description.label == COPIED_HERE && copied.plain == text }
                val fragment = when {
                    id == android.R.id.pasteAsPlainText -> Fragment.ofPlainText(text)
                    else -> copied ?: Fragment.ofMarkdown(text)
                }
                if (!fragment.isEmpty) editing.paste(shown.start, shown.end, fragment)
            }
            else -> return super.onTextContextMenuItem(id)
        }
        return true
    }

    /** A tap on a checkbox ticks it, and one on a link while the note is only read shows where it leads. Neither raises the keyboard. */
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                pressedTask = taskAt(event.x, event.y)
                if (pressedTask != null) return true
                mayTapLink = !hasFocus()
            }
            MotionEvent.ACTION_UP -> pressedTask?.let { line ->
                pressedTask = null
                if (taskAt(event.x, event.y) == line) editing.tick(line)
                return true
            }
            MotionEvent.ACTION_CANCEL -> if (pressedTask != null) {
                pressedTask = null
                return true
            }
            else -> if (pressedTask != null) return true
        }
        if (event.actionMasked == MotionEvent.ACTION_UP && mayTapLink && !hasSelection() && event.eventTime - event.downTime < ViewConfiguration.getLongPressTimeout()) {
            linkAt(event.x, event.y)?.let { link ->
                val cancel = MotionEvent.obtain(event).apply { action = MotionEvent.ACTION_CANCEL }
                super.onTouchEvent(cancel)
                cancel.recycle()
                editing.openLink(link)
                return true
            }
        }
        isTouched = true
        return super.onTouchEvent(event).also { isTouched = false }
    }

    private fun taskAt(x: Float, y: Float): Int? {
        val shown = state ?: return null
        val layout = layout ?: return null
        val offset = layout.getLineStart(layout.getLineForVertical((y - totalPaddingTop).toInt()))
        val line = shown.doc.lineAt(minOf(offset, shown.doc.text.length))
        val item = shown.doc.lines[line]
        val box = lineBox(line) ?: return null
        val across = if (layoutDirection == View.LAYOUT_DIRECTION_RTL) width - x else x
        val marks = paddingStart + look!!.itemIndent(item.level)
        return line.takeIf { item.kind is LineKind.Task && y.toInt() in box.top..box.bottom && across < marks && across > marks - look!!.dp(48f) }
    }

    /** The link at this place. */
    private fun linkAt(x: Float, y: Float): NotesSheet.Link? {
        val doc = state?.doc ?: return null
        val layout = layout ?: return null
        val row = layout.getLineForVertical((y - totalPaddingTop).toInt())
        val across = x - totalPaddingLeft
        if (across < layout.getLineLeft(row) || across > layout.getLineRight(row)) return null
        val offset = layout.getOffsetForHorizontal(row, across).coerceAtMost(doc.text.length)
        // The far half of a line's last letter counts as past it.
        val at = offset.coerceAtMost(doc.endOf(doc.lineAt(offset)) - 1)
        return doc.links().find { link -> at - link.at in link.words.indices }
    }

    /** Where line [line] of the note stands in the field, or null before the field is laid out. */
    fun lineBox(line: Int): Rect? {
        val doc = state?.doc ?: return null
        val layout = layout ?: return null
        if (line > doc.lines.lastIndex || doc.endOf(line) > layout.text.length) return null
        val top = layout.getLineTop(layout.getLineForOffset(doc.startOf(line)))
        val bottom = layout.getLineBottom(layout.getLineForOffset(doc.endOf(line)))
        return Rect(0, top + totalPaddingTop, width, bottom + totalPaddingTop)
    }

    /** The note's line at [y] from the field's top. */
    fun lineAtHeight(y: Int): Int? {
        val doc = state?.doc ?: return null
        val layout = layout ?: return null
        return doc.lineAt(layout.getLineStart(layout.getLineForVertical(y - totalPaddingTop)).coerceAtMost(doc.text.length))
    }

    fun showMatches(matches: List<IntRange>, current: Int) {
        val page = editableText
        page.getSpans(0, page.length, MatchSpan::class.java).forEach(page::removeSpan)
        val look = look ?: return
        matches.forEachIndexed { index, match ->
            if (match.last >= page.length) return@forEachIndexed
            val span = if (index == current) MatchSpan(look.inverse, look.onInverse) else MatchSpan(look.marked, null)
            page.setSpan(span, match.first, match.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        val match = matches.getOrNull(current) ?: return
        val layout = layout ?: return
        val scroller = parent as? ScrollView ?: return
        // A third of the way down, clear of the bar above and the keyboard below.
        scroller.smoothScrollTo(0, layout.getLineTop(layout.getLineForOffset(match.first)) + totalPaddingTop - scroller.height / 3)
    }

    override fun onFocusChanged(focused: Boolean, direction: Int, previous: Rect?) {
        // Android moves the caret to the start or the end here. Only a finger may place it.
        val placed = state?.takeIf { focused && !isTouched }
        if (placed == null) {
            super.onFocusChanged(focused, direction, previous)
        } else {
            showing {
                super.onFocusChanged(true, direction, previous)
                setSelection(placed.start, placed.end)
            }
        }
        onFocused(focused)
    }

    override fun onDraw(canvas: Canvas) {
        val plated = look
        if (plated != null) {
            canvas.save()
            canvas.translate(totalPaddingLeft.toFloat(), totalPaddingTop.toFloat())
            layout?.drawPlates(canvas, plated, 0, height)
            canvas.restore()
        }
        super.onDraw(canvas)
        val doc = state?.doc ?: return
        val look = look ?: return
        if (!doc.isUntouched) return
        val layout = layout ?: return
        paint.color = look.quiet
        val width = paint.measureText(hintText)
        val x = if (layoutDirection == View.LAYOUT_DIRECTION_RTL) this.width - totalPaddingRight - width else totalPaddingLeft.toFloat()
        canvas.drawText(hintText, x, (layout.getLineBaseline(0) + totalPaddingTop).toFloat(), paint)
        paint.color = look.text
    }

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.hintText = hintText
        state?.doc?.links().orEmpty().forEachIndexed { index, link ->
            info.addAction(AccessibilityNodeInfo.AccessibilityAction(LINK_ACTIONS + index, context.getString(R.string.link_action, link.words)))
        }
    }

    override fun performAccessibilityAction(action: Int, arguments: Bundle?): Boolean {
        val link = if (action < LINK_ACTIONS) null else state?.doc?.links()?.getOrNull(action - LINK_ACTIONS)
        if (link != null) editing.openLink(link)
        return link != null || super.performAccessibilityAction(action, arguments)
    }

    private companion object {
        /** What was last copied here, so that pasting it back keeps its look. */
        var lastCopied: Fragment? = null
        const val COPIED_HERE = "Notes"

        /** With more changed lines than this, setting the page anew is quicker. */
        const val MANY_LINES = 30

        /** TalkBack's action for the first link, and the next ones follow. Clear of Android's own and of the app's resource ids, from 0x7f000000 on. */
        const val LINK_ACTIONS = 0x70000000
    }
}

/** Every link, from the top. */
private fun NoteDoc.links(): List<NotesSheet.Link> = buildList {
    lines.forEachIndexed { index, line ->
        var from = 0
        while (from < line.styles.size) {
            val address = line.styles[from].link
            var to = from + 1
            while (to < line.styles.size && line.styles[to].link == address) to++
            if (address != null) add(NotesSheet.Link(line.text.substring(from, to), address, startOf(index) + from))
            from = to
        }
    }
}

/** An empty page, which says what to do with it. */
internal val NoteDoc.isUntouched: Boolean get() = text.isEmpty() && lines.single().kind == LineKind.Text

/** Scrolls the field, and keeps the caret in sight when the keyboard takes room. */
internal class NoteScroller(context: Context, val field: NoteField) : ScrollView(context) {
    init {
        isFillViewport = true
        isVerticalScrollBarEnabled = false
        clipToPadding = false
        addView(field, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    /** The note's line at the top of the page, and how far it has gone past it, in parts of its height. */
    val place: Pair<Int, Float>?
        get() {
            if (scrollY == 0) return null
            val line = this.field.lineAtHeight(scrollY) ?: return null
            val box = this.field.lineBox(line) ?: return null
            return line to (scrollY - box.top) / box.height().toFloat()
        }
    private var kept: Pair<Int, Float>? = null

    /** For another note, whose page must not go on with this one's fling. */
    fun toTop() {
        kept = null
        scrollTo(0, 0)
        // A view cannot stop its own fling. A scroll by nothing takes its place, and one right after ends that.
        repeat(2) { smoothScrollBy(0, 0) }
    }

    /** Keeps the line at the top there when the next layout moves it. */
    fun keepPlace() {
        kept = place
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        val (line, part) = kept ?: return
        kept = null
        field.lineBox(line)?.let { box -> scrollTo(0, (box.top + part * box.height()).toInt()) }
    }

    override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
        super.onSizeChanged(width, height, oldWidth, oldHeight)
        if (height < oldHeight && field.hasFocus()) post { field.bringPointIntoView(field.selectionEnd) }
    }
}
