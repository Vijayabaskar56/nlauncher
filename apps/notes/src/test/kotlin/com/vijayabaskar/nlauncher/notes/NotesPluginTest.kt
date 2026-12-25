package com.vijayabaskar.nlauncher.notes

import com.vijayabaskar.nlauncher.sdk.Ecosystem
import com.vijayabaskar.nlauncher.sdk.PluginSearch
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
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class NotesPluginTest {
    private val scope = CoroutineScope(Dispatchers.IO + Job())
    private val folder = Files.createTempDirectory("notes-plugin-test").toFile()
    private val store = NoteStore(scope, NoteImages(File(folder, "images"))) { File(folder, "notes.json") }
    private val plugin = NotesPlugin(store)

    @After
    fun stop() = scope.cancel()

    @Test
    fun aMatchCarriesItsIdTitleAndLine() {
        store.save(Note("7", "# Trip\n- [ ] pack **milk**", 1))

        val found = plugin.search("milk", 10).single()

        assertEquals(listOf("note", "7", "Trip", "pack milk"), listOf(found.kind, found.id, found.title, found.snippet))
        assertEquals(Ecosystem.API_VERSION, plugin.apiVersion())
    }

    @Test
    fun aLongNoteAnswersWithAShortItem() {
        repeat(30) { index -> store.save(Note("$index", "milk ".repeat(20_000) + "\n" + "milk ".repeat(20_000), index.toLong())) }

        val found = plugin.search("milk", 1_000)

        assertEquals(PluginSearch.MAX_ITEMS, found.size)
        assertTrue(found.all { it.title.length <= PluginSearch.MAX_TITLE_LENGTH && it.snippet.length <= PluginSearch.MAX_SNIPPET_LENGTH })
    }

    @Test
    fun aDeletedNoteIsNotFound() {
        store.save(Note("1", "milk", 1, deletedAt = 1))

        assertEquals(0, plugin.search("milk", 10).size)
    }

    @Test
    fun aTornOffNoteIsNotFound() {
        store.save(Note("1", "milk", 1, tornAt = 1))

        assertEquals(0, plugin.search("milk", 10).size)
    }

    @Test
    fun aNegativeLimitFindsNothing() {
        store.save(Note("1", "milk", 1))

        assertEquals(0, plugin.search("milk", -5).size)
    }
}
