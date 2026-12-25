package com.vijayabaskar.nlauncher.notes.text

/** The note as Markdown. Reading it back gives the same note, but for marks on the spaces around words. */
fun NoteDoc.toMarkdown(): String = blocks().joinToString("\n") { block ->
    val code = block.first().kind as? LineKind.Code
    if (code == null) block.joinToString("\n", transform = NoteLine::markdown) else codeBlock(code.language, block)
}

/** The lines, with each code block's together. */
private fun NoteDoc.blocks(): List<List<NoteLine>> {
    val blocks = mutableListOf<MutableList<NoteLine>>()
    for (line in lines) {
        val last = blocks.lastOrNull()
        if (last != null && line.kind is LineKind.Code && last.last().kind == line.kind) last += line else blocks += mutableListOf(line)
    }
    return blocks
}

private fun codeBlock(language: String, lines: List<NoteLine>): String {
    val fence = "`".repeat(maxOf(3, lines.maxOf { line -> line.text.longestRun('`') } + 1))
    return "$fence$language\n${lines.joinToString("\n", transform = NoteLine::text)}\n$fence"
}

internal fun markdownOf(line: NoteLine): String {
    val words = line.withMarksOnWords()
    val prefix = " ".repeat(LEVEL_INDENT * line.level) + when (val kind = line.kind) {
        LineKind.Text -> ""
        is LineKind.Heading -> "#".repeat(kind.level) + " "
        LineKind.Quote -> "> "
        LineKind.Bullet -> "- "
        is LineKind.Numbered -> "${kind.number}. "
        is LineKind.Task -> if (kind.done) "- [x] " else "- [ ] "
        is LineKind.Image -> return "![${kind.description}](${kind.path})"
        is LineKind.Code -> return line.text
    }
    // Signs are escaped only where they would be read as marks, so ordinary text stays as it was typed.
    return sequenceOf(Escaping.None, Escaping.Start)
        .map { escaping -> prefix + writeInline(words, escaping) }
        .firstOrNull { source -> source.readsAs(words) }
        ?: (prefix + writeInline(words, Escaping.All))
}

private fun String.readsAs(line: NoteLine): Boolean {
    if (startsWith("```")) return false
    val read = readLine(this)
    return read.kind == line.kind && read.text == line.text && read.styles == line.styles
}

private enum class Escaping { None, Start, All }

/** The line with bold, italic and the like taken off the spaces at their edges, where Markdown cannot write them. */
internal fun NoteLine.withMarksOnWords(): NoteLine {
    if (styles.all { style -> style.marks.isEmpty() }) return this
    val marks = styles.mapTo(mutableListOf()) { style -> style.marks }
    for (mark in Mark.entries - Mark.Code) {
        for (range in ranges { index -> mark in marks[index] }) {
            range.takeWhile { index -> text[index].isWhitespace() }.forEach { index -> marks[index] -= mark }
            range.reversed().takeWhile { index -> text[index].isWhitespace() }.forEach { index -> marks[index] -= mark }
        }
    }
    return copy(styles = styles.mapIndexed { index, style -> style.copy(marks = marks[index]) })
}

/** The stretches where [holds], each inside one link or none, since marks are written inside the link's brackets. */
private fun NoteLine.ranges(holds: (Int) -> Boolean): List<IntRange> = buildList {
    var start = -1
    for (index in 0..text.length) {
        val breaks = index == text.length || !holds(index) || (index > 0 && styles[index].link != styles[index - 1].link)
        if (breaks && start >= 0) {
            add(start until index)
            start = -1
        }
        if (index < text.length && holds(index) && start < 0) start = index
    }
}

private fun writeInline(line: NoteLine, escaping: Escaping): String = buildString {
    var start = 0
    while (start < line.text.length) {
        val link = line.styles[start].link
        val end = (start..line.text.length).first { index -> index == line.text.length || line.styles[index].link != link }
        val words = writeMarks(line, start, end, escaping)
        append(if (link == null) words else "[$words]($link)")
        start = end
    }
}

private fun writeMarks(line: NoteLine, from: Int, to: Int, escaping: Escaping): String = buildString {
    val open = mutableListOf<Mark>()
    var index = from
    while (index < to) {
        val marks = line.styles[index].marks
        open.filter { mark -> mark !in marks }.reversed().forEach { mark ->
            append(closing(mark))
            open -= mark
        }
        // The mark that lasts longest goes outside, so marks nest wherever they can.
        (marks - Mark.Code - open.toSet()).sortedByDescending { mark -> line.lastsUntil(mark, index, to) }.forEach { mark ->
            append(opening(mark))
            open += mark
        }
        val end = (index + 1..to).first { next -> next == to || line.styles[next].marks != marks }
        val words = line.text.substring(index, end)
        append(if (Mark.Code in marks) codeSpan(words) else escaped(words, escaping, isLineStart = index == 0))
        index = end
    }
    open.reversed().forEach { mark -> append(closing(mark)) }
}

private fun NoteLine.lastsUntil(mark: Mark, from: Int, to: Int): Int =
    (from until to).firstOrNull { index -> mark !in styles[index].marks } ?: to

private fun opening(mark: Mark): String = when (mark) {
    Mark.Bold -> "**"
    Mark.Italic -> "*"
    Mark.Strikethrough -> "~~"
    Mark.Highlight -> "=="
    Mark.Underline -> "<u>"
    Mark.Code -> "`"
}

private fun closing(mark: Mark): String = if (mark == Mark.Underline) "</u>" else opening(mark)

private fun codeSpan(text: String): String {
    val fence = "`".repeat(text.longestRun('`') + 1)
    val needsPadding = text.startsWith('`') || text.endsWith('`') || (text.startsWith(' ') && text.endsWith(' ') && text.isNotBlank())
    return if (needsPadding) "$fence $text $fence" else "$fence$text$fence"
}

private fun escaped(text: String, escaping: Escaping, isLineStart: Boolean): String = when (escaping) {
    Escaping.None -> text
    // "1. Milk" as plain words is written "1\. Milk", and "- Milk" as "\- Milk".
    Escaping.Start -> {
        val at = if (isLineStart) text.indexOfFirst { char -> char != ' ' && char != '\t' && char !in '0'..'9' } else -1
        if (at >= 0 && text[at] in ESCAPABLE) text.replaceRange(at, at, "\\") else text
    }
    Escaping.All -> buildString {
        for (char in text) {
            if (char in ESCAPABLE) append('\\')
            append(char)
        }
    }
}

private fun String.longestRun(char: Char): Int {
    var longest = 0
    var run = 0
    for (each in this) {
        run = if (each == char) run + 1 else 0
        longest = maxOf(longest, run)
    }
    return longest
}
