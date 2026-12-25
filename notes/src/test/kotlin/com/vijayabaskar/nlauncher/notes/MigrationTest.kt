package com.vijayabaskar.nlauncher.notes

import com.vijayabaskar.nlauncher.notes.text.EditorState
import com.vijayabaskar.nlauncher.notes.text.LineKind
import com.vijayabaskar.nlauncher.notes.text.NoteDoc
import com.vijayabaskar.nlauncher.notes.text.Style
import com.vijayabaskar.nlauncher.notes.text.readMarkdown
import com.vijayabaskar.nlauncher.notes.text.toMarkdown
import com.vijayabaskar.nlauncher.notes.text.typed
import java.io.File
import java.nio.file.Files
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Notes from before Markdown showed every sign as it was typed, but for the two checkbox marks. They still must. */
@OptIn(ExperimentalCoroutinesApi::class)
class MigrationTest {
    private val directory: File = Files.createTempDirectory("notes-migration").toFile()
    private val file = File(directory, "notes.json")

    private fun TestScope.store(job: Job) =
        NoteStore(CoroutineScope(UnconfinedTestDispatcher(testScheduler) + job), NoteImages(File(directory, "images"))) { file }

    /** What format 0 showed: each line's words, and its tick or null. */
    private fun shownBefore(old: String): List<Pair<String, Boolean?>> = old.split('\n').map { line ->
        when {
            line.startsWith("[ ] ") -> line.drop(4) to false
            line.startsWith("[x] ") -> line.drop(4) to true
            else -> line to null
        }
    }

    private fun shownNow(doc: NoteDoc): List<Pair<String, Boolean?>> = doc.lines.map { line ->
        assertTrue("$line", line.kind == LineKind.Text || line.kind is LineKind.Task)
        assertTrue("$line", line.level == 0 && line.styles.all { it == Style.Plain })
        line.text to (line.kind as? LineKind.Task)?.done
    }

    /** Opened, edited, stored in the new format and opened again. */
    private suspend fun TestScope.survives(texts: List<String>) {
        val notes = texts.mapIndexed { index, text ->
            JsonObject(mapOf("id" to JsonPrimitive("$index"), "text" to JsonPrimitive(text), "editedAt" to JsonPrimitive(index)))
        }
        file.writeText(JsonObject(mapOf("notes" to JsonArray(notes))).toString())
        val first = Job()
        val store = store(first)
        runCurrent()
        for (note in store.all.first()) {
            val old = texts[note.id.toInt()]
            assertEquals(shownBefore(old), shownNow(note.doc))
            val end = note.doc.text.length
            store.save(note.copy(text = EditorState(note.doc).typed(end, end, "!").doc.toMarkdown()))
        }
        runCurrent()
        first.cancelAndJoin()

        val second = Job()
        val reopened = store(second).all.first()
        assertEquals(texts.size, reopened.size)
        for (note in reopened) assertEquals(shownBefore(texts[note.id.toInt()] + "!"), shownNow(note.doc))
        second.cancelAndJoin()
    }

    @Test
    fun everySignThatWasShownIsStillShown() = runTest {
        survives(
            listOf(
                "10*20*30 cm", "__init__", "+ 5 euro", "# not a heading", "1. x", "> y", "```", "[a](b)", "==x==", "<u>x</u>", "~~x~~", "C:\\dir \\* x",
                "a\n```\n[x] in a fence\n  b\n```\nc", "![](images/a.jpg)", "![words](images/a.jpg)", "- [ ] dash\n- [x] dash\n[ ] # Milk\n[x] - *Eggs*",
                "  - a\n\t- b\n\n  1. c", "[ ] ", "[ ]", "[X] big", " [ ] in", "\n\nx\n\n", ">", "#", "-", "   ", "x  ", "\tx\t",
            ),
        )
    }

    @Test
    fun randomOldNotesKeepEveryLetterAndTick() = runTest {
        val random = Random(14)
        val starts = listOf("", "", "[ ] ", "[x] ", "[ ]", "[X] ", "- ", "- [ ] ", "* ", "+ ", "1. ", "12. ", "# ", "### ", "> ", ">", "```", "````", "```kt", "![](images/a.jpg)", " ", "    ", "\t")
        val parts = listOf("a", "Milk", " ", "  ", "\t", "*", "**", "***", "_", "__", "~~", "==", "=", "`", "``", "```", "<u>", "</u>", "[", "]", "(", ")", "[a](b)", "![", "!", "\\", "\\\\", "#", ">", "-", "+", ".", "1", "é", "👍", "images/a.jpg")
        repeat(200) {
            survives(
                List(20) {
                    List(random.nextInt(1, 7)) { starts.random(random) + List(random.nextInt(0, 7)) { parts.random(random) }.joinToString("") }.joinToString("\n")
                },
            )
        }
    }

    @Test
    fun ordinaryOldNotesGetNoSignsTheyDoNotNeed() {
        assertEquals("Shop\n- [ ] Milk\n- [x] Eggs, 2 - 3 (large)\n\nC:\\dir", migratedText("Shop\n[ ] Milk\n[x] Eggs, 2 - 3 (large)\n\nC:\\dir"))
        assertEquals("a\nb\nc", readMarkdown(migratedText("a\r\nb\rc")).text)
    }
}
