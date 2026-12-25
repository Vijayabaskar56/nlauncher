package com.vijayabaskar.nlauncher.notes.text

/** What Undo and Redo go back and forward through. Letters typed in one go are one step. */
class EditHistory private constructor(
    private val past: List<EditorState>,
    private val future: List<EditorState>,
    private val run: TypingRun?,
) {
    constructor() : this(emptyList(), emptyList(), null)

    /** Typing that the next letter would still belong to: where it left the caret, and when. */
    private data class TypingRun(val caret: Int, val deletes: Boolean, val at: Long)

    val canUndo: Boolean get() = past.isNotEmpty()
    val canRedo: Boolean get() = future.isNotEmpty()

    /** The pictures an undo or redo could bring back. */
    val images: Set<String> get() = (past + future).flatMapTo(mutableSetOf()) { state -> state.doc.images }

    /** After an edit from [before] that is a step of its own. */
    fun edited(before: EditorState): EditHistory = EditHistory((past + before).takeLast(MAX_STEPS), emptyList(), null)

    /** After a letter was typed or deleted: [before] became [after] at the time [now], in milliseconds. */
    fun typed(before: EditorState, after: EditorState, now: Long): EditHistory {
        val deletes = after.doc.text.length < before.doc.text.length
        val startsWord = !deletes && before.start > 0 && after.start > 0 &&
            before.doc.text[before.start - 1].isWhitespace() && !after.doc.text[after.start - 1].isWhitespace()
        val goesOn = run != null && past.isNotEmpty() && run.caret == before.start && before.isCaret && run.deletes == deletes &&
            now - run.at < PAUSE_MS && !(startsWord && past.last().let { it.doc.text.length + WORDS_LENGTH < after.doc.text.length }) &&
            after.doc.lines.size == before.doc.lines.size
        return EditHistory(if (goesOn) past else edited(before).past, emptyList(), TypingRun(after.start, deletes, now))
    }

    /** What to show, and the history then. Null when there is nothing to undo. */
    fun undo(now: EditorState): Pair<EditorState, EditHistory>? =
        past.lastOrNull()?.let { state -> state to EditHistory(past.dropLast(1), future + now, null) }

    fun redo(now: EditorState): Pair<EditorState, EditHistory>? =
        future.lastOrNull()?.let { state -> state to EditHistory(past + now, future.dropLast(1), null) }

    private companion object {
        const val MAX_STEPS = 200
        const val PAUSE_MS = 1_500L

        /** A long run is cut at a word, so one Undo never takes a whole paragraph. */
        const val WORDS_LENGTH = 40
    }
}
