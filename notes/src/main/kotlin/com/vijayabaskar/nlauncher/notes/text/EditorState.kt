package com.vijayabaskar.nlauncher.notes.text

/**
 * What the editor holds: the note, the selection ([start] to [end], equal for a caret) and, after a style is
 * switched with nothing selected, the marks the next letter gets ([typing]). Every edit makes a new one.
 */
data class EditorState(val doc: NoteDoc, val start: Int = 0, val end: Int = start, val typing: Set<Mark>? = null) {
    val isCaret: Boolean get() = start == end

    val selectedLines: IntRange get() = doc.lineAt(start)..doc.lineAt(end)

    /** The marks the format bar shows as on: of everything selected, or of the next letter typed. */
    val marks: Set<Mark>
        get() {
            if (isCaret) return typing ?: styleOfTyping(start, start).marks
            val selected = markable(start, end)
            return Mark.entries.filterTo(mutableSetOf()) { mark ->
                selected.isNotEmpty() && selected.all { (line, column) -> mark in doc.lines[line].styles[column].marks }
            }
        }

    /** The address of the link the caret or selection starts in. */
    val link: String?
        get() {
            val line = doc.lines[doc.lineAt(start)]
            val column = start - doc.startOf(doc.lineAt(start))
            return line.styles.getOrNull(column)?.link ?: line.styles.getOrNull(column - 1)?.link?.takeIf { isCaret }
        }

    /** Whether all the selected lines are of this kind; the number or tick makes no difference. */
    fun isKind(kind: LineKind): Boolean = selectedLines.all { index -> doc.lines[index].kind.isLike(kind) }
}

internal fun LineKind.isLike(other: LineKind): Boolean = when (this) {
    is LineKind.Numbered, is LineKind.Task, is LineKind.Code -> this::class == other::class
    else -> this == other
}

fun EditorState.select(start: Int, end: Int): EditorState {
    val last = doc.text.length
    val from = minOf(start, end).coerceIn(0, last)
    val to = maxOf(start, end).coerceIn(0, last)
    return if (from == this.start && to == this.end) this else copy(start = from, end = to, typing = null)
}

/** The state after the keyboard replaced [from] to [to] with [inserted]. See [shortcut] for what that may set off. */
fun EditorState.typed(from: Int, to: Int, inserted: String): EditorState {
    val last = doc.text.length
    if (from !in 0..last || to !in from..last) return typed(from.coerceIn(0, last), to.coerceIn(from.coerceIn(0, last), last), inserted)
    val text = inserted.withPlainBreaks().replace(IMAGE_CHARACTER, "")
    // Some keyboards send a word and the Enter after it in one go.
    if (text.length > 1 && text.indexOf('\n') == text.lastIndex) return typed(from, to, text.dropLast(1)).let { it.entered(it.start, it.start) }
    // Some keyboards type what they paste.
    if (text.length > 1 && '\n' in text) return pasted(from, to, text)
    if (text == "\n") return entered(from, to)
    // A keyboard replaces the whole word for each letter, so only what differs takes a new look.
    val old = doc.text.substring(from, to)
    val same = old.commonPrefixWith(text).length
    val sameAtEnd = old.drop(same).commonSuffixWith(text.drop(same)).length
    val start = from + same
    val end = to - sameAtEnd
    val added = text.substring(same, text.length - sameAtEnd)
    val style = styleOfTyping(start, end)
    val next = spliced(start, end, listOf(NoteLine(added, styles = List(added.length) { style })))
    return if (sameAtEnd == 0) next else next.select(next.start + sameAtEnd, next.start + sameAtEnd)
}

/** Text from elsewhere in place of [from] to [to], read as Markdown. */
fun EditorState.pasted(from: Int, to: Int, markdown: String): EditorState = pasted(from, to, Fragment.ofMarkdown(markdown))

