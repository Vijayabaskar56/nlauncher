package com.vijayabaskar.nlauncher.notes

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.inputmethod.CorrectionInfo
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import com.vijayabaskar.nlauncher.notes.text.LineKind
import com.vijayabaskar.nlauncher.notes.text.moved
import com.vijayabaskar.nlauncher.notes.text.pasted
import com.vijayabaskar.nlauncher.notes.text.toggledKind
import com.vijayabaskar.nlauncher.notes.text.withImage
import com.vijayabaskar.nlauncher.notes.text.withLink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** A keyboard can send its next call before the screen has been drawn again. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class ReviewActivityTest {
    @get:Rule
    val rule = createEmptyComposeRule()

    private val context: Context = RuntimeEnvironment.getApplication()
    private val store = NoteStore.getInstance(context)
    private lateinit var scenario: ActivityScenario<NotesActivity>

    @Before
    fun emptyStore() {
        store.clear()
    }

    private fun open(text: String, test: () -> Unit) {
        store.save(Note("1", text, 1))
        ActivityScenario.launch<NotesActivity>(Intent(Intent.ACTION_MAIN).setComponent(ComponentName(context, NotesActivity::class.java))).use {
            scenario = it
            rule.waitUntil { runCatching { field { true } }.getOrDefault(false) }
            test()
        }
    }

    private fun <T> field(use: NoteField.() -> T): T {
        rule.waitForIdle()
        var result: Result<T>? = null
        scenario.onActivity { result = runCatching { it.window.decorView.noteField()!!.use() } }
        rule.waitForIdle()
        return result!!.getOrThrow()
    }

    private fun NoteField.keyboard(): InputConnection = onCreateInputConnection(EditorInfo())!!

    private fun stored(): String = store.onPad().single().text

    private fun clip(text: String) =
        context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(null, text))

    @Test
    fun enterAtTheEndOfAnItemKeepsItsBulletOnScreen() = open("- a") {
        field {
            keyboard().apply {
                setSelection(1, 1)
                commitText("\n", 1)
            }
        }

        // Each of the two items has its own bullet span.
        assertEquals(listOf(0, 2), field { text.getSpans(0, text.length, android.text.style.LeadingMarginSpan::class.java).map { text.getSpanStart(it) }.sorted() })
    }

    @Test
    fun aLetterRightAfterUndoDoesNotCrash() = open("a") {
        field {
            keyboard().apply {
                setSelection(1, 1)
                commitText("bcd", 1)
            }
        }
        field {
            onTextContextMenuItem(android.R.id.undo)
            keyboard().commitText("x", 1)
        }
    }

    @Test
    fun aSpaceRightAfterPasteLandsAfterThePastedWords() = open("ab") {
        clip("12")
        field {
            keyboard().apply {
                setSelection(1, 1)
                performContextMenuAction(android.R.id.paste)
                commitText(" ", 1)
            }
        }

        assertEquals("a12 b", stored())
    }

    @Test
    fun pasteAsPlainTextKeepsEveryCharacter() = open("") {
        clip("*a* c:\\_x")
        field { onTextContextMenuItem(android.R.id.pasteAsPlainText) }

        assertEquals("*a* c:\\_x", field { text.toString().removeSuffix("\n") })
    }

    private fun on(act: NotesViewModel.() -> Unit) = scenario.onActivity { ViewModelProvider(it)[NotesViewModel::class.java].act() }

    @Test
    fun aKeyRightAfterAnyButtonLandsInTheNewText() = open("- a\n- b") {
        // As the format bar, Actions and Redo do it, with the key before the next frame.
        val edits = listOf<NotesViewModel.() -> Unit>(
            { change { it.toggledKind(LineKind.Bullet) } },
            { change { it.withLink("https://a.b") } },
            { change { it.moved(1, 0) } },
            { change { it.withImage("images/p.jpg") } },
            { undo() },
            { redo() },
            { undo() },
        )
        for (edit in edits) {
            scenario.onActivity {
                val viewModel = ViewModelProvider(it)[NotesViewModel::class.java]
                val field = it.window.decorView.noteField()!!
                viewModel.edit()
                field.keyboard().commitText("z", 1)
                assertEquals(viewModel.openNote!!.editor.doc.text + "\n", field.text.toString())
            }
            rule.waitForIdle()
        }
    }

    @Test
    fun aKeyRightAfterANewNoteGoesIntoThatNote() = open("Milk and eggs") {
        scenario.onActivity {
            ViewModelProvider(it)[NotesViewModel::class.java].startNote()
            it.window.decorView.noteField()!!.keyboard().commitText("z", 1)
        }
        rule.waitForIdle()

        assertEquals(setOf("Milk and eggs", "z"), store.onPad().map(Note::text).toSet())
    }

    @Test
    fun redoAfterAnUndonePasteBringsItBack() = open("ab") {
        clip("1\n- 2")
        field {
            setSelection(1)
            onTextContextMenuItem(android.R.id.paste)
        }
        val pasted = stored()
        on { undo() }
        assertEquals("ab", stored())
        on { redo() }
        assertEquals(pasted, stored())
        field { keyboard().commitText("!", 1) }
        assertEquals("a1\n- 2!b", stored())
    }

    @Test
    fun anAutocorrectThatComesAfterAListWasMadeKeepsTheNoteWhole() = open("") {
        field {
            keyboard().apply {
                commitText("-", 1)
                commitText(" ", 1)
                // It still speaks of the text from before the mark went.
                setComposingRegion(0, 2)
                commitText("— ", 1)
                commitCorrection(CorrectionInfo(0, "-", "—"))
                setComposingText("Milk", 1)
                finishComposingText()
            }
        }

        assertEquals("- — Milk", stored())
        assertEquals("— Milk", field { text.toString().removeSuffix("\n") })
    }

    @Test
    fun aClipWithNothingInItPastesNothing() = open("![](images/p.jpg)\nab") {
        field {
            setSelection(0, 1)
            onTextContextMenuItem(android.R.id.copy)
        }
        clip("")
        field {
            setSelection(3)
            onTextContextMenuItem(android.R.id.paste)
        }

        assertEquals("![](images/p.jpg)\nab", stored())
    }

    @Test
    fun aCopyTooLongForAndroidLeavesTheClipboardAndSaysSo() = open("ab") {
        clip("before")
        on { change { it.pasted(0, 0, "x".repeat(400_000)) } }
        field {
            selectAll()
            onTextContextMenuItem(android.R.id.cut)
        }

        val clipboard = context.getSystemService(ClipboardManager::class.java)
        assertEquals("before", clipboard.primaryClip!!.getItemAt(0).text.toString())
        assertEquals(400_002, stored().length)
        on { assertEquals(NotesNotice.TooLong, notice) }
        assertFalse(context.share(store.onPad()))
    }
}
