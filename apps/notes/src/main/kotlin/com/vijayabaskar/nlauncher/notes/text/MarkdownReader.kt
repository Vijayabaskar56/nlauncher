package com.vijayabaskar.nlauncher.notes.text

/** Reads Markdown. What is not one of the editor's own styles stays as the text it is, so nothing is lost. */
fun readMarkdown(markdown: String): NoteDoc {
    val source = markdown.replace("\r\n", "\n").replace('\r', '\n').split('\n')
    val lines = mutableListOf<NoteLine>()
    val nesting = Nesting()
    var index = 0
    while (index < source.size) {
        val fence = codeBlockAt(source, index)
        if (fence != null) {
            val kind = LineKind.Code(fence.language)
            fence.lines.ifEmpty { listOf("") }.mapTo(lines) { text -> NoteLine(text, kind) }
            nesting.clear()
            index = fence.end
        } else {
            lines += nesting.placed(readLine(source[index]), source[index])
            index++
        }
    }
    return NoteDoc(lines)
}

/** Works out how deep each list item sits from the spaces before it, whatever width a level is written in. */
private class Nesting {
    private val indents = ArrayDeque<Int>()

    fun clear() = indents.clear()

    fun placed(line: NoteLine, source: String): NoteLine {
        if (!line.isItem) {
            // A blank line does not end a list in Markdown.
            if (line.text.isNotBlank() || line.kind != LineKind.Text) clear()
            return line
        }
        val indent = source.takeWhile { it == ' ' || it == '\t' }.sumOf { space -> if (space == '\t') LEVEL_INDENT else 1 }
        while (indents.isNotEmpty() && indent < indents.last()) indents.removeLast()
        if (indents.isEmpty() || indent > indents.last() + 1) indents.addLast(indent)
        return line.copy(level = indents.size - 1)
    }
}

/** How many spaces the writer puts before each level: enough to sit inside a number of up to two digits. */
internal const val LEVEL_INDENT = 4

private class CodeBlock(val language: String, val lines: List<String>, val end: Int)

private val FenceLine = Regex("(`{3,})([^`]*)")

/** The code block that opens on line [start], or null when none does or it is never closed. */
private fun codeBlockAt(source: List<String>, start: Int): CodeBlock? {
    val (fence, language) = FenceLine.matchEntire(source[start])?.destructured ?: return null
    val end = (start + 1..source.lastIndex).firstOrNull { index ->
        source[index].trimEnd().let { line -> line.length >= fence.length && line.all { it == '`' } }
    } ?: return null
    return CodeBlock(language.trim(), source.subList(start + 1, end), end + 1)
}

// The rest of a line may hold any sign, also those that Unicode calls line breaks and "." leaves out.
private val HeadingLine = Regex("""(#{1,3}) ([\s\S]*)""")
private val ImageLine = Regex("""!\[([^\[\]\\]*)]\((images/[A-Za-z0-9._-]+)\)""")
private val TaskLine = Regex("""[ \t]*[-*+] \[([ xX])](?: ([\s\S]*))?""")
private val BulletLine = Regex("""[ \t]*[-*+] ([\s\S]*)""")
private val NumberedLine = Regex("""[ \t]*([0-9]{1,9})\. ([\s\S]*)""")

/** One line outside a code block. A list item's level is worked out from the lines around it. */
internal fun readLine(source: String): NoteLine {
    HeadingLine.matchEntire(source)?.destructured?.let { (marks, text) -> return styledLine(text, LineKind.Heading(marks.length)) }
    ImageLine.matchEntire(source)?.destructured?.let { (description, path) ->
        return NoteLine(IMAGE_CHARACTER, LineKind.Image(path, description))
    }
    TaskLine.matchEntire(source)?.destructured?.let { (tick, text) -> return styledLine(text, LineKind.Task(done = tick != " ")) }
    BulletLine.matchEntire(source)?.destructured?.let { (text) -> return styledLine(text, LineKind.Bullet) }
    NumberedLine.matchEntire(source)?.destructured?.let { (number, text) -> return styledLine(text, LineKind.Numbered(number.toInt())) }
    if (source == ">") return NoteLine("", LineKind.Quote)
    if (source.startsWith("> ")) return styledLine(source.drop(2), LineKind.Quote)
    return styledLine(source, LineKind.Text)
}