/** Puts [fragment] in place of [from] to [to]. In a code block only its letters count. */
fun EditorState.pasted(from: Int, to: Int, fragment: Fragment): EditorState {
    if (from == to && fragment.cut?.let { cut -> cut.at == from && cut.left == doc } == true) return EditorState(fragment.cut.whole, from + fragment.cut.length)
    val line = doc.lines[doc.lineAt(from)]
    if (line.kind is LineKind.Code) return spliced(from, to, fragment.letters.split('\n').map { text -> NoteLine(text, line.kind) })
    val pasted = fragment.lines
    // A picture joins no words, before it or after it.
    val fitsHere = line.kind == LineKind.Text && from == doc.startOf(doc.lineAt(from))
    val before = if (pasted.first().kind is LineKind.Image && !fitsHere) listOf(NoteLine("")) else emptyList()
    val after = if (pasted.last().kind is LineKind.Image && to != doc.endOf(doc.lineAt(to))) listOf(NoteLine("")) else emptyList()
    return spliced(from, to, before + pasted + after)
}

/** Enter: a list, quote or code block goes on, and ends when there is nothing on its line. */
private fun EditorState.entered(from: Int, to: Int): EditorState {
    val index = doc.lineAt(from)
    val line = doc.lines[index]
    val column = from - doc.startOf(index)
    if (from == to && line.text.isEmpty() && line.kind != LineKind.Text) {
        val goesOn = line.kind is LineKind.Code && doc.lines.getOrNull(index + 1)?.kind == line.kind
        if (line.level > 0) return outdented()
        if (!goesOn) return withLine(index, line.copy(kind = LineKind.Text))
    }
    val fence = if (from == to && line.kind == LineKind.Text && column == line.text.length) CodeStart.matchEntire(line.text) else null
    if (fence != null) return withLine(index, NoteLine("", LineKind.Code(fence.groupValues[1]))).select(from - column, from - column)

    val next = when (val kind = line.kind) {
        is LineKind.Heading, is LineKind.Image -> LineKind.Text
        is LineKind.Task -> LineKind.Task(done = false)
        else -> kind
    }
    // Enter before the first letter pushes the line down as it is, with an empty one above.
    val pushesDown = column == 0 && to < doc.endOf(doc.lineAt(to))
    val level = if (next is LineKind.Item) line.level else 0
    return spliced(
        from,
        to,
        listOf(NoteLine("", if (pushesDown) next else line.kind, level), NoteLine("", if (pushesDown) line.kind else next, level)),
        keepsKinds = true,
    )
}

private val CodeStart = Regex("```([A-Za-z0-9+#-]*)")

/** Backspace before the first letter of a list item, heading, quote or code line makes it plain. Null when it is. */
fun EditorState.withoutLineMark(): EditorState? {
    val index = doc.lineAt(start)
    val line = doc.lines[index]
    if (!isCaret || start != doc.startOf(index) || line.kind == LineKind.Text || line.kind is LineKind.Image) return null
    return withLine(index, line.copy(kind = LineKind.Text, level = 0))
}

/** What the Markdown the caret just finished turns into, such as "- " or "**bold**". Null when it finished none. */
fun EditorState.shortcut(): EditorState? {
    val index = doc.lineAt(start)
    val line = doc.lines[index]
    val column = start - doc.startOf(index)
    if (!isCaret || line.kind is LineKind.Code || column == 0) return null
    val before = line.text.substring(0, column)
    if (before.endsWith(' ')) {
        val kind = kindWrittenAs(before.dropLast(1), line.kind) ?: return null
        val made = line.part(column, line.text.length).copy(kind = kind, level = line.level)
        return withLine(index, made).select(start - column, start - column)
    }
    linkShortcut(line, before)?.let { (range, words, address) ->
        val styles = line.styles.subList(range.first + 1, range.first + 1 + words.length).map { style -> style.copy(link = address) }
        return finished(line, range, words, styles)
    }
    for ((sign, pattern, marks) in InlineShortcuts) {
        if (before.last() != sign) continue
        val match = pattern.find(before) ?: continue
        if (Mark.Code !in marks && before.isLeftAloneAt(match.range.first)) continue
        val words = match.groups[1]!!.range
        if (Mark.Code in line.styles[match.range.first].marks || Mark.Code in line.styles[column - 1].marks) return null
        return finished(line, match.range, match.groupValues[1], line.styles.subList(words.first, words.last + 1).map { style -> style.copy(marks = style.marks + marks) })
    }
    return null
}

