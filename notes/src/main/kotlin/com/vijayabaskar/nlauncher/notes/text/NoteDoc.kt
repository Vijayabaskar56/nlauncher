package com.vijayabaskar.nlauncher.notes.text

/*
 * A note as the editor shows it: lines of clean text, with what Markdown writes as marks held beside the
 * characters. MarkdownReader.kt and MarkdownWriter.kt turn it from and into the Markdown that is stored.
 * Everything in this package is plain Kotlin.
 */

enum class Mark { Bold, Italic, Strikethrough, Underline, Highlight, Code }

/** How one character looks: its marks, and where it leads when it is part of a link. */
data class Style(val marks: Set<Mark> = emptySet(), val link: String? = null) {
    companion object {
        val Plain = Style()
    }
}

sealed interface LineKind {
    data object Text : LineKind

    data class Heading(val level: Int) : LineKind

    data object Quote : LineKind

    /** One line of a code block. Neighbours in the same [language] are one block. */
    data class Code(val language: String = "") : LineKind

    /** A picture on a line of its own. The line's text is the single character [IMAGE_CHARACTER]. */
    data class Image(val path: String, val description: String = "") : LineKind

    /** A list item, which can sit inside the item above it. */
    sealed interface Item : LineKind

    data object Bullet : Item

    data class Numbered(val number: Int) : Item

    data class Task(val done: Boolean) : Item
}

/** One line. [styles] holds one entry for each character of [text]; [level] is how deep a list item sits. */
data class NoteLine(
    val text: String,
    val kind: LineKind = LineKind.Text,
    val level: Int = 0,
    val styles: List<Style> = plainStyles(text.length),
) {
    init {
        require(styles.size == text.length) { "One style for each character" }
    }

    val isItem: Boolean get() = kind is LineKind.Item

    /** Worked out once: most lines stay as they are while one is typed in. */
    internal val markdown: String by lazy(LazyThreadSafetyMode.PUBLICATION) { markdownOf(this) }
}

data class NoteDoc(val lines: List<NoteLine>) {
    init {
        require(lines.isNotEmpty()) { "A note has at least one line" }
    }

    /** What the text field holds. */
    val text: String by lazy(LazyThreadSafetyMode.PUBLICATION) { lines.joinToString("\n", transform = NoteLine::text) }

    /** Where each line starts in [text]. */
    private val starts: IntArray by lazy(LazyThreadSafetyMode.PUBLICATION) {
        IntArray(lines.size).also { starts ->
            for (index in 1..lines.lastIndex) starts[index] = starts[index - 1] + lines[index - 1].text.length + 1
        }
    }

    fun startOf(line: Int): Int = starts[line]

    fun endOf(line: Int): Int = starts[line] + lines[line].text.length

    /** The line holding [offset]; an offset at a line's end belongs to that line. */
    fun lineAt(offset: Int): Int = starts.binarySearch(offset).let { found -> if (found >= 0) found else -found - 2 }

    /** Letters, spaces and signs the reader sees, without line breaks and pictures. */
    val characterCount: Int
        get() = lines.sumOf { line -> if (line.kind is LineKind.Image) 0 else line.text.codePointCount(0, line.text.length) }

    val images: Set<String> get() = lines.mapNotNullTo(mutableSetOf()) { line -> (line.kind as? LineKind.Image)?.path }

    companion object {
        val Empty = NoteDoc(listOf(NoteLine("")))
    }
}

const val IMAGE_CHARACTER = "\uFFFC"

internal fun plainStyles(length: Int): List<Style> = List(length) { Style.Plain }
