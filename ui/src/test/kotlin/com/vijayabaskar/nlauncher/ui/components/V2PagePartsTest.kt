package com.vijayabaskar.nlauncher.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import kotlinx.coroutines.runBlocking
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.ThemeSpec
import com.vijayabaskar.nlauncher.theme.V2Surface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Page and sheet titles and headers, fields and the empty message. 1 dp is 1 px here. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class V2PagePartsTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun setContent(content: @Composable () -> Unit) = rule.setContent {
        NLauncherTheme(ThemeSpec(mode = ThemeMode.Dark), surface = V2Surface.Page) {
            Box(Modifier.background(Color.Black)) { content() }
        }
    }

    private fun windowShot(): Bitmap = rule.runOnUiThread {
        val view = rule.activity.window.decorView
        Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
    }

    /** How far across the title its full ink reaches, 0f to 1f. Dots that are off are far dimmer. */
    private fun litShare(): Float {
        val area = rule.onNodeWithText("HHHHHHHH").fetchSemanticsNode().boundsInWindow
        val shot = windowShot()
        val lastLit = (area.left.toInt() until area.right.toInt()).lastOrNull { x ->
            (area.top.toInt() until area.bottom.toInt()).any { y -> android.graphics.Color.red(shot.getPixel(x, y)) > 150 }
        } ?: return 0f
        return (lastLit + 1 - area.left) / area.width
    }

    @Test
    fun aTitleIsWholeOnItsFirstFrame() {
        rule.mainClock.autoAdvance = false
        setContent { V2PageTitle("HHHHHHHH") }
        rule.mainClock.advanceTimeByFrame()
        assertTrue(litShare() > 0.95f)
        rule.onNodeWithText("HHHHHHHH").assert(isHeading())
    }

    @Test
    fun aPageHeaderLeavesTwentyFourUnderItsTitle() {
        var backs = 0
        setContent { V2PageHeader("Tags", onBack = { backs++ }, modifier = Modifier.testTag("header")) }
        val header = rule.onNodeWithTag("header").fetchSemanticsNode().boundsInWindow
        val title = rule.onNodeWithText("Tags").fetchSemanticsNode().boundsInWindow
        assertEquals(24f, header.bottom - title.bottom, 0.5f)
        rule.onNodeWithContentDescription("Back").performClick()
        assertEquals(1, backs)
    }

    /** Lit pixels in the page bar right of its arrow, where only the small title draws. */
    private fun barInk(): Int {
        val bar = rule.onNodeWithTag("bar").fetchSemanticsNode().boundsInWindow
        val shot = windowShot()
        return (bar.left.toInt() + 48 until bar.right.toInt()).sumOf { x ->
            (bar.top.toInt() until bar.bottom.toInt()).count { y -> android.graphics.Color.red(shot.getPixel(x, y)) > 150 }
        }
    }

    private fun scrollTo(state: ScrollState, px: Int) {
        rule.runOnIdle { runBlocking { state.scrollTo(px) } }
        rule.waitForIdle()
    }

    private lateinit var scroll: V2PageScroll

    /** The page every settings page is: a bar over a title and [bodyHeight] of content. */
    @Composable
    private fun BarPage(state: ScrollState, bodyHeight: Dp = 2000.dp) {
        scroll = rememberV2PageScroll(state)
        Column(Modifier.fillMaxSize().nestedScroll(scroll.settle)) {
            V2PageBar("Tags", onBack = {}, scroll = scroll, modifier = Modifier.testTag("bar"))
            Column(Modifier.weight(1f).testTag("page").verticalScroll(state)) {
                V2PageBigTitle("Tags", scroll = scroll)
                Spacer(Modifier.height(bodyHeight))
            }
        }
    }

    /** The offset the header rests at once collapsed. */
    private fun collapsedAt() = scroll.titleHeightPx + 12

    /** Drags the page up by [px] with no fling: the finger stops before it lifts. */
    private fun dragUp(px: Float) {
        rule.onNodeWithTag("page").performTouchInput {
            down(center)
            moveBy(Offset(0f, -viewConfiguration.touchSlop))
            moveBy(Offset(0f, -px))
            repeat(10) { moveBy(Offset.Zero, delayMillis = 20) }
            up()
        }
        rule.waitForIdle()
    }

    @Test
    fun theBarTitleShowsOnlyOnceTheBigTitleHasScrolledUnderIt() {
        val state = ScrollState(0)
        setContent { BarPage(state) }
        rule.waitForIdle()
        assertEquals(0, barInk())
        // The big title stays the page's one heading; the bar's copy is drawn only.
        rule.onNodeWithText("Tags").assert(isHeading())

        scrollTo(state, scroll.titleHeightPx)
        assertEquals("the small title waits until the big one is gone", 0, barInk())
        rule.onNodeWithContentDescription("Scroll to top").assertDoesNotExist()

        scrollTo(state, collapsedAt())
        assertEquals(1f, scroll.barTitle, 0f)
        assertTrue(barInk() > 0)

        scrollTo(state, 0)
        assertEquals(0, barInk())
        rule.onNodeWithContentDescription("Scroll to top").assertDoesNotExist()
    }

    @Test
    fun theBarTitleFollowsTheScrollWithNoTimeOfItsOwn() {
        val state = ScrollState(0)
        setContent { BarPage(state) }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        rule.runOnUiThread { runBlocking { state.scrollTo(scroll.titleHeightPx + 6) } }
        assertEquals(0.5f, scroll.barTitle, 0f)
    }

    @Test
    fun aPageLetGoPartWayThroughItsHeaderSettlesAtTheNearerEnd() {
        val state = ScrollState(0)
        setContent { BarPage(state) }
        rule.waitForIdle()
        dragUp(8f)
        assertEquals(0, state.value)
        dragUp(scroll.titleHeightPx.toFloat())
        assertEquals(collapsedAt(), state.value)
        dragUp(100f)
        assertEquals("past the header it stays where it was left", collapsedAt() + 100, state.value)
    }

    @Test
    fun aFlingNeverStopsPartWayThroughTheHeader() {
        val state = ScrollState(0)
        setContent { BarPage(state) }
        rule.waitForIdle()
        for (from in listOf(collapsedAt()) + (100..900 step 50)) {
            scrollTo(state, from)
            rule.onNodeWithTag("page").performTouchInput {
                swipe(start = center, end = center + Offset(0f, 90f), durationMillis = 90)
            }
            rule.waitForIdle()
            assertTrue("from $from it stopped at ${state.value}", state.value == 0 || state.value >= collapsedAt())
        }
    }

    @Test
    fun aPageTooShortToCollapseCanStillRestAtItsEnd() {
        val state = ScrollState(0)
        setContent { Box(Modifier.height(300.dp)) { BarPage(state, bodyHeight = 210.dp) } }
        rule.waitForIdle()
        assertTrue("it scrolls less than its header", state.maxValue in 1 until collapsedAt())
        dragUp(200f)
        assertEquals(state.maxValue, state.value)
    }

    @Test
    fun aTapOnTheBarTitleScrollsThePageBackToTheTop() {
        val scrollState = ScrollState(0)
        setContent { BarPage(scrollState) }
        scrollTo(scrollState, 600)
        rule.onNodeWithContentDescription("Scroll to top").performClick()
        rule.waitForIdle()
        assertEquals(0, scrollState.value)
    }

    @Test
    fun aSheetHeaderIsAHeadingThatItsActionNeverMoves() {
        val hasAction = mutableStateOf(false)
        setContent {
            V2SheetHeader(
                title = "Pick an app",
                action = { if (hasAction.value) V2ActionButton("Reset", onClick = {}, compact = true) },
            )
        }
        val title = rule.onNodeWithText("Pick an app")
        title.assert(isHeading())
        val alone = title.fetchSemanticsNode().boundsInWindow
        hasAction.value = true
        rule.onNodeWithText("Reset").assertExists()
        assertEquals(alone, title.fetchSemanticsNode().boundsInWindow)
    }

    @Test
    fun aMessageShowsItsButtonOnlyWithSomethingToDo() {
        var clears = 0
        setContent {
            Column {
                V2Message("Nothing hidden")
                V2Message("No match", actionLabel = "Clear", onAction = { clears++ })
                V2Message("No button", actionLabel = "Missing")
            }
        }
        rule.onNodeWithText("Clear").performClick()
        assertEquals(1, clears)
        rule.onNodeWithText("Missing").assertDoesNotExist()
    }

    @Test
    fun aFieldIsNamedByItsLabelOrElseItsPlaceholder() {
        setContent {
            Column {
                V2TextField("", {}, "Name", placeholder = "Work")
                V2TextField("", {}, placeholder = "Filter apps")
                V2TextField("", {}, placeholder = "example.com", spokenLabel = "Address", enabled = false)
            }
        }
        rule.onNodeWithContentDescription("Name").assertExists()
        rule.onNodeWithContentDescription("Filter apps").assertExists()
        rule.onNodeWithContentDescription("Address").assertIsNotEnabled()
    }

    @Test
    fun aFieldsErrorFadesOutBeforeItsSpaceCloses() {
        rule.mainClock.autoAdvance = false
        val error = mutableStateOf<String?>(null)
        setContent {
            V2TextField("Work", {}, "Name", Modifier.testTag("field"), supportingText = error.value, isError = error.value != null)
        }
        fun height() = rule.onNodeWithTag("field").fetchSemanticsNode().size.height
        fun show(message: String?) {
            error.value = message
            Snapshot.sendApplyNotifications()
            rule.mainClock.advanceTimeByFrame()
        }
        rule.mainClock.advanceTimeByFrame()
        val rest = height()
        show("Enter a name")
        rule.mainClock.advanceTimeBy(400)
        val open = height()
        // Text rounds its line height to a whole pixel, which is a whole dp here.
        assertEquals("a line and its gap", rest + 25f, open.toFloat(), 1f)
        rule.onNodeWithContentDescription("Name")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Error, "Enter a name"))

        show(null)
        rule.mainClock.advanceTimeBy(32)
        val leaving = height()
        assertTrue("part way closed, was $leaving", leaving in rest + 1 until open)
        rule.onNodeWithText("Enter a name").assertExists()
        rule.mainClock.advanceTimeBy(300)
        assertEquals(rest, height())
        rule.onNodeWithText("Enter a name").assertDoesNotExist()
    }
}
