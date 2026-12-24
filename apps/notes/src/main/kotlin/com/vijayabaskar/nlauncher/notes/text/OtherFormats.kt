package com.vijayabaskar.nlauncher.notes.text

/** The note as text anyone can read: list marks stay, the rest of the Markdown goes. */
fun NoteDoc.toPlainText(): String = lines.filterNot { line -> line.kind is LineKind.Image }.joinToString("\n") { line ->
    val mark = when (val kind = line.kind) {
        LineKind.Bullet -> "• "
        is LineKind.Numbered -> "${kind.number}. "
        is LineKind.Task -> if (kind.done) "[x] " else "[ ] "
        else -> ""
    }
    "  ".repeat(line.level) + mark + line.pieces().joinToString("") { (text, style) ->
        if (style.link == null || style.link == text) text else "$text (${style.link})"
    }
}

/** The note as HTML, without its pictures: they are files only this app can read. */
fun NoteDoc.toHtml(): String = buildString {
    // The list tags still open, outermost first. Each has an open <li>.
    val open = ArrayDeque<String>()
    fun closeTo(depth: Int) {
        while (open.size > depth) append("</li></${open.removeLast()}>")
    }
    lines.forEachIndexed { index, line ->
        val kind = line.kind
        if (kind !is LineKind.Item) closeTo(0)
        when (kind) {
            LineKind.Text -> if (line.text.isNotBlank()) append("<p>${line.html()}</p>")
            is LineKind.Heading -> append("<h${kind.level}>${line.html()}</h${kind.level}>")
            LineKind.Quote -> append("<blockquote>${line.html()}</blockquote>")
            is LineKind.Code -> {
                append(if (lines.getOrNull(index - 1)?.kind == kind) "\n" else "<pre><code>")
                append(line.text.escapedHtml())
                if (lines.getOrNull(index + 1)?.kind != kind) append("</code></pre>")
            }
            is LineKind.Image -> Unit
            is LineKind.Item -> {
                val tag = if (kind is LineKind.Numbered) "ol" else "ul"
                closeTo(line.level + 1)
                if (open.size == line.level + 1 && open.last() != tag) closeTo(line.level)
                if (open.size == line.level + 1) {
                    append("</li>")
                } else {
                    val start = (kind as? LineKind.Numbered)?.number ?: 1
                    append(if (start == 1) "<$tag>" else "<$tag start=\"$start\">")
                    open.addLast(tag)
                }
                append("<li>")
                if (kind is LineKind.Task) append(if (kind.done) "☑ " else "☐ ")
                append(line.html())
            }
        }
    }
    closeTo(0)
}

/** The line cut where the look changes. */
internal fun NoteLine.pieces(): List<Pair<String, Style>> = buildList {
    var start = 0
    for (index in 1..text.length) {
        if (index == text.length || styles[index] != styles[start]) {
            add(text.substring(start, index) to styles[start])
            start = index
        }
    }
}

private fun NoteLine.html(): String = pieces().joinToString("") { (text, style) ->
    val marked = style.marks.sorted().foldRight(text.escapedHtml()) { mark, inner -> "<${mark.tag}>$inner</${mark.tag}>" }
    if (style.link == null) marked else "<a href=\"${style.link.escapedHtml()}\">$marked</a>"
}

private val Mark.tag: String
    get() = when (this) {
        Mark.Bold -> "strong"
        Mark.Italic -> "em"
        Mark.Strikethrough -> "s"
        Mark.Underline -> "u"
        Mark.Highlight -> "mark"
        Mark.Code -> "code"
    }

private fun String.escapedHtml(): String =
    replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
