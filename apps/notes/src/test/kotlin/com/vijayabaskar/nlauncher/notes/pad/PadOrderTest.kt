package com.vijayabaskar.nlauncher.notes.pad

import com.vijayabaskar.nlauncher.notes.Note
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PadOrderTest {
    private fun note(id: String, openedAt: Long = 0, pinned: Boolean = false) = Note(id, "note $id", 0, openedAt, pinned)

    private fun List<Note>.ids() = joinToString("", transform = Note::id)

    private val notes = listOf(note("a", 3), note("b", 5), note("c", 1, pinned = true), note("d", 4))

    @Test
    fun pinnedNotesComeFirstAndThenTheLastOpened() {
        assertEquals("cbda", inPadOrder(notes).ids())
        assertEquals("cbda", PadOrder().pages(notes, null).ids())
    }

    @Test
    fun theOrderStaysWhenAnotherPageIsOpened() {
        val order = PadOrder(listOf("c", "b", "d", "a"))
        val opened = notes.map { note -> if (note.id == "a") note.copy(openedAt = 9) else note }

        assertEquals("cbda", order.pages(opened, null).ids())
    }

    @Test
    fun aNoteTakenOffComesBackWhereItWas() {
        val order = PadOrder(listOf("c", "b", "d", "a"))

        assertEquals("cda", order.pages(notes.filter { it.id != "b" }, null).ids())
        assertEquals("cbda", order.pages(notes, null).ids())
    }

    @Test
    fun aBlankNewPageIsOnThePadThoughItIsNotStored() {
        val order = PadOrder(listOf("c", "b", "d", "a")).withFirst("n")

        assertEquals("ncbda", order.pages(notes, note("n")).ids())
        assertEquals("cbda", order.pages(notes, note("b")).ids())
        assertEquals("cbxda", PadOrder(listOf("c", "b", "d", "a")).withAfter("x", before = "b").pages(notes + note("x"), null).ids())
    }

    @Test
    fun aPinMovesOnlyThatNote() {
        val order = PadOrder(listOf("c", "b", "d", "a"))
        val pinned = notes.map { note -> if (note.id == "d") note.copy(pinned = true) else note }

        assertEquals(listOf("c", "d", "b", "a"), order.regrouped(pinned).ids)
        assertEquals(listOf("c", "b", "d", "a"), order.regrouped(notes).ids)
    }

    @Test
    fun theNextPageComesUpWhenOneIsTaken() {
        fun after(taken: String, open: String) = pageAfterTaking(notes, taken.map(Char::toString).toSet(), open)?.id

        assertEquals("b", after("a", open = "a"))
        assertEquals("the last page shows the one before", "c", after("d", open = "d"))
        assertEquals("another one was taken", "b", after("a", open = "b"))
        assertNull(after("abcd", open = "a"))
        // The open page was blank, and so in no list.
        assertEquals("b", after("a", open = "n"))
    }

    @Test
    fun picking() {
        val picked = Picked().toggled("a").toggled("c").toggled("a")

        assertEquals(setOf("c"), picked.ids)
        assertTrue(picked.unpins(notes))
        assertFalse(picked.toggled("a").unpins(notes))
        assertFalse(Picked().unpins(notes))
        val all = picked.toggledAll(notes)
        assertTrue(all.hasAll(notes))
        assertEquals(emptySet<String>(), all.toggledAll(notes).ids)
        assertTrue(all.asksBeforeDelete(notes))
        assertFalse(picked.asksBeforeDelete(notes))
        assertFalse("one note is not a whole pad", Picked(setOf("a")).asksBeforeDelete(notes.take(1)))
    }
}
