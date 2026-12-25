package com.vijayabaskar.nlauncher.notes

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import java.io.File
import java.nio.file.Files
import java.time.Duration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowSystemClock

/** What happens when a finger or a button does not wait for the last move to end. Time goes on only by [pass]. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class PadGestureTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val scope = CoroutineScope(Dispatchers.IO + Job())
    private val folder = Files.createTempDirectory("notes-gestures").toFile()
    private lateinit var viewModel: NotesViewModel

    @After
    fun stop() = scope.cancel()

    /** The pad with these notes, the first one on top. */
    private fun open(vararg texts: String, test: () -> Unit) {
        start(*texts)
        rule.setContent { NLauncherTheme { NotesScreen(viewModel) } }
        rule.waitUntil(5_000) { rule.waitForIdle(); viewModel.openNote != null }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        test()
    }

    private fun start(vararg texts: String) {
        val store = NoteStore(scope, NoteImages(File(folder, "images"))) { File(folder, "notes.json") }
        store.saveAll(texts.mapIndexed { index, text -> Note("$index", text, 100L - index) })
        store.save(NotesSettings(hasTorn = true))
        viewModel = NotesViewModel(store)
        viewModel.openLast()
    }

    private fun five(test: () -> Unit) = open("Zero", "One", "Two", "Three", "Four", test = test)

    /** Frame by frame, with what the main thread has to do between them. */
    private fun pass(ms: Long) {
        rule.waitForIdle()
        val until = rule.mainClock.currentTime + ms
        while (rule.mainClock.currentTime < until) {
            rule.mainClock.advanceTimeByFrame()
            rule.waitForIdle()
        }
    }

    private fun shown(): String = viewModel.openNote!!.note.text

    private fun fieldOrNull(): NoteField? = rule.runOnUiThread { rule.activity.window.decorView.noteField() }

    private fun <T> field(use: NoteField.() -> T): T = rule.runOnUiThread { rule.activity.window.decorView.noteField()!!.use() }

    private fun back(times: Int = 1) = rule.runOnUiThread { repeat(times) { rule.activity.onBackPressedDispatcher.onBackPressed() } }

    private fun flick(x: Float) = rule.onRoot().performTouchInput {
        down(Offset(206f, 500f))
        repeat(5) { moveBy(Offset(x / 5, 0f), delayMillis = 10) }
        up()
    }

    private fun tap(name: String) = rule.onNodeWithContentDescription(name).performClick()

    private fun isTorn() = viewModel.torn.isNotEmpty()

    // 1

    @Test
    fun aDoubleBackDoesNotLeaveThePadOverAllNotes() = five {
        back(times = 2)
        pass(1_000)
        // Nothing asks to go back to All notes from All notes.
        rule.runOnUiThread { viewModel.showAll() }
        pass(100)

        assertEquals(NotesPage.All, viewModel.page)
        assertNull("the pad still stands over All notes", fieldOrNull())
    }

    @Test
    fun backWhileACardGrowsTurnsItRound() = five {
        back()
        pass(1_000)
        rule.onNode(hasContentDescription("Two, Opened", substring = true)).performTouchInput { click(Offset(100f, 20f)) }
        pass(100)
        back()
        pass(1_000)

        assertEquals(NotesPage.All, viewModel.page)
        assertNull("the pad still stands over All notes", fieldOrNull())
        // And the way back in still works.
        rule.onNode(hasContentDescription("Two, Current")).performTouchInput { click(Offset(100f, 20f)) }
        pass(1_000)
        assertEquals("Two", shown())
        assertNotNull(fieldOrNull())
    }

    @Test
    fun aNoteFromOutsideWhileThePadShrinksShowsThePad() = five {
        back()
        pass(100)
        rule.runOnUiThread { viewModel.open("3") }
        pass(1_000)

        assertEquals("Three", shown())
        assertEquals(NotesPage.Pad, viewModel.page)
        assertTrue(rule.onAllNodes(hasContentDescription("Two, Opened", substring = true)).fetchSemanticsNodes().isEmpty())
    }

    // 2

    @Test
    fun twoQuickFlicksGoTwoPagesOnAndBack() = five {
        flick(-150f)
        pass(80)
        flick(-150f)
        pass(1_000)
        assertEquals("Two", shown())

        flick(150f)
        pass(80)
        flick(150f)
        pass(1_000)
        assertEquals("Zero", shown())
    }

    @Test
    fun aSwipeBackOnTheFirstPageDoesNotStartWriting() = five {
        flick(150f)
        pass(1_000)
        assertEquals("Zero", shown())
        assertFalse(field { isFocused })
        flick(-150f)
        pass(1_000)
        assertEquals("One", shown())
    }

    @Test
    fun theFoldedCornerIsNotANamelessButton() = five {
        val nameless = rule.onAllNodes(hasClickAction()).fetchSemanticsNodes().filter { node ->
            node.config.getOrNull(SemanticsProperties.ContentDescription) == null && node.config.getOrNull(SemanticsProperties.Text) == null
        }
        assertEquals(emptyList<Any>(), nameless.map { node -> node.boundsInRoot })
    }

    @Test
    fun aFlickOnTheLastPageGoingOverStopsThere() = open("Zero", "One") {
        repeat(3) {
            flick(-150f)
            pass(80)
        }
        pass(1_000)
        assertEquals("One", shown())
    }

    @Test
    fun aPageGoingOverIsStillCaught() = five {
        flick(-150f)
        pass(60)
        rule.onRoot().performTouchInput {
            down(Offset(206f, 300f))
            repeat(20) { moveBy(Offset(0f, 25f)) }
            advanceEventTime(200)
            moveBy(Offset(0f, 0.1f))
            up()
        }
        pass(1_000)
        assertEquals("Zero", shown())

        // A tap that catches one lets it go on.
        flick(-150f)
        pass(60)
        rule.onRoot().performTouchInput { click(Offset(206f, 300f)) }
        pass(1_000)
        assertEquals("One", shown())
    }

    // 3

    @Test
    fun everyQuickTapOnTheArrowCountsAndTheEndsStopThem() = five {
        repeat(3) {
            tap("Next note")
            pass(50)
        }
        pass(1_000)
        assertEquals("Three", shown())

        repeat(4) {
            tap("Next note")
            pass(50)
        }
        pass(1_000)
        assertEquals("Four", shown())

        repeat(7) {
            tap("Previous note")
            pass(50)
        }
        pass(1_000)
        assertEquals("Zero", shown())
    }

    @Test
    fun tapsWithoutAFrameBetweenThemCount() = five {
        repeat(2) { tap("Next note") }
        pass(1_000)

        assertEquals("Two", shown())
    }

    @Test
    fun aSwipeRightAfterATapStartsItsOwnTurn() = five {
        tap("Next note")
        pass(50)
        // Turning is caught by a finger on the page, and a sideways one goes on to the next.
        flick(-150f)
        pass(1_000)

        assertEquals("Two", shown())
    }

    // 4

    @Test
    fun theNextNoteDoesNotGoOnScrolling() = open(List(200) { "Line $it" }.joinToString("\n"), List(200) { "Other $it" }.joinToString("\n")) {
        field { (parent as NoteScroller).fling(9_000) }
        rule.runOnUiThread { viewModel.turn(1) }
        repeat(5) {
            ShadowSystemClock.advanceBy(Duration.ofMillis(100))
            field { (parent as NoteScroller).computeScroll() }
        }

        assertEquals(0, field { (parent as NoteScroller).scrollY })
    }

    // 5

    @Test
    fun theHandleOfTheTopItemMovesItAndTearsNothing() = open("- one\n- two\n- three", "Next") {
        field {
            requestFocus()
            setSelection(1)
        }
        pass(500)
        rule.onNodeWithContentDescription("Move item").performTouchInput {
            // Its upper part, which is nearest to the strip.
            down(Offset(centerX, 3f))
            repeat(20) { moveBy(Offset(0f, 10f)) }
            up()
        }
        pass(1_000)

        assertFalse(isTorn())
        assertEquals("- two\n- three\n- one", shown())
    }

    @Test
    fun aHeldFingerUnderTheStripSelectsAndAQuickOnePulls() = open("Zero", "One") {
        val top = rule.runOnUiThread { padTop() }
        fun pull(from: Float, held: Long) {
            rule.onRoot().performTouchInput {
                down(Offset(206f, top + from))
                advanceEventTime(held)
                repeat(20) { moveBy(Offset(0f, 10f)) }
                up()
            }
            pass(1_000)
        }
        pull(from = 44f, held = 800)
        assertFalse(isTorn())
        pull(from = 44f, held = 0)
        assertTrue(isTorn())
        // The strip itself has nothing to select.
        rule.runOnUiThread { viewModel.undoTaking() }
        pass(500)
        assertFalse(isTorn())
        pull(from = 16f, held = 800)
        assertTrue(isTorn())
    }

    /** The scroller starts right under the strip, which is 31 high. */
    private fun padTop(): Float {
        val at = IntArray(2)
        (rule.activity.window.decorView.noteField()!!.parent as View).getLocationInWindow(at)
        return at[1] - 31f
    }

    // 6

    @Test
    fun actionsDuringATurnStayOpen() = five {
        tap("Next note")
        pass(60)
        tap("Actions")
        pass(1_000)

        assertEquals("One", shown())
        assertEquals(NotesSheet.Actions, viewModel.sheet)
    }

    @Test
    fun theFormatBarDuringATurnKeepsTheCaret() = five {
        tap("Next note")
        pass(60)
        tap("Format text")
        pass(1_000)

        assertEquals("One", shown())
        assertTrue(viewModel.isFormatting)
        assertTrue(field { hasFocus() })
    }

    // 7

    @Test
    @Config(qualifiers = "ar-ldrtl-w412dp-h915dp-mdpi")
    fun theFoldIsWhereTheCornerIsFromRightToLeft() = five {
        assertEquals(View.LAYOUT_DIRECTION_RTL, rule.activity.window.decorView.layoutDirection)
        val on = rule.onNodeWithContentDescription("Next note").fetchSemanticsNode().boundsInRoot
        val before = rule.onNodeWithContentDescription("Previous note").fetchSemanticsNode().boundsInRoot
        assertTrue("$before $on", before.right <= on.left)
        rule.onRoot().performTouchInput { click(Offset(385f, on.center.y)) }
        pass(1_000)
        assertEquals("One", shown())
        assertTrue(rule.onNodeWithContentDescription("Format text").fetchSemanticsNode().boundsInRoot.left < 100f)
    }

    // 8

    @Test
    fun onlyTheCornerIsKeptFromSystemBack() = five {
        pass(100)
        val kept = rule.runOnUiThread { exclusions(rule.activity.window.decorView) }

        assertEquals("$kept", 1, kept.size)
        assertTrue("$kept", kept.single().let { it.left > 300 && it.right <= 412 && it.width() == 60 && it.height() == 64 })
    }

    private fun exclusions(view: View): List<android.graphics.Rect> =
        view.systemGestureExclusionRects + if (view is ViewGroup) (0 until view.childCount).flatMap { exclusions(view.getChildAt(it)) } else emptyList()

    // 9

    @Test
    fun aSecondFingerZoomsAfterTheFirstHasScrolled() = open(List(200) { "Line $it" }.joinToString("\n"), "One") {
        rule.onRoot().performTouchInput {
            down(1, Offset(150f, 500f))
            repeat(10) {
                updatePointerBy(1, Offset(0f, -8f))
                move()
            }
            down(2, Offset(250f, 420f))
            repeat(10) {
                updatePointerBy(1, Offset(-1.5f, 0f))
                updatePointerBy(2, Offset(1.5f, 0f))
                move()
            }
            up(1)
            up(2)
        }
        pass(500)

        assertEquals(1.3f, viewModel.textScale, 0.05f)
    }

    // 10

    @Test
    fun aShorterNoteUnderAPinchIsDrawn() = open(List(200) { "Line $it" }.joinToString("\n"), "One") {
        field { (parent as NoteScroller).scrollTo(0, 3_000) }
        pass(100)
        rule.onRoot().performTouchInput {
            down(1, Offset(150f, 400f))
            down(2, Offset(250f, 400f))
            updatePointerBy(2, Offset(20f, 0f))
            move()
        }
        pass(100)
        draw()
        rule.runOnUiThread { viewModel.showPage("1") }
        pass(100)
        draw()

        assertEquals("One", shown())
    }

    private fun draw() = rule.runOnUiThread {
        rule.activity.window.decorView.let { view -> view.draw(Canvas(Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888))) }
    }

    // 11

    @Test
    fun thePadShrinksToTheSizeOfItsCard() {
        start(List(9) { "Words that go on for longer than one line of a card has room for, number $it" }.joinToString("\n"), "One")
        val grow = Grow(CoroutineScope(BroadcastFrameClock()), animates = { true })
        grow.pad = Rect(0f, 0f, 400f, 800f)
        rule.setContent { NLauncherTheme { if (viewModel.page == NotesPage.All) AllNotes(viewModel, grow, bottom = 0.dp, onShare = {}) } }
        rule.waitUntil(5_000) { rule.waitForIdle(); viewModel.openNote != null }
        rule.runOnUiThread {
            grow.leave()
            viewModel.showAll()
        }
        rule.waitForIdle()

        val card = rule.onNode(hasContentDescription(", Current", substring = true)).fetchSemanticsNode().boundsInRoot
        assertEquals(card.top, grow.card!!.top, 1f)
        assertEquals(card.height, grow.card!!.height, 1f)
    }

    // 22

    @Test
    fun selectingDoesNotOutliveANoteFromOutside() = five {
        rule.runOnUiThread {
            viewModel.showAll()
            viewModel.startPicking("1")
            viewModel.open("3")
        }
        pass(1_000)
        back()
        pass(1_000)

        assertNull(viewModel.picked)
        rule.onNodeWithText("Notes").assertExists()
    }
}