/** The signs at [range] of the caret's line give way to [words]. */
private fun EditorState.finished(line: NoteLine, range: IntRange, words: String, styles: List<Style>): EditorState =
    spliced(doc.startOf(doc.lineAt(start)) + range.first, start, listOf(NoteLine(words, styles = styles)))
        // The next letter goes back to how the text looked before the signs.
        .copy(typing = line.styles[range.first].marks)

/** Whether signs at [at] are not meant as marks: in code that is not closed yet, or in an address. */
private fun String.isLeftAloneAt(at: Int): Boolean {
    if ((0 until at).count { index -> this[index] == '`' } % 2 == 1) return true
    val word = substring(0, at).takeLastWhile { char -> !char.isWhitespace() }
    return "://" in word || word.startsWith("www.")
}

/** The "[words](address)" that [before] ends with: where it stands, its words and its address. */
private fun linkShortcut(line: NoteLine, before: String): Triple<IntRange, String, String>? {
    if (!before.endsWith(')')) return null
    val middle = before.lastIndexOf("](")
    val start = if (middle < 0) -1 else before.lastIndexOfAny(charArrayOf('[', ']'), middle - 1)
    if (start < 0 || before[start] != '[' || start + 1 == middle || addressEnd(before, middle + 2) != before.lastIndex || middle + 2 == before.lastIndex) return null
    if (before.isLeftAloneAt(start) || Mark.Code in line.styles[start].marks) return null
    return Triple(start..before.lastIndex, before.substring(start + 1, middle), before.substring(middle + 2, before.lastIndex))
}

private fun kindWrittenAs(mark: String, now: LineKind): LineKind? = when {
    (now == LineKind.Text || now == LineKind.Bullet) && mark in listOf("[]", "[ ]") -> LineKind.Task(done = false)
    (now == LineKind.Text || now == LineKind.Bullet) && mark in listOf("[x]", "[X]") -> LineKind.Task(done = true)
    now != LineKind.Text -> null
    mark in listOf("#", "##", "###") -> LineKind.Heading(mark.length)
    mark in listOf("-", "*", "+") -> LineKind.Bullet
    mark == ">" -> LineKind.Quote
    mark == "```" -> LineKind.Code()
    else -> NumberMark.matchEntire(mark)?.let { match -> LineKind.Numbered(match.groupValues[1].toInt()) }
}

private val NumberMark = Regex("""([0-9]{1,9})\.""")

/** Marks closed by the last sign typed. One sign inside a word, as in 5*6*7, is left alone. */
private val InlineShortcuts: List<InlineShortcut> = listOf(
    wrappedIn("""\*\*\*""", '*', Mark.Bold, Mark.Italic),
    wrappedIn("""\*\*""", '*', Mark.Bold),
    wrappedIn("""\*""", '*', Mark.Italic),
    wrappedIn("__", '_', Mark.Bold),
    wrappedIn("_", '_', Mark.Italic),
    wrappedIn("~~", '~', Mark.Strikethrough),
    wrappedIn("==", '=', Mark.Highlight),
    wrappedIn("`", '`', Mark.Code),
    InlineShortcut('>', Regex("""<u>([^<]+)</u>\z"""), setOf(Mark.Underline)),
)

/** Text that takes [marks] once [sign] is typed at the end of what [pattern] finds. */
private data class InlineShortcut(val sign: Char, val pattern: Regex, val marks: Set<Mark>)

private fun wrappedIn(signs: String, sign: Char, vararg marks: Mark) =
    InlineShortcut(sign, Regex("""(?<![\p{L}\p{N}\$sign])$signs((?!\s)[^\$sign]+(?<!\s))$signs\z"""), marks.toSet())

