package com.vijayabaskar.nlauncher.notes

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Point
import android.net.Uri
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.widget.Magnifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import com.vijayabaskar.nlauncher.sdk.Ecosystem
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements

/** The whole app: from what the launcher sends and what a keyboard does, to what is stored. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class NotesActivityTest {
    @get:Rule
    val rule = createEmptyComposeRule()

    private val context: Context = RuntimeEnvironment.getApplication()
    private val store = NoteStore.getInstance(context)
    private val entry = ComponentName(context, NotesActivity.ECOSYSTEM_ENTRY)
    private val launcherIcon = ComponentName(context, NotesActivity::class.java)
    private lateinit var scenario: ActivityScenario<NotesActivity>

    @Before
    fun emptyStore() = store.clear()

    private fun stored(): List<Note> = store.onPad()

    private fun deleted(): List<Note> = store.deleted()

    private fun on(act: NotesViewModel.() -> Unit) = scenario.onActivity { activity -> ViewModelProvider(activity)[NotesViewModel::class.java].act() }

    private fun text(): String = stored().single().text

    /** As the system does for the launcher's intent: with the component it resolved to. */
    private fun start(intent: Intent, component: ComponentName, test: () -> Unit) {
        ActivityScenario.launch<NotesActivity>(intent.setComponent(component)).use { started ->
            scenario = started
            rule.waitUntil { runCatching { field { true } }.getOrDefault(false) }
            test()
        }
    }

    private fun open(vararg notes: Note, test: () -> Unit) {
        store.saveAll(notes.toList())
        start(Intent(Intent.ACTION_MAIN), launcherIcon, test)
    }

    private fun <T> field(use: NoteField.() -> T): T {
        rule.waitForIdle()
        var result: Result<T>? = null
        scenario.onActivity { activity -> result = runCatching { activity.window.decorView.noteField()!!.use() } }
        rule.waitForIdle()
        return result!!.getOrThrow()
    }

    /** What the keyboard does, through the connection a real one uses. */
    private fun type(use: InputConnection.() -> Unit) = field { onCreateInputConnection(EditorInfo())!!.use() }

    /** Notes open on their own time. */
    private fun waitFor(text: String) = rule.waitUntil(5_000) {
        rule.mainClock.advanceTimeByFrame()
        runCatching(::shown).getOrNull() == text
    }

    private fun shown(): String = field { text.toString().removeSuffix("\n") }

    @Test
    fun newNoteHoldsTheTypedTextAndSavesWhatFollows() = start(Ecosystem.newNoteIntent(context.packageName, "Buy milk"), entry) {
        type { commitText(" and eggs", 1) }

        assertEquals("Buy milk and eggs", text())
    }

    @Test
    fun openingAnItemShowsThatNote() {
        store.saveAll(listOf(Note("1", "Milk\nTwo litres", 1), Note("2", "Eggs", 2)))

        start(Ecosystem.openItemIntent(context.packageName, "1"), entry) { assertEquals("Milk\nTwo litres", shown()) }
    }

    @Test
    fun openingADeletedItemSaysSoAndShowsTheLastNote() {
        store.saveAll(listOf(Note("1", "Milk", 1), Note("gone", "Eggs", 2, deletedAt = System.currentTimeMillis())))

        start(Ecosystem.openItemIntent(context.packageName, "gone"), entry) {
            rule.onNodeWithText("That note was deleted").assertExists()
            assertEquals("Milk", shown())
        }
    }

    @Test
    fun theUnguardedEntryIgnoresTheLaunchersActions() = start(Ecosystem.newNoteIntent(context.packageName, "Planted"), launcherIcon) {
        assertEquals("", shown())
        assertTrue(stored().isEmpty())
    }

    @Test
    fun theLastOpenedNoteShowsAtTheStart() = open(Note("1", "Older", 9, openedAt = 1), Note("2", "Newer", 1, openedAt = 2)) {
        assertEquals("Newer", shown())
    }

    @Test
    fun composingAWordKeepsTheKeyboardsHoldOnIt() = open(Note("1", "- [ ] a", 1)) {
        type {
            setSelection(1, 1)
            for (word in listOf(" h", " he", " hel")) setComposingText(word, 1)
        }
        assertEquals("a hel", shown())
        val composing = field { BaseInputConnection.getComposingSpanStart(text) to BaseInputConnection.getComposingSpanEnd(text) }
        assertEquals(1 to 5, composing)
        type { commitText(" help", 1) }

        assertEquals("- [ ] a help", text())
    }

    @Test
    fun enterAndBackspaceKeepAListGoing() = open(Note("1", "- [x] Milk", 1)) {
        type {
            setSelection(4, 4)
            commitText("\n", 1)
            commitText("Eggs", 1)
        }
        assertEquals("- [x] Milk\n- [ ] Eggs", text())

        type {
            setSelection(5, 5)
            deleteSurroundingText(1, 0)
        }
        assertEquals("- [x] Milk\nEggs", text())
        field { onKeyDown(KeyEvent.KEYCODE_DEL, KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL)) }
        assertEquals("- [x] MilkEggs", text())
    }

    @Test
    fun enterOnAnEmptyItemEndsTheList() = open(Note("1", "- Milk", 1)) {
        type {
            setSelection(4, 4)
            commitText("\n", 1)
            commitText("\n", 1)
            commitText("b", 1)
        }

        assertEquals("- Milk\nb", text())
        assertEquals("Milk\nb", shown())
    }

    @Test
    fun typedMarkdownIsShownWithoutItsSigns() = open(Note("1", "x", 1)) {
        type {
            setSelection(0, 1)
            for (letter in "## a **b**") commitText(letter.toString(), 1)
            commitText(" c", 1)
        }
        assertEquals("a b c", shown())
        assertEquals("## a **b** c", text())
        assertEquals(5, field { selectionStart })

        rule.onNodeWithContentDescription("Format text").performClick()
        rule.onNodeWithContentDescription("Undo").performClick()
        assertEquals("a b", shown())
        rule.onNodeWithContentDescription("Undo").performClick()
        assertEquals("a **b**", shown())
        rule.onNodeWithContentDescription("Redo").performClick()
        assertEquals("a b", shown())
    }

    @Test
    fun aStyleIsPutOnASelectionAcrossLines() = open(Note("1", "- one\n- two", 1)) {
        type { setSelection(0, 7) }
        rule.onNodeWithContentDescription("Format text").performClick()
        rule.onNodeWithContentDescription("Text style").performClick()
        rule.onNodeWithText("Bold").performClick()
        assertEquals("- **one**\n- **two**", text())

        rule.onNodeWithContentDescription("List").performClick()
        rule.onNodeWithText("Tasks").performClick()
        assertEquals("- [ ] **one**\n- [ ] **two**", text())
        assertEquals(0 to 7, field { selectionStart to selectionEnd })
    }

    @Test
    fun whatIsCopiedHereIsPastedWithItsLook() = open(Note("1", "- **one**\n- two\n", 1)) {
        type { setSelection(0, 7) }
        field { onTextContextMenuItem(android.R.id.copy) }
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        assertEquals("• one\n• two", clipboard.primaryClip!!.getItemAt(0).text.toString())

        type { setSelection(8, 8) }
        field { onTextContextMenuItem(android.R.id.paste) }
        assertEquals("- **one**\n- two\n- **one**\n- two", text())

        clipboard.setPrimaryClip(ClipData.newPlainText(null, " and\n# more"))
        field { onTextContextMenuItem(android.R.id.paste) }
        assertEquals("- **one**\n- two\n- **one**\n- two and\n# more", text())
    }

    @Test
    fun theCaretStaysInsideTheNote() = open(Note("1", "Milk", 1)) {
        field { selectAll() }

        assertEquals(0 to 4, field { selectionStart to selectionEnd })
        type { commitText("a", 1) }
        assertEquals("a", text())
    }

    @Test
    fun aTaskIsTickedForAFingerAndForTalkBack() = open(Note("1", "Shop\n- [ ] Milk", 1)) {
        rule.onNodeWithContentDescription("Milk").assertIsOff().performSemanticsAction(SemanticsActions.OnClick)
        rule.onNodeWithContentDescription("Milk").assertIsOn()
        assertEquals("Shop\n- [x] Milk", text())

        rule.onNodeWithContentDescription("Milk").performClick()
        assertEquals("Shop\n- [ ] Milk", text())
        assertFalse(field { hasFocus() })
    }

    @Test
    fun anItemIsDraggedByItsHandleWithWhatIsInIt() = open(Note("1", "- one\n- two\n    - nested\n- three", 1)) {
        field {
            requestFocus()
            setSelection(5)
        }
        val top = field { lineBox(0)!!.top }
        val from = field { lineBox(1)!!.top }
        rule.onNodeWithContentDescription("Move item").performTouchInput {
            down(center)
            repeat(10) { moveBy(Offset(0f, (top - from) / 5f)) }
            up()
        }

        assertEquals("- two\n    - nested\n- one\n- three", text())
        assertEquals(1, field { selectionStart })
    }

    @Test
    fun aPictureIsCopiedInAndOnlyAPicture() = open(Note("1", "Milk", 1)) {
        val before = store.images.paths().size
        val picture = File(context.cacheDir, "picked.png")
        picture.outputStream().use { Bitmap.createBitmap(30, 20, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it) }
        val words = File(context.cacheDir, "words.txt").apply { writeText("not a picture") }
        fun add(file: File) = scenario.onActivity { activity ->
            ViewModelProvider(activity)[NotesViewModel::class.java].addImage("1", context.contentResolver, Uri.fromFile(file))
        }

        add(picture)
        rule.waitUntil(5_000) {
            rule.waitForIdle()
            text() != "Milk"
        }
        assertTrue(text(), Regex("Milk\n!\\[]\\(images/[a-f0-9-]+-30x20\\)\n").matches(text()))
        add(words)
        rule.waitUntil(5_000) { rule.onAllNodesWithText("Couldn’t add that picture").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(before + 1, store.images.paths().size)
    }

    @Test
    fun findCountsAndWalksTheMatches() = open(Note("1", "tea and Tea and TEA", 1)) {
        rule.onNodeWithContentDescription("Actions").performClick()
        rule.onNodeWithText("Find").performClick()
        rule.onNode(hasSetTextAction()).performTextInput("tea")
        rule.onNodeWithText("1 of 3").assertExists()
        rule.onNodeWithContentDescription("Previous match").performClick()
        rule.onNodeWithText("3 of 3").assertExists()
        assertEquals(3, field { text.getSpans(0, text.length, MatchSpan::class.java).size })

        rule.onNodeWithContentDescription("Close find").performClick()
        assertEquals(19, field { selectionStart })
        assertEquals(0, field { text.getSpans(0, text.length, MatchSpan::class.java).size })
    }

    @Test
    fun hidingKeepsTheWindowOutOfScreenshots() = open(Note("1", "Milk", 1)) {
        fun isSecure(): Boolean {
            var secure = false
            scenario.onActivity { secure = it.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0 }
            return secure
        }
        rule.waitForIdle()
        assertFalse(isSecure())

        rule.onNodeWithContentDescription("Actions").performClick()
        rule.onNodeWithText("Hide in recents and screenshots").performScrollTo().performClick()
        assertTrue(isSecure())
    }

    @Test
    fun aNoteIsWrittenToTheChosenFile() = open(Note("1", "- [x] Milk", 1)) {
        val file = File(context.cacheDir, "export.md")
        scenario.onActivity { activity ->
            ViewModelProvider(activity)[NotesViewModel::class.java]
                .export("1", context.contentResolver, Uri.fromFile(file)) { note -> note.text }
        }

        rule.waitUntil(5_000) { rule.onAllNodesWithText("Exported").fetchSemanticsNodes().isNotEmpty() }
        assertEquals("- [x] Milk", file.readText())
    }

    @Test
    fun aVeryLongNoteTakesTypingInItsMiddle() {
        val long = List(300) { line -> "- [ ] Line $line of a long note" }.joinToString("\n")
        open(Note("1", long, 1)) {
            val middle = shown().length / 2
            val started = System.nanoTime()
            type {
                setSelection(middle, middle)
                repeat(50) { commitText("x", 1) }
            }
            // A generous limit: it only catches work that grows with every letter. GitHub's runner needs over 5 seconds.
            assertTrue(System.nanoTime() - started < 20_000_000_000)
            assertEquals(long.length + 50, text().length)
            assertEquals(readBack(), shown())
        }
    }

    private fun readBack() = stored().single().doc.text

    /** Without the time running on by itself, since the pill with Undo leaves after a while. */
    private fun byHand(test: (settle: () -> Unit) -> Unit) {
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        test { rule.mainClock.advanceTimeBy(800) }
        rule.mainClock.autoAdvance = true
    }

    @Test
    fun aDeletedNoteGoesToRecentlyDeletedAndComesBack() = open(Note("1", "Milk", 1), Note("2", "Eggs", 2)) {
        rule.onNodeWithContentDescription("Actions").performClick()
        byHand { settle ->
            rule.onNodeWithText("Delete").performScrollTo().performClick()
            settle()
            waitFor("Milk")
            assertEquals(listOf("Eggs"), deleted().map(Note::text))

            rule.onNodeWithText("Undo").performClick()
            settle()
            waitFor("Eggs")
        }
        assertEquals(2, stored().size)
        assertTrue(deleted().isEmpty())
    }

    @Test
    fun aPagePulledDownFarEnoughIsTornOffAndKept() = open(Note("1", "Milk", 1), Note("2", "Eggs", 2)) {
        rule.onNodeWithText("Pull down to tear off").assertExists()
        fun pull(by: Float) = rule.onRoot().performTouchInput {
            down(Offset(200f, 70f))
            repeat(10) { moveBy(Offset(0f, by / 10)) }
            up()
        }
        pull(140f)
        rule.waitForIdle()
        assertEquals(2, stored().size)

        byHand { settle ->
            pull(170f)
            settle()
            waitFor("Milk")
            assertEquals(listOf("Eggs"), store.every().filter { it.tornAt != null }.map(Note::text))
            rule.onNodeWithText("Torn off").assertExists()
            rule.onNodeWithText("Undo").performClick()
            settle()
            waitFor("Eggs")
        }
        assertEquals(2, stored().size)
        // Whoever has torn one off knows how.
        rule.onAllNodesWithText("Pull down to tear off").fetchSemanticsNodes().let { nodes -> assertTrue(nodes.isEmpty()) }
    }

    @Test
    fun pagesTurnByArrowByCornerAndByFinger() = open(Note("1", "Milk", 1), Note("2", "Eggs", 2), Note("3", "Tea", 3)) {
        val order = stored().sortedByDescending(Note::openedAt).map(Note::text)
        assertEquals(order[0], shown())
        rule.onNodeWithContentDescription("Next note").performClick()
        waitFor(order[1])
        rule.onNodeWithContentDescription("Note 2 of 3").assertExists()
        rule.onNodeWithContentDescription("Previous note").performClick()
        waitFor(order[0])

        fun swipe(from: Offset, by: Float) = rule.onRoot().performTouchInput {
            down(from)
            repeat(12) { moveBy(Offset(by / 12, -2f)) }
            up()
        }
        swipe(Offset(300f, 500f), -160f)
        waitFor(order[1])
        swipe(Offset(100f, 500f), 160f)
        waitFor(order[0])
        // A short drag falls back.
        swipe(Offset(300f, 500f), -60f)
        rule.waitForIdle()
        assertEquals(order[0], shown())
        // The tap in the corner itself.
        val foot = rule.onNodeWithContentDescription("Next note").fetchSemanticsNode().boundsInRoot
        rule.onRoot().performTouchInput { click(Offset(385f, foot.center.y)) }
        waitFor(order[1])
    }

    /** Robolectric has no surface for the one that comes up while the caret is dragged, and fails when it is asked for. */
    @Implements(Magnifier::class)
    class NoMagnifier {
        @Implementation
        fun show(x: Float, y: Float, atX: Float, atY: Float) = Unit

        @Implementation
        fun getPosition(): Point? = null
    }

    @Test
    @Config(shadows = [NoMagnifier::class])
    fun aFingerThatSelectsOrScrollsNeverTurnsAPage() = open(Note("1", "Milk", 1), Note("2", List(80) { "Line $it" }.joinToString("\n"), 2)) {
        val top = shown()
        rule.onRoot().performTouchInput {
            down(Offset(200f, 600f))
            repeat(10) { moveBy(Offset(-3f, -30f)) }
            up()
        }
        rule.waitForIdle()
        assertEquals(top, shown())
        assertTrue(field { (parent as View).scrollY > 100 })
        // While the caret is in the note, a sideways drag belongs to the words.
        field { requestFocus() }
        rule.onRoot().performTouchInput {
            down(Offset(300f, 500f))
            repeat(10) { moveBy(Offset(-20f, 0f)) }
            up()
        }
        rule.waitForIdle()
        assertEquals(top, shown())
    }

    @Test
    fun twoFingersChangeTheTextSizeAndNothingElse() = open(Note("1", "Milk", 1), Note("2", "Eggs", 2)) {
        rule.onRoot().performTouchInput {
            down(1, Offset(150f, 400f))
            down(2, Offset(250f, 400f))
            repeat(10) {
                updatePointerBy(1, Offset(-1.5f, 0f))
                updatePointerBy(2, Offset(1.5f, 0f))
                move()
            }
            up(1)
            up(2)
        }
        rule.waitForIdle()

        on { assertEquals(1.3f, textScale, 0.03f) }
        assertEquals("Eggs", shown())
        assertEquals(1.3f, runBlocking { store.settings.first() }.textScale, 0.03f)
    }

    @Test
    fun actionsOnlyMoveAnItemTheCaretWasPutIn() = open(Note("1", "- Milk\n- Eggs", 1)) {
        rule.onNodeWithContentDescription("Actions").performClick()
        rule.onAllNodesWithText("Move item down").fetchSemanticsNodes().let { nodes -> assertTrue(nodes.isEmpty()) }
        rule.onNodeWithText("Duplicate").performClick()
        assertEquals(2, stored().size)

        field {
            requestFocus()
            setSelection(1)
        }
        rule.onNodeWithContentDescription("Actions").performClick()
        rule.onNodeWithText("Move item down").performScrollTo().performClick()
        assertEquals(setOf("- Milk\n- Eggs", "- Eggs\n- Milk"), stored().map(Note::text).toSet())
    }

    @Test
    fun allNotesOpensACardAndComesBackToIt() = open(Note("1", "Milk\nblue bottle", 1), Note("2", "Eggs", 2)) {
        rule.onNodeWithContentDescription("All notes").performClick()
        rule.onNodeWithContentDescription("Eggs, Current").assertExists()
        rule.onNode(hasContentDescription("Milk, Opened", substring = true)).performClick()
        waitFor("Milk\nblue bottle")

        scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        rule.onNodeWithContentDescription("Milk, Current").assertExists()
    }

    @Test
    fun searchingAllNotesFindsOrStartsOne() = open(*Array(9) { Note("$it", "Note $it\nword$it", it + 1L) }) {
        rule.onNodeWithContentDescription("All notes").performClick()
        rule.onNode(hasSetTextAction()).performTextInput("word3")
        rule.onNode(hasContentDescription("Note 3", substring = true)).assertExists()
        rule.onAllNodes(hasContentDescription("Note 4", substring = true)).fetchSemanticsNodes().let { nodes -> assertTrue(nodes.isEmpty()) }
        rule.onNode(hasSetTextAction()).performTextReplacement("passport")
        rule.onNodeWithText("No note says “passport”").assertExists()
        rule.onNodeWithText("Start one").performClick()
        waitFor("passport")
        assertEquals(10, stored().size)
    }

    @Test
    fun severalNotesArePickedPinnedAndDeletedAndAllOfThemAskFirst() = open(Note("1", "Milk", 1), Note("2", "Eggs", 2), Note("3", "Tea", 3)) {
        rule.onNodeWithContentDescription("All notes").performClick()
        rule.onNode(hasContentDescription("Milk", substring = true)).performTouchInput { longClick() }
        rule.onNodeWithText("1 selected").assertExists()
        rule.onNode(hasContentDescription("Eggs", substring = true)).performSemanticsAction(SemanticsActions.OnClick)
        rule.onNodeWithText("2 selected").assertExists()
        rule.onNodeWithContentDescription("Pin").performClick()
        assertEquals(setOf("Milk", "Eggs"), stored().filter(Note::pinned).map(Note::text).toSet())

        rule.onNodeWithContentDescription("Select").performClick()
        rule.onNodeWithText("Select notes").assertExists()
        rule.onNodeWithContentDescription("Delete").assertIsNotEnabled()
        rule.onNodeWithContentDescription("All").performClick()
        rule.onNodeWithContentDescription("Delete").performClick()
        assertEquals(3, stored().size)
        rule.onNodeWithText("Delete all 3 notes?").assertExists()
        byHand { settle ->
            rule.onNodeWithText("Delete all").performClick()
            settle()
            assertEquals(3, deleted().size)
            rule.onNodeWithText("Undo").performClick()
            settle()
        }
        assertEquals(3, stored().size)
        assertEquals(2, stored().count(Note::pinned))
    }

    @Test
    fun aTornOffNoteIsPutBackFromItsSheet() = open(Note("1", "Milk", 1), Note("2", "Eggs", 2, tornAt = 2)) {
        rule.onNodeWithContentDescription("All notes").performClick()
        rule.onNodeWithText("Torn off").performClick()
        rule.onNodeWithContentDescription("Delete Eggs").assertExists()
        rule.onNodeWithContentDescription("Put back Eggs").performClick()
        rule.onNodeWithText("Nothing here. Sheets you tear off are kept here.").assertExists()
        assertEquals(2, stored().size)
    }

    @Test
    fun aLinkInANoteThatIsReadShowsWhereItLeads() = open(Note("1", "See [the list](https://example.org/moving)", 1)) {
        val place = field { layout.getPrimaryHorizontal(8) + totalPaddingLeft to layout.getLineBaseline(0) + totalPaddingTop - 4f }
        val corner = field { IntArray(2).also(::getLocationInWindow) }
        rule.onRoot().performTouchInput { click(Offset(corner[0] + place.first, corner[1] + place.second)) }

        rule.onNodeWithText("the list").assertExists()
        rule.onNodeWithText("example.org/moving").assertExists()
        rule.onNodeWithText("Edit").performClick()
        rule.onNode(hasSetTextAction()).performTextReplacement("example.org/new")
        rule.onNodeWithText("Save").performClick()
        assertEquals("See [the list](https://example.org/new)", text())
    }

    @Test
    fun anIntentClosesWhatIsOpenOverTheNote() = open(Note("1", "Milk", 1), Note("2", "Eggs", 2)) {
        on {
            sheet = NotesSheet.Actions
            dialog = NotesDialog.EditLink
        }
        on { open("1") }
        waitFor("Milk")

        on {
            assertEquals(null, sheet)
            assertEquals(null, dialog)
        }
    }

    @Test
    fun aPreviewStandsWhereTheFieldDoes() {
        val text = "# Heading one\n## Two\n### Three\nWords that go on for so long that they need a second line of the page, **bold**\n\n" +
            "- [x] Task\n    - Bullet that is long enough to go on to the next line of the page as well\n        1. Deep\n> Quote\n```\ncode\n\ncode\n```\n![](images/none.jpg)\nEnd"
        open(Note("1", text, 1)) {
            for (scale in listOf(0.9f, 1f, 1.45f)) {
                on { changeTextScale(scale) }
                field {
                    val pictures = NotePictures(store.images)
                    val preview = NotePreview(Note("1", text, 1).doc, look!!, pictures, 10_000).layout
                    assertEquals(layout.lineCount, preview.lineCount)
                    assertEquals((0 until layout.lineCount).map(layout::getLineTop), (0 until preview.lineCount).map(preview::getLineTop))
                    assertEquals((0 until layout.lineCount).map(layout::getLineStart), (0 until preview.lineCount).map(preview::getLineStart))
                }
            }
        }
    }
}
