package com.vijayabaskar.nlauncher.notes

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Looper
import java.io.File
import java.nio.file.Files
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DataSafetyTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val folder = Files.createTempDirectory("notes-safety").toFile()
    private val pictures = File(folder, "images")
    private val file = File(folder, "notes.json")
    private var now = 1_000_000L

    private fun store(job: Job = Job()) = NoteStore(CoroutineScope(Dispatchers.IO + job), NoteImages(pictures), { now }) { file }

    /** Lets the IO writes and the main-thread collectors finish. */
    private fun settle() = repeat(50) {
        Thread.sleep(10)
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun picture(name: String): String {
        pictures.mkdirs()
        File(pictures, name).writeText("picture")
        return "images/$name"
    }

    @Test
    fun undoInACopyStillHasItsPictureAfterTheOriginalIsDeletedForGood() {
        val store = store()
        // The store's start deletes the pictures no note shows yet, so this one comes after it.
        runBlocking { store.all.first() }
        val path = picture("shared-1x1")
        store.save(Note("original", "Milk\n![]($path)", 1))
        val viewModel = NotesViewModel(store) { now }
        viewModel.open("original")
        settle()
        viewModel.duplicate()
        settle()
        // The picture comes out of the copy, then the original goes for good.
        val length = viewModel.openNote!!.editor.doc.text.length
        viewModel.type(length - 1, length, "")
        viewModel.deleteForGood(listOf(Note("original", "", 1)))
        settle()

        viewModel.undo()

        assertEquals(setOf(path), viewModel.openNote!!.editor.doc.images)
        assertTrue("the picture file Undo brought back is gone", File(pictures, "shared-1x1").exists())
    }

    @Test
    fun aPictureForANewEmptyNoteSurvivesTheProcessDyingBehindThePicker() {
        val picked = File(context.cacheDir, "picked.png")
        picked.outputStream().use { Bitmap.createBitmap(30, 20, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it) }
        val process = Job()
        val first = NotesViewModel(store(process)) { now }
        first.startNote()
        val id = first.openNote!!.id
        settle()
        runBlocking { process.cancelAndJoin() }
        // A new process: what onCreate does with the saved note id, then the picker's answer.
        val store = store()
        val viewModel = NotesViewModel(store) { now }
        viewModel.open(id, quiet = true)
        viewModel.addImage(id, context.contentResolver, Uri.fromFile(picked))
        settle()

        assertEquals(1, store.onPad().count { it.doc.images.isNotEmpty() })
    }

    @Test
    fun aSecondUnreadableFileDoesNotReplaceTheFirstOnesCopy() = runBlocking {
        for (content in listOf("{\"first", "{\"second")) {
            val job = Job()
            file.writeText(content)
            store(job).notes.first()
            job.cancelAndJoin()
        }

        val kept = folder.listFiles().orEmpty().filter { "unreadable" in it.name }.map(File::readText)
        assertTrue("kept only $kept", "{\"first" in kept)
    }

    @Test
    fun aClockThatJumpsAheadDoesNotEraseRecentlyDeleted() {
        val job = Job()
        store(job).save(Note("1", "Milk", 1, deletedAt = now))
        settle()
        runBlocking { job.cancelAndJoin() }

        now += TimeUnit.DAYS.toMillis(400)
        store()
        settle()

        assertTrue("the note was erased for good: ${file.readText()}", "Milk" in file.readText())
    }

    @Test
    fun aNoteDueOnTwoStartsADayApartIsErased() {
        val day = TimeUnit.DAYS.toMillis(1)
        val clocks = listOf(0L, 30 * day, 30 * day + day / 2, 31 * day)
        val left = clocks.map { clock ->
            now = clock
            val job = Job()
            val store = store(job)
            if (clock == 0L) store.save(Note("1", "Milk", 1, deletedAt = 0))
            settle()
            runBlocking { job.cancelAndJoin() }
            "Milk" in file.readText()
        }

        assertEquals(listOf(true, true, true, false), left)
    }

    @Test
    fun eachUnreadableFileIsKeptWithEveryPictureAndSaidSo() {
        val path = picture("kept-1x1")
        for (content in listOf("{\"first", "{\"second", "{\"third")) {
            val job = Job()
            file.writeText(content)
            val viewModel = NotesViewModel(store(job)) { now }
            // Opening a note has its own thing to say, and takes nothing from this.
            viewModel.open("gone")
            settle()
            assertEquals(NotesNotice.Missing, viewModel.notice)
            assertEquals(true, viewModel.settings.value?.wasUnreadable)
            runBlocking { job.cancelAndJoin() }
        }
        // Nobody has read it yet, so the next start says it again, and then no more.
        for (says in listOf(true, false)) {
            val job = Job()
            val viewModel = NotesViewModel(store(job)) { now }
            settle()
            assertEquals(says, viewModel.settings.value?.wasUnreadable)
            viewModel.dismissUnreadable()
            settle()
            runBlocking { job.cancelAndJoin() }
        }

        val copies = folder.listFiles().orEmpty().filter { "unreadable" in it.name }.sortedBy(File::getName)
        assertEquals(listOf("{\"first", "{\"second", "{\"third"), copies.map(File::readText))
        // Only the numbered copies are left: the pictures still stay.
        copies.first().delete()
        val next = Job()
        store(next)
        settle()
        assertTrue(File(folder, path).exists())
        runBlocking { next.cancelAndJoin() }

        // With a gap in the numbers, the next copy still replaces none.
        val job = Job()
        file.writeText("{\"fourth")
        store(job)
        settle()
        runBlocking { job.cancelAndJoin() }
        val now = folder.listFiles().orEmpty().filter { "unreadable" in it.name }.map(File::readText).toSet()
        assertEquals(setOf("{\"second", "{\"third", "{\"fourth"), now)
    }

    @Test
    fun aPictureForANoteThatIsNotShownGoesToItsEnd() {
        val picked = File(context.cacheDir, "picked.png")
        picked.outputStream().use { Bitmap.createBitmap(30, 20, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it) }
        val store = store()
        store.saveAll(listOf(Note("1", "Milk", 1), Note("2", "Eggs", 2)))
        val viewModel = NotesViewModel(store) { now }
        viewModel.open("2")
        settle()
        viewModel.addImage("1", context.contentResolver, Uri.fromFile(picked))
        settle()

        assertEquals(1, store.every().first { it.id == "1" }.doc.images.size)
        assertEquals("Eggs", store.every().first { it.id == "2" }.text)
    }
}
