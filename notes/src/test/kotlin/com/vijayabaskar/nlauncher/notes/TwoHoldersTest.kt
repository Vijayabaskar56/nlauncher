package com.vijayabaskar.nlauncher.notes

import android.os.Looper
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The Home widget and the Notes screen: two view models on one store, each taking in what the other did. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TwoHoldersTest {
    private val scope = CoroutineScope(Dispatchers.IO + Job())
    private val folder = Files.createTempDirectory("notes-two-holders").toFile()
    private val store = NoteStore(scope, NoteImages(File(folder, "images"))) { File(folder, "notes.json") }
    private var now = 1_000L
    private val widget by lazy { NotesViewModel(store) { ++now } }
    private val screen by lazy { NotesViewModel(store) { ++now } }

    @After
    fun stop() = scope.cancel()

    /** Lets the IO writes and the main-thread collectors finish. */
    private fun settle() = repeat(50) {
        Thread.sleep(10)
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun bothOpen(id: String) {
        widget.open(id)
        screen.open(id)
        settle()
    }

    @Test
    fun wordsTypedInOneShowInTheOther() {
        store.save(Note("1", "Milk", 1))
        bothOpen("1")

        screen.type(4, 4, " and eggs")
        settle()

        assertEquals("Milk and eggs", widget.openNote!!.note.text)
        assertEquals("Milk and eggs", widget.openNote!!.editor.doc.text)
    }

    @Test
    fun typingIsNotTakenForSomeoneElses() {
        store.save(Note("1", "Milk", 1))
        bothOpen("1")

        widget.type(4, 4, "!")
        settle()

        assertTrue("the editor was replaced, and its history with it", widget.openNote!!.history.canUndo)
        assertEquals("Milk!", screen.openNote!!.editor.doc.text)
    }

    @Test
    fun aPageTornOffInOneLeavesThePadOfTheOther() {
        store.save(Note("1", "Milk", 1))
        store.save(Note("2", "Eggs", 2))
        bothOpen("1")

        screen.tearOff(setOf("1"))
        settle()

        assertEquals("2", widget.openNote!!.id)
        assertEquals(listOf("2"), widget.pages.map(Note::id))
    }

    @Test
    fun theLastPageTornOffInOneLeavesABlankOneInTheOther() {
        store.save(Note("1", "Milk", 1))
        bothOpen("1")

        screen.tearOff(setOf("1"))
        settle()

        assertTrue(widget.openNote!!.note.isBlank)
    }

    @Test
    fun theNoteOpenedInOneComesUpInTheOther() {
        store.save(Note("1", "Milk", 1))
        store.save(Note("2", "Eggs", 2))
        bothOpen("1")

        screen.open("2")
        settle()

        assertEquals("2", widget.openNote!!.id)
        assertEquals("2", screen.openNote!!.id)
    }

    @Test
    fun aNoteStartedInOneComesUpInTheOtherOnceItSaysSomething() {
        store.save(Note("1", "Milk", 1))
        bothOpen("1")

        screen.startNote()
        screen.type(0, 0, "Bread")
        settle()

        assertEquals("Bread", widget.openNote!!.note.text)
        assertEquals(2, widget.pages.size)
    }
}