/** Turns [mark] on for the selection, or off when all of it has it. With only a caret, it is for the next letter. */
fun EditorState.toggled(mark: Mark): EditorState {
    val isOn = mark in marks
    if (isCaret) return copy(typing = if (isOn) marks - mark else marks + mark)
    val changes = markable(start, end).groupBy({ (line, _) -> line }, { (_, column) -> column })
    return copy(
        doc = NoteDoc(
            doc.lines.mapIndexed { index, line ->
                val columns = changes[index]?.toSet() ?: return@mapIndexed line
                line.copy(
                    styles = line.styles.mapIndexed { column, style ->
                        if (column !in columns) style else style.copy(marks = if (isOn) style.marks - mark else style.marks + mark)
                    },
                )
            },
        ),
        typing = null,
    )
}

/** The characters from [from] to [to] that can carry marks, by line and column. */
private fun EditorState.markable(from: Int, to: Int): List<Pair<Int, Int>> = buildList {
    for (index in doc.lineAt(from)..doc.lineAt(to)) {
        val line = doc.lines[index]
        if (line.kind is LineKind.Code || line.kind is LineKind.Image) continue
        val start = doc.startOf(index)
        for (column in maxOf(0, from - start) until minOf(line.text.length, to - start)) add(index to column)
    }
}

/** Makes the selected lines [kind], or plain again when they all are. */
fun EditorState.toggledKind(kind: LineKind): EditorState {
    val made = if (isKind(kind)) LineKind.Text else kind
    val selected = selectedLines
    return copy(
        doc = doc.changingLists(selected) { lines ->
            lines.mapIndexed { index, line ->
                if (index !in selected || line.kind is LineKind.Image) return@mapIndexed line
                line.copy(
                    kind = made,
                    level = if (made is LineKind.Item) line.level else 0,
                    styles = if (made is LineKind.Code) plainStyles(line.text.length) else line.styles,
                )
            }
        },
        typing = null,
    )
}

fun EditorState.indented(): EditorState = copy(doc = doc.withItemsShifted(selectedLines, deeper = true))

fun EditorState.outdented(): EditorState = copy(doc = doc.withItemsShifted(selectedLines, deeper = false))

/** Ticks the task on [line], or unticks it. */
fun EditorState.ticked(line: Int): EditorState {
    val task = doc.lines.getOrNull(line)?.kind as? LineKind.Task ?: return this
    return copy(doc = NoteDoc(doc.lines.replaced(line, doc.lines[line].copy(kind = LineKind.Task(!task.done)))))
}

/** Moves the item on [line] and what is nested in it to before line [gap]. The caret stays with its words. */
fun EditorState.moved(line: Int, gap: Int): EditorState {
    if (!doc.canDrop(line, gap)) return this
    val next = doc.withItemMoved(line, gap)
    val block = line until doc.blockEnd(line)
    val to = doc.movedTo(line, gap)
    fun follow(offset: Int): Int {
        val at = doc.lineAt(offset)
        val now = when {
            at in block -> to + at - line
            at > block.last && at < gap -> at - block.count()
            at < line && at >= gap -> at + block.count()
            else -> at
        }
        return next.startOf(now) + offset - doc.startOf(at)
    }
    // Of a selection that reaches past the moved lines, only the caret stays.
    val keeps = selectedLines.first in block == selectedLines.last in block
    return EditorState(next, follow(start), if (keeps) maxOf(follow(start), follow(end)) else follow(start), typing)
}

