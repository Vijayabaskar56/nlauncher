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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.vijayabaskar.nlauncher.theme.V2Spacing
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

    private fun scrollTo(state: ScrollState, px: Int) {
        rule.runOnIdle { runBlocking { state.scrollTo(px) } }
        rule.waitForIdle()
    }

    /** The bounds of the bright ink drawn in a slice of the window, as left, top, right, bottom. */
    private fun inkBounds(top: Int, bottom: Int, left: Int = 0, right: Int = 412): IntArray? {
        val shot = windowShot()
        var minX = right
        var minY = bottom
        var maxX = left - 1
        var maxY = top - 1
        for (y in top.coerceAtLeast(0) until bottom.coerceAtMost(shot.height)) {
            for (x in left.coerceAtLeast(0) until right.coerceAtMost(shot.width)) {
                if (android.graphics.Color.red(shot.getPixel(x, y)) > 150) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        if (maxX < minX || maxY < minY) return null
        return intArrayOf(minX, minY, maxX, maxY)
    }

    private lateinit var scroll: V2PageScroll

    /** The page every settings page is: a pinned bar over a title and [bodyHeight] of content. */
    @Composable
    private fun BarPage(state: ScrollState, bodyHeight: Dp = 2000.dp, title: String = "Tags", firstRow: Boolean = false) {
        scroll = rememberV2PageScroll(state)
        Box(Modifier.fillMaxSize().nestedScroll(scroll.settle)) {
            Column(Modifier.fillMaxSize().testTag("page").verticalScroll(state).padding(horizontal = V2Spacing.pageMargin)) {
                V2PageBigTitle(title, scroll = scroll)
                if (firstRow) Box(Modifier.fillMaxWidth().height(60.dp).testTag("firstRow"))
                Spacer(Modifier.height(bodyHeight))
            }
            V2PageBar(
                title,
                onBack = {},
                scroll = scroll,
                modifier = Modifier.align(Alignment.TopStart).padding(top = V2Spacing.pageTopPadding).testTag("bar"),
            )
        }
    }

    /** The offset the header rests at once collapsed. */
    private fun collapsedAt() = scroll.headerCollapse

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
    fun theTitleIsOneElementThatMorphsIntoTheBarAndBack() {
        val state = ScrollState(0)
        setContent { BarPage(state) }
        rule.waitForIdle()
        assertEquals(0f, scroll.titleProgress, 0f)
        // The big title stays the page's one heading; the bar's copy is drawn only.
        rule.onNodeWithText("Tags").assert(isHeading())
        rule.onNodeWithContentDescription("Scroll to top").assertDoesNotExist()

        scrollTo(state, (scroll.titleTravel / 2f).toInt())
        assertEquals(0.5f, scroll.titleProgress, 0.02f)
        rule.onNodeWithContentDescription("Scroll to top").assertDoesNotExist()

        scrollTo(state, collapsedAt())
        assertEquals(1f, scroll.titleProgress, 0f)
        rule.onNodeWithContentDescription("Scroll to top").assertExists()

        scrollTo(state, 0)
        assertEquals(0f, scroll.titleProgress, 0f)
        rule.onNodeWithContentDescription("Scroll to top").assertDoesNotExist()
    }

    @Test
    fun theTitleFollowsTheScrollWithNoTimeOfItsOwn() {
        val state = ScrollState(0)
        setContent { BarPage(state) }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        rule.runOnUiThread { runBlocking { state.scrollTo((scroll.titleTravel / 2f).toInt()) } }
        assertEquals(0.5f, scroll.titleProgress, 0.02f)
    }

    @Test
    fun theDrawnTitleTracksTheScrollOneForOne() {
        val state = ScrollState(0)
        setContent { BarPage(state) }
        rule.waitForIdle()
        val placeholder = rule.onNodeWithText("Tags").fetchSemanticsNode().boundsInWindow
        val rest = inkBounds(56, 110)!!
        assertTrue("rest ink sits on the placeholder: ${rest.contentToString()} vs $placeholder", rest[0] >= placeholder.left.toInt() && rest[2] <= placeholder.right.toInt())
        assertTrue("rest ink sits on the placeholder: ${rest.contentToString()} vs $placeholder", rest[1] >= placeholder.top.toInt() && rest[3] <= placeholder.bottom.toInt())

        scrollTo(state, 10)
        val moved = inkBounds(46, 110)!!
        assertEquals("the title moves up with the scroll", 10.0, (rest[1] - moved[1]).toDouble(), 1.0)
    }

    @Test
    fun inRtlTheTitleSitsOnItsPlaceholderAndMovesTowardTheArrowAtTheEnd() {
        val state = ScrollState(0)
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { BarPage(state) }
        }
        rule.waitForIdle()
        // At rest the title sits on the big title's box, which is right-aligned in RTL.
        val rest = inkBounds(56, 110)
        assertTrue("rest ink exists", rest != null)
        assertTrue("rest ink is on the right: ${rest!!.contentToString()}", rest[2] in 370..400)
        assertTrue("rest ink starts in the right half: ${rest.contentToString()}", rest[0] in 280..360)

        scrollTo(state, collapsedAt())
        assertEquals(1f, scroll.titleProgress, 0f)
        // Beside the arrow at the right, leaving its touch target clear.
        val settled = inkBounds(10, 54, left = 0, right = 362)
        assertTrue("settled ink exists", settled != null)
        assertTrue("settled ink ends beside the arrow: ${settled!!.contentToString()}", settled[2] in 330..365)
        assertTrue("it mirrored toward the arrow: rest=${rest[2]} settled=${settled[2]}", rest[2] - settled[2] in 24..44)
    }

    @Test
    fun atFontScaleTwoALongTitleWrapsTheSameInTheBarAndStaysOnItsBox() {
        val state = ScrollState(0)
        val title = "Appearances and"
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) {
                NLauncherTheme(ThemeSpec(mode = ThemeMode.Dark), surface = V2Surface.Page) {
                    Box(Modifier.background(Color.Black)) { BarPage(state, title = title, firstRow = true) }
                }
            }
        }
        rule.waitForIdle()
        val placeholder = rule.onNodeWithText(title).fetchSemanticsNode().boundsInWindow
        val row = rule.onNodeWithTag("firstRow").fetchSemanticsNode().boundsInWindow
        assertEquals(placeholder.height, scroll.titleHeightPx.toFloat(), 0.5f)
        assertTrue("the reserved box is one line: ${placeholder.height}", placeholder.height < 70f)
        assertTrue("the first row starts below the title", placeholder.bottom <= row.top)

        // The title drawn by the bar stays inside the box it reserves, never over the first row.
        val rest = inkBounds(placeholder.top.toInt() - 2, placeholder.bottom.toInt() + 2)
        assertTrue("title ink exists", rest != null)
        assertTrue("no ink into the first row: $rest", inkBounds(placeholder.bottom.toInt() + 1, row.bottom.toInt()) == null)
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