private fun styledLine(source: String, kind: LineKind): NoteLine {
    val (text, styles) = readInline(source)
    return NoteLine(text, kind, styles = styles)
}

/** What a backslash can stand before, to say that the sign is only a sign. */
internal const val ESCAPABLE = "\\`*_~=<[]()#>-+.!"

private sealed interface Token {
    data class Letter(val char: Char) : Token

    data class Code(val text: String) : Token

    data class Link(val source: String, val url: String) : Token

    /** A run of one sign that can open or close marks. [opens] and [closes] fill in as pairs are found. */
    class Signs(val char: Char, val count: Int, val canOpen: Boolean, val canClose: Boolean) : Token {
        val opens = mutableSetOf<Mark>()
        val closes = mutableSetOf<Mark>()

        /** What to show if no mark uses it up. */
        val literal: String
            get() = when (char) {
                UNDERLINE_OPEN -> if (opens.isEmpty()) "<u>" else ""
                UNDERLINE_CLOSE -> if (closes.isEmpty()) "</u>" else ""
                else -> char.toString().repeat(count - (opens + closes).sumOf { mark -> mark.signs })
            }
    }
}

private const val UNDERLINE_OPEN = '<'
private const val UNDERLINE_CLOSE = '>'

private val Mark.signs: Int get() = if (this == Mark.Italic) 1 else 2

/** The words of one line and how each character looks. */
internal fun readInline(source: String, link: String? = null): Pair<String, List<Style>> {
    val tokens = tokens(source, canLink = link == null)
    pairUp(tokens)
    val text = StringBuilder()
    val styles = mutableListOf<Style>()
    var marks = emptySet<Mark>()
    fun put(added: String, style: Style) {
        text.append(added)
        repeat(added.length) { styles += style }
    }
    for (token in tokens) {
        when (token) {
            is Token.Letter -> put(token.char.toString(), Style(marks, link))
            is Token.Code -> put(token.text, Style(marks + Mark.Code, link))
            is Token.Link -> {
                val (words, wordStyles) = readInline(token.source, token.url)
                text.append(words)
                wordStyles.mapTo(styles) { style -> style.copy(marks = style.marks + marks) }
            }
            is Token.Signs -> {
                marks = marks - token.closes
                put(token.literal, Style(marks, link))
                marks = marks + token.opens
            }
        }
    }
    return text.toString() to styles
}

private fun tokens(source: String, canLink: Boolean): List<Token> = buildList {
    val ends = if (canLink && '[' in source) bracketEnds(source) else IntArray(0)
    var index = 0
    while (index < source.length) {
        val char = source[index]
        val code = if (char == '`') codeAt(source, index) else null
        val link = if (char == '[' && canLink) linkAt(source, index, ends[index]) else null
        when {
            char == '\\' && index + 1 < source.length && source[index + 1] in ESCAPABLE -> {
                add(Token.Letter(source[index + 1]))
                index += 2
            }
            char == '`' -> {
                val run = source.runLength(index)
                if (code != null) add(Token.Code(code.first)) else repeat(run) { add(Token.Letter('`')) }
                index = code?.second ?: (index + run)
            }
            link != null -> {
                add(Token.Link(link.first, link.second))
                index = link.third
            }
            source.startsWith("<u>", index) -> {
                add(Token.Signs(UNDERLINE_OPEN, 0, canOpen = true, canClose = false))
                index += 3
            }
            source.startsWith("</u>", index) -> {
                add(Token.Signs(UNDERLINE_CLOSE, 0, canOpen = false, canClose = true))
                index += 4
            }
            char in "*_~=" -> {
                val run = source.runLength(index)
                add(signs(source, index, run))
                index += run
            }
            else -> {
                add(Token.Letter(char))
                index++
            }
        }
    }
}

