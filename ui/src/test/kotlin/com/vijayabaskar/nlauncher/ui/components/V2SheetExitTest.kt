package com.vijayabaskar.nlauncher.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.LocalV2Backdrop
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.ThemeSpec
import com.vijayabaskar.nlauncher.theme.V2BackdropState
import com.vijayabaskar.nlauncher.theme.V2Surface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** How sheets, dialogs and the overflow menu leave. 1 dp is 1 px here. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class V2SheetExitTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val shown = mutableStateOf(true)
    private val events = mutableListOf<String>()
    private val sheet = V2SheetState()
    private val dialog = V2DialogState()

    @Before
    fun stepTheClockByHand() {
        rule.mainClock.autoAdvance = false
    }

    private fun setThemed(mode: ThemeMode = ThemeMode.Dark, surface: V2Surface = V2Surface.Page, content: @Composable () -> Unit) {
        rule.setContent { NLauncherTheme(ThemeSpec(mode = mode), surface = surface) { content() } }
        rule.mainClock.advanceTimeByFrame()
    }

    private fun showSheet() {
        setThemed {
            BackHandler { events += "page back" }
            if (shown.value) {
                V2BottomSheet(onDismiss = ::dismiss, state = sheet) {
                    Box(Modifier.fillMaxWidth().height(400.dp).testTag("content"))
                }
            }
        }
        rule.mainClock.advanceTimeBy(1000)
    }

    private fun showDialog() {
        setThemed {
            BackHandler { events += "page back" }
            if (shown.value) V2Dialog(onDismiss = ::dismiss, state = dialog) { Box(Modifier.size(120.dp)) }
        }
        rule.mainClock.advanceTimeBy(1000)
    }

    private fun dismiss() {
        events += "dismissed"
        shown.value = false
    }

    private fun setShown(value: Boolean) {
        rule.runOnUiThread { shown.value = value }
        Snapshot.sendApplyNotifications()
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
    }

    private fun onUi(block: () -> Unit) {
        rule.runOnUiThread(block)
        // With the clock stepped by hand, nothing else tells the composition that a state changed.
        Snapshot.sendApplyNotifications()
    }

    private fun withAnimationsDisabled(block: () -> Unit) {
        val resolver = RuntimeEnvironment.getApplication().contentResolver
        val before = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        try {
            block()
        } finally {
            Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, before)
        }
    }

    @Test
    fun aPickDismissesTheSheetAndActsInTheSameCall() {
        showSheet()
        onUi {
            sheet.closeThen { events += "picked" }
            assertEquals(listOf("dismissed", "picked"), events)
        }
        rule.mainClock.advanceTimeBy(600)
        assertEquals("and nothing more once the sheet is gone", listOf("dismissed", "picked"), events)
    }

    @Test
    fun onlyTheFirstOfThreeQuickPicksActs() {
        showSheet()
        onUi {
            sheet.closeThen { events += "first" }
            sheet.closeThen { events += "second" }
        }
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
        // The owner has hidden the sheet by now, and a tap already on its way still finds the row's handler.
        onUi { sheet.closeThen { events += "third" } }
        rule.mainClock.advanceTimeBy(600)
        assertEquals(listOf("dismissed", "first"), events)
    }

    @Test
    fun aPickWhileTheSheetIsBeingDismissedDoesNothing() {
        showSheet()
        onUi { sheet.requestClose() }
        rule.mainClock.advanceTimeBy(48)
        assertTrue("part way out, was ${sheet.visibleFraction}", sheet.visibleFraction in 0.01f..0.99f)
        onUi { sheet.closeThen { events += "picked" } }
        rule.mainClock.advanceTimeBy(600)
        assertEquals(listOf("dismissed"), events)
    }

    @Test
    fun aSheetShownAgainAfterAPickRisesFromTheBottom() {
        showSheet()
        onUi { sheet.closeThen { events += "picked" } }
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
        assertEquals("gone, not left standing open", 0f, sheet.visibleFraction, 0f)
        setShown(true)
        assertTrue("on its way up, was ${sheet.visibleFraction}", sheet.visibleFraction < 0.5f)
        rule.mainClock.advanceTimeBy(1000)
        assertEquals(1f, sheet.visibleFraction, 0.001f)
    }

    @Test
    fun aSheetThatIsNotShowingActsAtOnce() {
        sheet.closeThen { events += "picked" }
        assertEquals(listOf("picked"), events)
    }

    @Test
    fun aStateShownAgainOpensAndClosesAgain() {
        showSheet()
        onUi { sheet.requestClose() }
        rule.mainClock.advanceTimeBy(600)
        setShown(true)
        rule.mainClock.advanceTimeBy(1000)
        assertEquals("opens again", 1f, sheet.visibleFraction, 0.001f)

        onUi { sheet.closeThen { events += "picked" } }
        rule.mainClock.advanceTimeBy(600)
        assertEquals(listOf("dismissed", "dismissed", "picked"), events)
    }

    @Test
    fun aConfirmDismissesTheDialogAndActsInTheSameCall() {
        showDialog()
        onUi {
            dialog.closeThen { events += "confirmed" }
            assertEquals(listOf("dismissed", "confirmed"), events)
        }
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
        assertEquals("gone, not left standing open", 0f, dialog.progressFraction, 0f)
        onUi { dialog.closeThen { events += "again" } }
        rule.mainClock.advanceTimeBy(400)
        assertEquals(listOf("dismissed", "confirmed"), events)
    }

    private fun pressBack() {
        onUi { rule.activity.onBackPressedDispatcher.onBackPressed() }
        Snapshot.sendApplyNotifications()
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
    }

    @Test
    fun backClosesASheetAndASecondBackDuringItsExitReachesThePage() {
        showSheet()
        pressBack()
        assertEquals("the first only closes the sheet", emptyList<String>(), events)
        assertTrue(sheet.exit.closing)
        pressBack()
        assertEquals(listOf("page back"), events)
    }

    @Test
    fun backDuringADialogsExitReachesThePage() {
        showDialog()
        onUi { dialog.requestClose() }
        Snapshot.sendApplyNotifications()
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
        pressBack()
        assertEquals(listOf("page back"), events)
        rule.mainClock.advanceTimeBy(400)
        assertEquals(listOf("page back", "dismissed"), events)
    }

    @Test
    fun aConfirmWhileTheDialogIsBeingDismissedDoesNothing() {
        showDialog()
        onUi { dialog.requestClose() }
        rule.mainClock.advanceTimeBy(48)
        onUi { dialog.closeThen { events += "confirmed" } }
        rule.mainClock.advanceTimeBy(400)
        assertEquals(listOf("dismissed"), events)
    }

    @Test
    fun withAnimationsDisabledTheActionRunsWithoutAWait() = withAnimationsDisabled {
        showSheet()
        onUi { sheet.closeThen { events += "picked" } }
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
        assertEquals(0f, sheet.visibleFraction, 0f)
        assertEquals(listOf("dismissed", "picked"), events)
    }

    // What is leaving takes no touch: it goes to the page behind.

    /** A page that is one big button under a red sheet or dialog that is another. */
    private fun setOverAPage(overlay: @Composable (content: @Composable () -> Unit) -> Unit) {
        setThemed {
            Box(Modifier.fillMaxSize().clickable { events += "page" })
            if (shown.value) {
                overlay { Box(Modifier.fillMaxWidth().height(400.dp).background(Color.Red).clickable { events += "panel" }) }
            }
        }
        rule.mainClock.advanceTimeBy(1000)
    }

    private fun tapAt(y: Float) = rule.onRoot().performTouchInput { click(Offset(206f, y)) }

    @Test
    fun aLeavingSheetLetsTouchesThroughItsScrimAndPanel_whichStaysInView() {
        setOverAPage { content -> V2BottomSheet(onDismiss = ::dismiss, state = sheet) { content() } }
        tapAt(y = 880f)
        assertEquals("open, the panel takes the tap", listOf("panel"), events)
        // The press fades from the button before its colour is read.
        rule.mainClock.advanceTimeBy(500)

        onUi { sheet.requestClose() }
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
        assertTrue("part way out, was ${sheet.visibleFraction}", sheet.visibleFraction in 0.3f..0.99f)
        assertEquals("still drawn where it was", Color.Red.toArgb(), pixel(y = 880))
        tapAt(y = 880f)
        tapAt(y = 100f)
        assertEquals(listOf("panel", "page", "page"), events)
    }

    @Test
    fun aLeavingDialogLetsTouchesThroughItsScrimAndPanel() {
        setOverAPage { content -> V2Dialog(onDismiss = ::dismiss, state = dialog) { content() } }
        tapAt(y = 457f)
        assertEquals("open, the panel takes the tap", listOf("panel"), events)

        onUi { dialog.requestClose() }
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
        assertTrue("part way out, was ${dialog.progressFraction}", dialog.progressFraction in 0.01f..0.99f)
        tapAt(y = 457f)
        tapAt(y = 100f)
        assertEquals(listOf("panel", "page", "page"), events)
    }

    /** How far the sheet has left [ms] after a close that starts with the finger at [velocityPx]. */
    private fun leftAfter(ms: Long, velocityPx: Float): Float {
        onUi {
            sheet.pull.releaseVelocityPx = velocityPx
            sheet.requestClose()
        }
        rule.mainClock.advanceTimeBy(ms)
        val left = 1f - sheet.visibleFraction
        rule.mainClock.advanceTimeBy(600)
        setShown(true)
        rule.mainClock.advanceTimeBy(1000)
        return left
    }

    @Test
    fun theExitCarriesTheFingersSpeed() {
        showSheet()
        val fromRest = leftAfter(48, velocityPx = 0f)
        val flung = leftAfter(48, velocityPx = 4000f)
        assertTrue("a flung sheet leaves sooner (rest $fromRest, flung $flung)", flung > fromRest + 0.05f)
        assertEquals("a finger on its way up does not hold it back", fromRest, leftAfter(48, velocityPx = -4000f), 0.001f)
    }

    @Test
    fun aCloseMidOpenTurnsTheSheetAroundInsteadOfStoppingItDead() {
        setThemed {
            V2BottomSheet(onDismiss = ::dismiss, state = sheet) { Box(Modifier.fillMaxWidth().height(400.dp)) }
        }
        rule.mainClock.advanceTimeBy(32)
        val caught = sheet.visibleFraction
        assertTrue("mid-open, was $caught", caught in 0.1f..0.6f)
        onUi { sheet.requestClose() }
        rule.mainClock.advanceTimeByFrame()
        assertTrue("still rising as it slows, was ${sheet.visibleFraction} from $caught", sheet.visibleFraction > caught)
        rule.mainClock.advanceTimeBy(600)
        assertEquals(listOf("dismissed"), events)
    }

    @Test
    fun aFlingLeavesTheSheetAtTheEdgeNotPastIt() {
        showSheet()
        onUi {
            sheet.pull.releaseVelocityPx = 20_000f
            sheet.requestClose()
        }
        repeat(20) {
            rule.mainClock.advanceTimeByFrame()
            assertTrue("never past the edge, was ${sheet.visibleFraction}", sheet.visibleFraction >= 0f)
        }
        rule.mainClock.advanceTimeBy(200)
        assertEquals(listOf("dismissed"), events)
    }

    @Test
    fun aReleasedPullHandsItsSpeedToTheClose() {
        val pull = V2PullDismissState()
        var speed = 0f
        setThemed {
            Box(
                Modifier.fillMaxSize().testTag("surface").v2PullToDismiss(pull, onDismiss = { speed = pull.releaseVelocityPx }),
            )
        }
        pull.extentPx = 800f
        rule.onNodeWithTag("surface").performTouchInput {
            down(topCenter)
            repeat(8) { moveBy(Offset(0f, 40f), delayMillis = 16) }
            up()
        }
        rule.mainClock.advanceTimeBy(64)
        assertTrue("about 2500 px a second, was $speed", speed in 1500f..3500f)
    }

    private fun setPullable(): V2PullDismissState {
        val pull = V2PullDismissState()
        setThemed { Box(Modifier.fillMaxSize().testTag("surface").v2PullToDismiss(pull, onDismiss = { events += "dismissed" })) }
        pull.extentPx = 800f
        return pull
    }

    /**
     * The offset on each frame after a pull is let go about 100 px down, a spot it always reaches,
     * with the finger moving [lastMovePx] every 16 ms.
     */
    private fun offsetsAfterLettingGo(pull: V2PullDismissState, lastMovePx: Float): List<Float> {
        rule.onNodeWithTag("surface").performTouchInput {
            down(topCenter)
            moveBy(Offset(0f, 60f), delayMillis = 16)
            moveBy(Offset(0f, 60f - lastMovePx * 3), delayMillis = 200)
            repeat(3) { moveBy(Offset(0f, lastMovePx), delayMillis = 16) }
            up()
        }
        val offsets = List(30) {
            rule.mainClock.advanceTimeByFrame()
            pull.offsetPx
        }
        assertEquals("a pull too short to close", emptyList<String>(), events)
        return offsets
    }

    @Test
    fun aCancelledPullReturnsFromTheFingersSpeed() {
        val pull = setPullable()
        val held = offsetsAfterLettingGo(pull, lastMovePx = 0f)
        val movingDown = offsetsAfterLettingGo(pull, lastMovePx = 8f)
        assertEquals("let go at the same spot", held.first(), movingDown.first(), 0.5f)
        // Too slow to close is also too slow to be seen going further down: it only comes back later.
        assertTrue("held $held, moving down $movingDown", movingDown[1] > held[1] + 2f)
        assertEquals(0f, movingDown.last(), 0f)
    }

    @Test
    fun aPullFlickedBackUpStopsAtRestAndNeverAboveIt() {
        val offsets = offsetsAfterLettingGo(setPullable(), lastMovePx = -20f)
        assertTrue("never above rest, was $offsets", offsets.all { offset -> offset >= 0f })
        assertEquals(0f, offsets.last(), 0f)
    }

    @Test
    fun aPullPastTheDismissDistanceIsFeltOncePerCrossing() {
        val felt = mutableListOf<HapticFeedbackType>()
        val haptics = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                felt += hapticFeedbackType
            }
        }
        setThemed {
            CompositionLocalProvider(LocalHapticFeedback provides haptics) {
                V2BottomSheet(onDismiss = ::dismiss, state = sheet) {
                    Box(Modifier.fillMaxWidth().height(400.dp).testTag("content"))
                }
            }
        }
        rule.mainClock.advanceTimeBy(1000)
        fun move(dy: Float) {
            rule.onNodeWithTag("content").performTouchInput { moveBy(Offset(0f, dy), delayMillis = 100) }
            rule.mainClock.advanceTimeByFrame()
        }
        rule.onNodeWithTag("content").performTouchInput { down(topCenter) }
        move(40f)
        assertEquals("a short pull is silent", 0, felt.size)
        move(160f)
        assertEquals(listOf(HapticFeedbackType.GestureThresholdActivate), felt)
        move(40f)
        assertEquals("still past it", 1, felt.size)
        move(-220f)
        assertEquals("coming back is silent", 1, felt.size)
        move(200f)
        assertEquals("past it again", 2, felt.size)
        rule.onNodeWithTag("content").performTouchInput { up() }
        rule.mainClock.advanceTimeBy(600)
        assertEquals("the exit itself is silent", 2, felt.size)
        assertEquals(listOf("dismissed"), events)
    }

    @Test
    fun theThreeDotMenuBlursThePageBehindItAndBringsItsOwnDim() {
        val backdrop = V2BackdropState()
        val isOpen = mutableStateOf(true)
        setThemed(surface = V2Surface.Launcher) {
            CompositionLocalProvider(LocalV2Backdrop provides backdrop) {
                V2OverflowMenuOverlay(
                    open = isOpen.value,
                    anchor = Rect(336f, 837f, 384f, 885f),
                    actions = listOf(V2OverflowAction("Settings", V2Glyphs.Settings) {}),
                    onDismiss = {},
                )
            }
        }
        rule.mainClock.advanceTimeBy(1000)
        rule.onNodeWithContentDescription("Settings").assertExists()
        assertEquals(1f, backdrop.fraction, 0f)
        assertEquals("the page adds no second dim", 0f, backdrop.dimFraction, 0f)

        onUi { isOpen.value = false }
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(1000)
        assertEquals("sharp again", 0f, backdrop.fraction, 0f)
    }

    @Test
    fun theThreeDotMenuGrowsToItsLongestLabelAwayFromItsButton() {
        val label = mutableStateOf("Tags")
        setThemed(surface = V2Surface.Launcher) {
            V2OverflowMenuOverlay(
                open = true,
                anchor = Rect(256f, 337f, 304f, 385f),
                actions = listOf(V2OverflowAction(label.value, V2Glyphs.Settings) {}),
                onDismiss = {},
            )
        }
        rule.mainClock.advanceTimeBy(1000)
        val short = rule.onNodeWithContentDescription("Tags").fetchSemanticsNode().boundsInRoot
        onUi { label.value = "Show apps as grid" }
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(100)
        val long = rule.onNodeWithContentDescription(label.value).fetchSemanticsNode().boundsInRoot
        assertTrue("wider for the long label: $short, $long", long.width > short.width)
        assertEquals("still lined up with the button", short.right, long.right, 1f)
    }

    @Test
    fun aLightPageIsDimmedByTheScrimAndTheWallpaperByTheGlassOne() {
        val surface = mutableStateOf(V2Surface.Page)
        var page = Color.Unspecified
        var glass = Color.Unspecified
        rule.setContent {
            NLauncherTheme(ThemeSpec(mode = ThemeMode.Light), surface = surface.value) {
                page = LauncherTheme.colors.scrim.copy(alpha = 0.32f)
                glass = LauncherTheme.colors.scrimGlass
                Box(Modifier.fillMaxSize().background(Color.Gray)) { V2Scrim() }
            }
        }
        rule.mainClock.advanceTimeByFrame()
        assertNear(page.compositeOver(Color.Gray), pixel())
        onUi { surface.value = V2Surface.Launcher }
        Snapshot.sendApplyNotifications()
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
        assertNear(glass.compositeOver(Color.Gray), pixel())
    }

    @Test
    fun aDarkPageKeepsTheGlassScrimSinceItsBackdropDimsToo() {
        var glass = Color.Unspecified
        rule.setContent {
            NLauncherTheme(ThemeSpec(mode = ThemeMode.Dark), surface = V2Surface.Page) {
                glass = LauncherTheme.colors.scrimGlass
                Box(Modifier.fillMaxSize().background(Color.Gray)) { V2Scrim() }
            }
        }
        rule.mainClock.advanceTimeByFrame()
        assertNear(glass.compositeOver(Color.Gray), pixel())
    }

    /** The colour half way across the screen at [y], by default half way down it. */
    private fun pixel(y: Int? = null): Int = rule.runOnUiThread {
        val view = rule.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        bitmap.getPixel(view.width / 2, y ?: (view.height / 2))
    }

    private fun assertNear(expected: Color, actual: Int) =
        assertEquals(android.graphics.Color.red(expected.toArgb()).toFloat(), android.graphics.Color.red(actual).toFloat(), 2f)
}