/** Links the selection to [address], or the link around the caret, or types the address there. Null takes a link away. */
fun EditorState.withLink(address: String?): EditorState {
    val index = doc.lineAt(start)
    val line = doc.lines[index]
    if (line.kind is LineKind.Code || line.kind is LineKind.Image) return this
    val now = link
    val lineStart = doc.startOf(index)
    val (from, to) = when {
        !isCaret -> start to end
        now != null -> {
            val inside = if (line.styles.getOrNull(start - lineStart)?.link == now) start - lineStart else start - lineStart - 1
            var first = inside
            var last = inside
            while (first > 0 && line.styles[first - 1].link == now) first--
            while (last < line.text.lastIndex && line.styles[last + 1].link == now) last++
            lineStart + first to lineStart + last + 1
        }
        address == null -> return this
        else -> {
            val style = styleOfTyping(start, start).copy(link = address)
            return spliced(start, start, listOf(NoteLine(address, styles = List(address.length) { style })))
        }
    }
    val lines = doc.lines.toMutableList()
    markable(from, to).groupBy({ (at, _) -> at }, { (_, column) -> column }).forEach { (at, columns) ->
        val styles = lines[at].styles.toMutableList()
        for (column in columns) styles[column] = styles[column].copy(link = address)
        lines[at] = lines[at].copy(styles = styles)
    }
    return copy(doc = NoteDoc(lines), typing = null)
}

/** [typed] as an address a link can hold, or null when it says nothing. */
fun linkAddress(typed: String): String? {
    val address = typed.trim()
    if (address.isEmpty()) return null
    val whole = when {
        Regex("[A-Za-z][A-Za-z0-9+.-]*:.+").matches(address) -> address
        '@' in address && '/' !in address -> "mailto:$address"
        else -> "https://$address"
    }
    if (addressEnd(whole, 0) == whole.length) return whole
    return buildString {
        for (char in whole) append(if (char == '(') "%28" else if (char == ')') "%29" else if (char.isWhitespace()) "%20" else char)
    }
}

/** Puts a picture on a line of its own under the caret's line, or in its place when that is empty. */
fun EditorState.withImage(path: String): EditorState {
    val index = doc.lineAt(end)
    val isEmpty = doc.lines[index].let { line -> line.text.isEmpty() && line.kind == LineKind.Text }
    val at = if (isEmpty) index else index + 1
    val next = doc.changingLists(index..index) { lines ->
        // With somewhere to go on writing.
        val below = lines.drop(index + 1).ifEmpty { listOf(NoteLine("")) }
        lines.take(at) + NoteLine(IMAGE_CHARACTER, LineKind.Image(path)) + below
    }
    return EditorState(next, next.startOf(at + 1))
}

/** How a letter typed over [from] to [to] looks: like the one it replaces or follows. A link ends with its words. */
private fun EditorState.styleOfTyping(from: Int, to: Int): Style {
    val index = doc.lineAt(from)
    val line = doc.lines[index]
    val column = from - doc.startOf(index)
    if (line.kind is LineKind.Code || line.kind is LineKind.Image) return Style.Plain
    val next = line.styles.getOrNull(column)
    val style = when {
        to > from && next != null -> next
        column == 0 -> Style.Plain
        else -> line.styles[column - 1].let { previous -> if (previous.link == next?.link) previous else previous.copy(link = null) }
    }
    return if (typing == null) style else style.copy(marks = typing)
}

/**
 * Puts [fragment] in place of [from] to [to], joined to what is left of the lines at both ends, with the
 * caret after it. Those lines keep their kinds, unless [keepsKinds] or an end is left empty.
 */
