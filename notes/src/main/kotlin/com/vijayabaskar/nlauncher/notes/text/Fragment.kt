package com.vijayabaskar.nlauncher.notes.text

/** Something to paste: [lines] as they stand on a page, their [letters] for a code block, and [plain] for other apps. */
class Fragment private constructor(val lines: List<NoteLine>, val letters: String, val plain: String = letters, internal val cut: Cut? = null) {
    /** What was cut left the note [left] of [whole], with [length] letters gone at [at]. */
    internal class Cut(val whole: NoteDoc, val left: NoteDoc, val at: Int, val length: Int)

    /** The same after it was cut, so that putting it back where it was brings back every line as it was. */
    fun cutFrom(whole: EditorState, left: NoteDoc) = Fragment(lines, letters, plain, Cut(whole.doc, left, whole.start, whole.end - whole.start))

    val isEmpty: Boolean get() = lines.all { line -> line.text.isEmpty() } && lines.size == 1

    companion object {
        fun ofMarkdown(markdown: String): Fragment {
            val source = markdown.withPlainBreaks().replace(IMAGE_CHARACTER, "")
            return Fragment(readMarkdown(source).lines, source)
        }

        /** Every letter of [text] as it is, with no sign read as a mark. */
        fun ofPlainText(text: String): Fragment {
            val source = text.withPlainBreaks().replace(IMAGE_CHARACTER, "")
            return Fragment(source.split('\n').map { line -> NoteLine(line) }, source)
        }

        /** The selected part of [state]. Words from inside one line are only words. */
        fun ofSelection(state: EditorState): Fragment {
            val doc = state.doc
            val selected = state.selectedLines
            val lines = selected.map { index ->
                val line = doc.lines[index]
                val from = maxOf(0, state.start - doc.startOf(index))
                val to = minOf(line.text.length, state.end - doc.startOf(index))
                val part = line.copy(text = line.text.substring(from, to), styles = line.styles.subList(from, to).toList())
                val isWhole = from == 0 && (selected.first != selected.last || line.kind is LineKind.Image)
                // The selection may end before the first letter of a line that is no part of it.
                val isPart = if (index == selected.first) isWhole else to > 0 || line.text.isEmpty()
                if (isPart) part else NoteLine(part.text, styles = part.styles)
            }
            val letters = lines.joinToString("\n") { line -> if (line.kind is LineKind.Image) "" else line.text }
            return Fragment(lines, letters, NoteDoc(lines).toPlainText())
        }
    }
}

internal fun String.withPlainBreaks(): String = replace("\r\n", "\n").replace('\r', '\n')
