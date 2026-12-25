package com.vijayabaskar.nlauncher.notes.text

/** The line after the last one nested in the item on [line], or after the line itself when it is no item. */
fun NoteDoc.blockEnd(line: Int): Int {
    if (!lines[line].isItem) return line + 1
    return (line + 1..lines.size).first { index ->
        index == lines.size || !lines[index].isItem || lines[index].level <= lines[line].level
    }
}

/** Where the item on [line] goes to change places with the one above it at its own depth, or null at the top. */
fun NoteDoc.gapAbove(line: Int): Int? {
    if (!lines[line].isItem) return null
    val sibling = (line - 1 downTo 0).firstOrNull { index -> !lines[index].isItem || lines[index].level <= lines[line].level } ?: return null
    return sibling.takeIf { isSibling(it, line) }
}

/** Where the item on [line] goes to change places with the one below it at its own depth, or null at the bottom. */
fun NoteDoc.gapBelow(line: Int): Int? {
    if (!lines[line].isItem) return null
    val sibling = blockEnd(line)
    return if (sibling < lines.size && isSibling(sibling, line)) blockEnd(sibling) else null
}

private fun NoteDoc.isSibling(line: Int, other: Int) = lines[line].isItem && lines[line].level == lines[other].level

/** Whether the item on [line] may be dropped before line [gap]: not into itself, nor into a code block. */
fun NoteDoc.canDrop(line: Int, gap: Int): Boolean =
    lines[line].isItem && gap in 0..lines.size && gap !in line..blockEnd(line) &&
        !(gap in 1..lines.lastIndex && lines[gap].kind is LineKind.Code && lines[gap].kind == lines[gap - 1].kind)

/**
 * The item on [line], with everything nested in it, moved to before line [gap]. It keeps its depth where it
 * can: never deeper than the list allows there, and never so shallow that it takes over the items below it.
 */
internal fun NoteDoc.withItemMoved(line: Int, gap: Int): NoteDoc {
    if (!canDrop(line, gap)) return this
    val end = blockEnd(line)
    return changingLists(minOf(line, gap)..maxOf(end, gap)) { lines ->
        val rest = lines.subList(0, line) + lines.subList(end, lines.size)
        val at = movedTo(line, gap)
        val deepest = rest.getOrNull(at - 1)?.takeIf(NoteLine::isItem)?.let { above -> above.level + 1 } ?: 0
        val shallowest = rest.getOrNull(at)?.takeIf(NoteLine::isItem)?.level ?: 0
        val level = lines[line].level.coerceIn(minOf(shallowest, deepest), deepest)
        val block = lines.subList(line, end).map { item -> item.copy(level = item.level + level - lines[line].level) }
        rest.subList(0, at) + block + rest.subList(at, rest.size)
    }
}

/** How deep the item on [line] would sit if it were dropped before line [gap]. */
fun NoteDoc.levelAfterDrop(line: Int, gap: Int): Int = withItemMoved(line, gap).lines[movedTo(line, gap)].level

/** The line where the item on [line] starts after moving to [gap]. */
internal fun NoteDoc.movedTo(line: Int, gap: Int): Int = if (gap <= line) gap else gap - (blockEnd(line) - line)

fun NoteDoc.canIndent(selected: IntRange): Boolean = roots(selected).any { line -> canIndent(lines, line) }

fun NoteDoc.canOutdent(selected: IntRange): Boolean = roots(selected).any { line -> lines[line].level > 0 }

/** The [selected] items one level deeper, or shallower, with everything nested in them. */
internal fun NoteDoc.withItemsShifted(selected: IntRange, deeper: Boolean): NoteDoc = changingLists(selected) { lines ->
    val shifted = lines.toMutableList()
    for (root in roots(selected)) {
        if (if (deeper) !canIndent(shifted, root) else shifted[root].level == 0) continue
        for (index in root until blockEnd(root)) {
            shifted[index] = shifted[index].copy(level = shifted[index].level + if (deeper) 1 else -1)
        }
    }
    shifted
}

/** An item can only go under the one above it. */
private fun canIndent(lines: List<NoteLine>, line: Int): Boolean =
    lines.getOrNull(line - 1)?.let { above -> above.isItem && above.level >= lines[line].level } == true

/** The items of [selected] that are not nested in another selected one. */
private fun NoteDoc.roots(selected: IntRange): List<Int> = buildList {
    var index = selected.first
    while (index <= selected.last) {
        if (lines[index].isItem) add(index)
        index = blockEnd(index)
    }
}

/**
 * The note after [change], with its lists in order again: no item deeper than one below the item above it,
 * and the numbered items from the changed lines on counting on from the one before. Numbers above and
 * elsewhere stay as they were written, since a list may skip some on purpose.
 */
internal fun NoteDoc.changingLists(touched: IntRange, change: (List<NoteLine>) -> List<NoteLine>): NoteDoc {
    // While lines move, each number says where its list starts, so any of them can become the first.
    val before = lines.renumbered(touched) { _, first, _, own -> first ?: own }
    val after = change(before)
    val same = before.zip(after).takeWhile { (old, new) -> old === new }.size
    val sameAtEnd = before.asReversed().zip(after.asReversed()).takeWhile { (old, new) -> old === new }.size
    val changed = minOf(same, touched.first)..maxOf(after.size - sameAtEnd, touched.last)
    val fitted = after.fitted()
    // The first line touched keeps its number too, unless it is another kind of line now.
    val kept = before.zip(fitted).takeWhile { (old, new) -> old.kind.isLike(new.kind) && old.level == new.level }.size.coerceAtMost(touched.first + 1)
    return NoteDoc(
        fitted.renumbered(changed) { index, _, previous, own ->
            val written = if (index < kept) lines[index].kind as? LineKind.Numbered else null
            written?.number ?: previous?.plus(1)?.coerceAtMost(LARGEST_NUMBER) ?: own
        },
    )
}

/** Markdown reads no longer number as an item's. */
private const val LARGEST_NUMBER = 999_999_999

private fun List<NoteLine>.fitted(): List<NoteLine> {
    var deepest = 0
    return map { line ->
        val level = if (line.isItem) minOf(line.level, deepest) else 0
        if (line.isItem) deepest = level + 1 else if (line.kind != LineKind.Text || line.text.isNotBlank()) deepest = 0
        if (level == line.level) line else line.copy(level = level)
    }
}

/** Numbers the lists on and next to the lines [around], from the first and the previous number at each depth. */
private fun List<NoteLine>.renumbered(around: IntRange, number: (index: Int, first: Int?, previous: Int?, own: Int) -> Int): List<NoteLine> {
    var start = (around.first - 1).coerceIn(indices)
    var end = (around.last + 1).coerceIn(indices)
    while (start > 0 && this[start - 1].isItem) start--
    while (end < lastIndex && this[end + 1].isItem) end++
    val firsts = mutableMapOf<Int, Int>()
    val previous = mutableMapOf<Int, Int>()
    return mapIndexed { index, line ->
        val kind = line.kind
        if (index !in start..end) return@mapIndexed line
        val level = if (line.isItem) line.level else -1
        // A shallower line ends the lists inside the one before it; another kind of item ends the numbered one.
        val keeps = { depth: Int -> depth < level || (depth == level && kind is LineKind.Numbered) }
        firsts.keys.retainAll(keeps)
        previous.keys.retainAll(keeps)
        if (kind !is LineKind.Numbered) return@mapIndexed line
        val given = number(index, firsts[level], previous[level], kind.number)
        firsts.putIfAbsent(level, given)
        previous[level] = given
        if (given == kind.number) line else line.copy(kind = LineKind.Numbered(given))
    }
}