private fun EditorState.spliced(from: Int, to: Int, fragment: List<NoteLine>, keepsKinds: Boolean = false): EditorState {
    val firstIndex = doc.lineAt(from)
    val lastIndex = doc.lineAt(to)
    val first = doc.lines[firstIndex]
    val last = doc.lines[lastIndex]
    val before = first.part(0, from - doc.startOf(firstIndex))
    val after = last.part(to - doc.startOf(lastIndex), last.text.length)
    val isPlain = { line: NoteLine -> line.kind == LineKind.Text }

    val made = fragment.toMutableList()
    val caretLine = made.lastIndex
    val caretColumn = made.last().text.length + if (caretLine == 0) before.text.length else 0
    if (!keepsKinds) {
        // Pasting a list into an empty line starts the list there.
        val endsInBreak = caretLine > 0 && made.last().let { line -> line.text.isEmpty() && isPlain(line) } && after.text.isNotEmpty()
        val takesKind = before.text.isEmpty() && (endsInBreak || (!isPlain(made.first()) && isPlain(first)))
        // Deleting whole lines leaves the line after them as it was.
        val kept = if (firstIndex != lastIndex && before.text.isEmpty() && made.all { it.text.isEmpty() } && after.text.isNotEmpty()) last else first
        val startsList = first.kind is LineKind.Numbered && kept.kind is LineKind.Numbered
        if (!takesKind) made[0] = made[0].copy(kind = if (startsList) first.kind else kept.kind, level = kept.level)
        // Whole lines keep what they are, and so does the line they are put before.
        if (endsInBreak) made[caretLine] = made[caretLine].copy(kind = last.kind, level = last.level)
    }
    // A picture is never drawn into the line above it.
    val keepsImage = last.kind is LineKind.Image && after.text.isNotEmpty() && firstIndex != lastIndex &&
        (before.text.isNotEmpty() || made.any { line -> line.text.isNotEmpty() })
    made[0] = made[0].joined(before, made[0], made[0].kind, made[0].level)
    if (keepsImage) {
        made += last
    } else {
        val takesImage = last.kind is LineKind.Image && after.text.isNotEmpty()
        val kind = if (takesImage) last.kind else made[caretLine].kind
        made[caretLine] = made[caretLine].joined(made[caretLine], after, kind, if (takesImage) 0 else made[caretLine].level)
    }

    val settled = made.map { line -> line.settled() }
    val newLines = settled.flatten()
    // Letters typed beside a picture went to a line of their own, one break further on.
    val breaks = settled[caretLine].let { parts ->
        var left = caretColumn
        parts.takeWhile { part -> (left > part.text.length).also { passes -> if (passes) left -= part.text.length } }.size
    }
    val caret = doc.startOf(firstIndex) + settled.take(caretLine).flatten().sumOf { line -> line.text.length + 1 } + caretColumn + breaks

    val replace = { lines: List<NoteLine> -> lines.take(firstIndex) + newLines + lines.drop(lastIndex + 1) }
    // Words on a blank line end the list around it, and a line that goes blank no longer does.
    val onlyWords = firstIndex == lastIndex && newLines.size == 1 && newLines.single().kind == first.kind &&
        (first.kind != LineKind.Text || first.text.isBlank() == newLines.single().text.isBlank())
    val next = if (onlyWords) NoteDoc(replace(doc.lines)) else doc.changingLists(firstIndex..lastIndex, replace)
    return EditorState(next, caret)
}

private fun NoteLine.joined(left: NoteLine, right: NoteLine, kind: LineKind, level: Int) =
    copy(text = left.text + right.text, styles = left.styles + right.styles, kind = kind, level = level)

/** The line, or the lines it must become: a picture stands alone, and code has no marks. */
private fun NoteLine.settled(): List<NoteLine> = when (kind) {
    is LineKind.Code -> listOf(if (styles.all { it == Style.Plain }) this else copy(styles = plainStyles(text.length)))
    is LineKind.Image -> {
        val at = text.indexOf(IMAGE_CHARACTER)
        fun words(from: Int, to: Int) = part(from, to).copy(kind = LineKind.Text)
        when {
            at < 0 -> listOf(words(0, text.length))
            else -> listOfNotNull(
                words(0, at).takeIf { it.text.isNotEmpty() },
                part(at, at + 1),
                words(at + 1, text.length).takeIf { it.text.isNotEmpty() },
            )
        }
    }
    else -> listOf(this)
}

private fun NoteLine.part(from: Int, to: Int): NoteLine =
    if (from == 0 && to == text.length) this else copy(text = text.substring(from, to), styles = styles.subList(from, to).toList())

private fun EditorState.withLine(index: Int, line: NoteLine): EditorState =
    copy(doc = doc.changingLists(index..index) { lines -> lines.replaced(index, line) }, typing = null)

private fun List<NoteLine>.replaced(index: Int, line: NoteLine): List<NoteLine> = toMutableList().also { lines -> lines[index] = line }
