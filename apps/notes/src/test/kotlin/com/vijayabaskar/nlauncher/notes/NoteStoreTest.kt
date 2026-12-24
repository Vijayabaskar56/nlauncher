package com.vijayabaskar.nlauncher.notes

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NoteStoreTest {
    private val directory: File = Files.createTempDirectory("notes-test").toFile()
    private val file = File(directory, "notes.json")
    private val pictures = File(directory, "images")
    private val images = NoteImages(pictures)
    private var now = 0L

    private fun TestScope.store(job: Job = Job(backgroundScope.coroutineContext[Job])) =
        NoteStore(CoroutineScope(UnconfinedTestDispatcher(testScheduler) + job), images, { now }) { file }

    private suspend fun NoteStore.texts() = notes.first().map(Note::text)

    @Test
    fun aSavedNoteIsThereAfterARestart() = runTest {
        val process = Job()
        store(process).save(Note("1", "Milk", 1))
        runCurrent()
        process.cancelAndJoin()

        assertEquals(listOf("Milk"), store().texts())
    }

    @Test
    fun anEditShowsBeforeItIsWritten() = runTest {
        val store = store()

        repeat(50) { typed -> store.save(Note("1", "Milk".repeat(typed + 1), typed.toLong())) }

        assertEquals(listOf("Milk".repeat(50)), store.texts())
    }

    @Test
    fun aDeletedNoteIsGoneAndComesBackWhereItWas() = runTest {
        val store = store()
        val older = Note("1", "Older", 1)
        store.save(older)
        store.save(Note("2", "Newer", 2))

        store.saveAll(mapOf("1" to null))
        assertEquals(listOf("Newer"), store.texts())

        store.save(older)
        assertEquals(listOf("Newer", "Older"), store.texts())
    }

    @Test
    fun anUnreadableFileIsKeptAsideAndNotLost() = runTest {
        file.writeText("{\"notes\": [{\"id\"")

        assertEquals(emptyList<String>(), store().texts())
        assertEquals("{\"notes\": [{\"id\"", File(directory, "notes.json.unreadable").readText())
    }

    @Test
    fun anUnreadableFilesErrorDoesNotQuoteTheNotes() = runTest {
        val error = runCatching { NotesSerializer.readFrom("{\"notes\": [\"secret\"]}".byteInputStream()) }.exceptionOrNull()

        assertFalse(generateSequence(error, Throwable::cause).any { "secret" in it.message.orEmpty() })
    }

    @Test
    fun aNoteThatCannotBeWrittenIsKeptInMemoryAndSaidSo() = runTest {
        // A folder where the file should go: every write fails.
        val blocked = File(directory, "blocked").apply { writeText("a file, not a folder") }
        val store = NoteStore(CoroutineScope(UnconfinedTestDispatcher(testScheduler) + Job()), images) { File(blocked, "notes.json") }

        store.save(Note("1", "Milk", 1))
        runCurrent()

        assertTrue(store.saveFailed.value)
        assertEquals(listOf("Milk"), store.texts())
    }

    @Test
    fun aWriteThatWorksClearsTheFailure() = runTest {
        var fails = true
        val store = NoteStore(CoroutineScope(UnconfinedTestDispatcher(testScheduler) + Job()), images) { if (fails) throw IOException("full") else file }
        store.save(Note("1", "Milk", 1))
        runCurrent()
        assertTrue(store.saveFailed.value)

        fails = false
        store.save(Note("2", "Eggs", 2))
        runCurrent()

        assertFalse(store.saveFailed.value)
        assertEquals(listOf("Eggs", "Milk"), store.texts())
    }

    /** The same file at the next start, [days] after the first. */
    private suspend fun TestScope.startedAt(days: Int, use: suspend (NoteStore) -> Unit) {
        now = TimeUnit.DAYS.toMillis(days.toLong())
        val process = Job()
        val store = store(process)
        runCurrent()
        use(store)
        runCurrent()
        process.cancelAndJoin()
    }

    @Test
    fun aDeletedNoteGoesOnTheSecondStartThatFindsItsTimeUp() = runTest {
        startedAt(0) { store ->
            store.saveAll(listOf(Note("1", "Milk", 1, deletedAt = 0), Note("2", "Eggs", 2)))
            assertEquals(listOf("Eggs"), store.texts())
            assertEquals(setOf("Milk", "Eggs"), store.all.first().map(Note::text).toSet())
        }
        startedAt(TRASH_DAYS) { store -> assertEquals(2, store.all.first().size) }
        startedAt(TRASH_DAYS + 1) { store -> assertEquals(listOf("Eggs"), store.all.first().map(Note::text)) }
        assertFalse("Milk" in file.readText())
    }

    @Test
    fun aTornOffNoteIsKeptHoweverLongAndIsNotOnThePad() = runTest {
        startedAt(0) { store -> store.save(Note("1", "Milk", 1, tornAt = 0)) }
        for (days in listOf(400, 800, 1200)) startedAt(days) { store ->
            assertEquals(emptyList<String>(), store.texts())
            assertEquals(listOf("Milk"), store.all.first().map(Note::text))
        }
    }

    @Test
    fun aFileWithATextStepOpensWithEveryNoteAndTheNearestSize() = runTest {
        val sizes = (-2..4).associateWith { step ->
            file.writeText("""{"format":1,"notes":[{"id":"1","text":"- [ ] Milk","editedAt":5,"openedAt":6,"pinned":true},{"id":"2","text":"Eggs","editedAt":4,"deletedAt":7}],"settings":{"hideContent":true,"textStep":$step}}""")
            val process = Job()
            val store = store(process)
            assertEquals(
                listOf(Note("1", "- [ ] Milk", 5, openedAt = 6, pinned = true), Note("2", "Eggs", 4, deletedAt = 7)),
                store.all.first(),
            )
            val settings = store.settings.first()
            process.cancelAndJoin()
            assertTrue(settings.hideContent)
            settings.textScale
        }

        assertEquals(mapOf(-2 to 0.9f, -1 to 0.9f, 0 to 1f, 1 to 1.15f, 2 to 1.3f, 3 to 1.45f, 4 to 1.45f), sizes)
    }

    @Test
    fun aFailedSaveIsWrittenOnRetry() = runTest {
        var fails = true
        val store = NoteStore(CoroutineScope(UnconfinedTestDispatcher(testScheduler) + Job()), images) { if (fails) throw IOException("full") else file }
        store.save(Note("1", "Milk", 1))
        runCurrent()
        assertTrue(store.saveFailed.value)

        fails = false
        store.retry()
        runCurrent()

        assertFalse(store.saveFailed.value)
        assertTrue("Milk" in file.readText())
    }

    @Test
    fun notesFromBeforeMarkdownAreBroughtUpToDateOnce() = runTest {
        file.writeText("""{"notes":[{"id":"1","text":"Shop\n[ ] Milk\n[x] Eggs","editedAt":5}]}""")
        val process = Job()
        val store = store(process)

        val note = store.notes.first().single()
        assertEquals(Note("1", "Shop\n- [ ] Milk\n- [x] Eggs", 5), note)
        assertEquals(5, note.openedAt)

        store.save(Note("2", "[ ] typed later", 6))
        runCurrent()
        process.cancelAndJoin()
        assertEquals(listOf("[ ] typed later", "Shop\n- [ ] Milk\n- [x] Eggs"), store().texts())
    }

    @Test
    fun settingsAreKeptBesideTheNotes() = runTest {
        val process = Job()
        val store = store(process)
        store.save(NotesSettings(hideContent = true, textScale = 1.3f, hasTorn = true))
        store.save(Note("1", "Milk", 1))
        runCurrent()
        process.cancelAndJoin()

        assertEquals(NotesSettings(hideContent = true, textScale = 1.3f, hasTorn = true), store().settings.first())
    }

    private fun picture(name: String): String {
        pictures.mkdirs()
        File(pictures, name).writeText("picture")
        return "![](images/$name)"
    }

    @Test
    fun aPictureGoesAtTheStartAfterTheLastNoteThatShowsIt() = runTest {
        val process = Job()
        val store = store(process)
        runCurrent()
        val shared = picture("shared-1x1")
        val own = picture("own-1x1")
        store.saveAll(listOf(Note("1", "$shared\n$own", 1), Note("2", shared, 2, deletedAt = 1)))
        runCurrent()

        store.saveAll(mapOf("1" to null))
        runCurrent()
        // Undo in another note may still want it.
        assertEquals(setOf("shared-1x1", "own-1x1"), pictures.list()!!.toSet())
        process.cancelAndJoin()

        val next = Job()
        store(next).saveAll(mapOf("2" to null))
        runCurrent()
        assertEquals(listOf("shared-1x1"), pictures.list()!!.toList())
        next.cancelAndJoin()

        store()
        runCurrent()
        assertEquals(emptyList<String>(), pictures.list()!!.toList())
    }

    @Test
    fun aStartClearsPicturesNoNoteShows() = runTest {
        val process = Job()
        store(process).saveAll(listOf(Note("1", picture("kept-1x1"), 1), Note("2", picture("deleted-1x1"), 1, deletedAt = 0)))
        runCurrent()
        process.cancelAndJoin()
        picture("orphan-1x1")

        store()
        runCurrent()

        assertEquals(setOf("kept-1x1", "deleted-1x1"), pictures.list()!!.toSet())
    }

    @Test
    fun picturesOfAnUnreadableFileAreKept() = runTest {
        picture("kept-1x1")
        file.writeText("{")

        store()
        runCurrent()

        assertEquals(listOf("kept-1x1"), pictures.list()!!.toList())
    }
}
