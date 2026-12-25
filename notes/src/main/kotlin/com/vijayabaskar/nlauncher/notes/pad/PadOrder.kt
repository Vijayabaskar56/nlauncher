package com.vijayabaskar.nlauncher.notes.pad

import com.vijayabaskar.nlauncher.notes.Note

/** Pinned notes first, then the last opened. */
fun inPadOrder(notes: List<Note>): List<Note> = notes.sortedWith(compareByDescending(Note::pinned).thenByDescending(Note::openedAt))

/**
 * The order of the pad's pages. It stays as it is while pages turn, and keeps the place of a note that was taken
 * off, so that Undo puts it back where it was.
 */
data class PadOrder(val ids: List<String> = emptyList()) {
    /** The pages: the notes that are there, and [open] even while it is blank and not stored. A note new to the order comes last. */
    fun pages(notes: List<Note>, open: Note?): List<Note> {
        val there = notes.associateByTo(mutableMapOf(), Note::id)
        if (open != null) there[open.id] = open
        val placed = ids.mapNotNull(there::remove)
        return placed + inPadOrder(there.values.toList())
    }

    fun withFirst(id: String) = PadOrder(listOf(id) + (ids - id))

    fun withAfter(id: String, before: String) = PadOrder((ids - id).toMutableList().apply { add(indexOf(before) + 1, id) })

    /** After a pin was put on or taken off: the pinned ones come first, and nothing else moves. */
    fun regrouped(notes: List<Note>): PadOrder {
        val pinned = notes.filter(Note::pinned).mapTo(mutableSetOf(), Note::id)
        return PadOrder(ids.sortedBy { id -> id !in pinned })
    }
}

/** The page to show after [taken] left [pages]: the open one if it is still there, or the one that came up in its place. Null when none is left. */
fun pageAfterTaking(pages: List<Note>, taken: Set<String>, open: String?): Note? {
    val left = pages.filter { note -> note.id !in taken }
    return left.find { note -> note.id == open } ?: left.getOrNull(pages.indexOfFirst { note -> note.id == open }.coerceIn(0, left.lastIndex.coerceAtLeast(0)))
}

/** The notes ticked in All notes. */
data class Picked(val ids: Set<String> = emptySet()) {
    fun toggled(id: String) = Picked(if (id in ids) ids - id else ids + id)

    fun hasAll(shown: List<Note>): Boolean = shown.isNotEmpty() && shown.all { note -> note.id in ids }

    /** All of [shown], or none when they all are. */
    fun toggledAll(shown: List<Note>) = Picked(if (hasAll(shown)) emptySet() else shown.mapTo(mutableSetOf(), Note::id))

    /** Whether Pin takes the pins off: only when every one has one. */
    fun unpins(notes: List<Note>): Boolean = ids.isNotEmpty() && notes.filter { note -> note.id in ids }.all(Note::pinned)

    /** Deleting the whole pad asks first, since Undo is easy to miss. */
    fun asksBeforeDelete(notes: List<Note>): Boolean = notes.size > 1 && notes.all { note -> note.id in ids }
}