private fun signs(source: String, start: Int, count: Int): Token.Signs {
    val char = source[start]
    val before = source.getOrNull(start - 1)
    val after = source.getOrNull(start + count)
    val fits = if (char == '*' || char == '_') count in 1..3 else count == 2
    // snake_case is a word, not half of a slanted one.
    val inWord = char == '_' && before?.isLetterOrDigit() == true && after?.isLetterOrDigit() == true
    return Token.Signs(
        char = char,
        count = count,
        canOpen = fits && !inWord && after != null && !after.isWhitespace(),
        canClose = fits && !inWord && before != null && !before.isWhitespace(),
    )
}

/** Finds each mark's opening and closing signs. An opening that is never closed stays the sign it is. */
private fun pairUp(tokens: List<Token>) {
    val open = mutableMapOf<Mark, IndexedValue<Token.Signs>>()
    tokens.forEachIndexed { index, token ->
        if (token !is Token.Signs) return@forEachIndexed
        for (mark in marksOf(token)) {
            val opening = open[mark]?.takeIf { (at, signs) -> token.closes(signs) && index > at + 1 }
            if (token.canClose && opening != null) {
                opening.value.opens += mark
                token.closes += mark
                open -= mark
            } else if (token.canOpen) {
                open[mark] = IndexedValue(index, token)
            }
        }
    }
}

private fun Token.Signs.closes(opening: Token.Signs): Boolean =
    if (char == UNDERLINE_CLOSE) opening.char == UNDERLINE_OPEN else char == opening.char

private fun marksOf(signs: Token.Signs): List<Mark> = when (signs.char) {
    UNDERLINE_OPEN, UNDERLINE_CLOSE -> listOf(Mark.Underline)
    '~' -> listOf(Mark.Strikethrough)
    '=' -> listOf(Mark.Highlight)
    else -> when (signs.count) {
        1 -> listOf(Mark.Italic)
        2 -> listOf(Mark.Bold)
        else -> listOf(Mark.Bold, Mark.Italic)
    }
}

/** The text of the code span opening at [start], and where it ends. */
private fun codeAt(source: String, start: Int): Pair<String, Int>? {
    val fence = source.runLength(start)
    var index = start + fence
    while (index < source.length) {
        if (source[index] != '`') {
            index++
            continue
        }
        val run = source.runLength(index)
        if (run == fence) {
            val text = source.substring(start + fence, index)
            val isPadded = text.length > 2 && text.startsWith(' ') && text.endsWith(' ') && text.isNotBlank()
            return (if (isPadded) text.substring(1, text.length - 1) else text) to index + run
        }
        index += run
    }
    return null
}

/** Where the address that starts at [start] ends: no spaces, and brackets only in pairs. */
internal fun addressEnd(source: String, start: Int): Int {
    fun isInside(char: Char) = char != '(' && char != ')' && !char.isWhitespace()
    var index = start
    while (index < source.length) {
        if (source[index] == '(') {
            var close = index + 1
            while (close < source.length && isInside(source[close])) close++
            if (source.getOrNull(close) != ')') break
            index = close
        } else if (!isInside(source[index])) {
            break
        }
        index++
    }
    return index
}

/** For each "[" where its "]" is, or -1. Found in one pass, so a line full of them stays quick. */
private fun bracketEnds(source: String): IntArray {
    val ends = IntArray(source.length) { -1 }
    val open = ArrayDeque<Int>()
    var index = 0
    while (index < source.length) {
        when (source[index]) {
            '\\' -> index++
            '`' -> index = (codeAt(source, index)?.second ?: (index + source.runLength(index))) - 1
            '[' -> open.addLast(index)
            ']' -> open.removeLastOrNull()?.let { start -> ends[start] = index }
        }
        index++
    }
    return ends
}

/** The words, the address and the end of the link opening at [start], whose words end at [middle]. */
private fun linkAt(source: String, start: Int, middle: Int): Triple<String, String, Int>? {
    if (middle <= start + 1 || source.getOrNull(middle + 1) != '(') return null
    val end = addressEnd(source, middle + 2)
    if (end == middle + 2 || source.getOrNull(end) != ')') return null
    return Triple(source.substring(start + 1, middle), source.substring(middle + 2, end), end + 1)
}

private fun String.runLength(start: Int): Int {
    var end = start
    while (end < length && this[end] == this[start]) end++
    return end - start
}
