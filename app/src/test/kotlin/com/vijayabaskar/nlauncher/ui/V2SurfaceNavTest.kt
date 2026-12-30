package com.vijayabaskar.nlauncher.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.click
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.settingsearch.LauncherSettingsSection
import com.vijayabaskar.nlauncher.settingsearch.SettingCategory
import com.vijayabaskar.nlauncher.settingsearch.SettingDestination
import com.vijayabaskar.nlauncher.settingsearch.SettingTarget
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2BackdropCover
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2OverflowAction
import com.vijayabaskar.nlauncher.ui.components.V2OverflowMenuOverlay
import com.vijayabaskar.nlauncher.ui.home.SwipeUpRule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class V2SurfaceNavTest {
    @get:Rule
    val rule = createComposeRule()

    private fun setStack(): Pair<V2SearchNavState, CoroutineScope> {
        lateinit var state: V2SearchNavState
        lateinit var scope: CoroutineScope
        rule.mainClock.autoAdvance = false
        rule.setContent {
            state = remember { V2SearchNavState() }
            scope = rememberCoroutineScope()
            V2SearchSurfaceStack(
                state = state,
                fromTop = false,
                home = { Box(Modifier.size(100.dp).testTag("home")) },
                search = { Box(Modifier.size(100.dp).testTag("search")) },
            )
        }
        rule.mainClock.advanceTimeByFrame()
        return state to scope
    }

    @Test
    fun aKeyboardCannotReachHomeWhileSearchCoversIt() {
        lateinit var focus: FocusManager
        lateinit var inputMode: InputModeManager
        lateinit var state: V2SearchNavState
        lateinit var scope: CoroutineScope
        rule.setContent {
            focus = LocalFocusManager.current
            inputMode = LocalInputModeManager.current
            state = remember { V2SearchNavState() }
            scope = rememberCoroutineScope()
            V2SearchSurfaceStack(
                state = state,
                fromTop = false,
                home = { Box(Modifier.size(100.dp).onFocusChanged { homeFocused = it.isFocused }.clickable {}) },
                search = {
                    Column {
                        repeat(2) { row -> Box(Modifier.size(100.dp).testTag("row$row").clickable {}) }
                    }
                },
            )
        }
        rule.runOnUiThread { inputMode.requestInputMode(InputMode.Keyboard) }
        rule.runOnUiThread { focus.moveFocus(FocusDirection.Next) }
        rule.waitForIdle()
        assertTrue("alone, Home takes the focus", homeFocused)

        rule.runOnUiThread {
            focus.clearFocus()
            scope.launch { state.open(animationsDisabled = true) }
        }
        rule.waitForIdle()
        val visited = mutableSetOf<String>()
        for (direction in listOf(FocusDirection.Next, FocusDirection.Previous, FocusDirection.Up, FocusDirection.Down)) {
            repeat(4) {
                rule.runOnUiThread { focus.moveFocus(direction) }
                rule.waitForIdle()
                assertFalse("$direction left Search for Home", homeFocused)
                visited += rule.onNode(isFocused()).fetchSemanticsNode().config[SemanticsProperties.TestTag]
            }
        }
        assertEquals("both rows are still reached", setOf("row0", "row1"), visited)

        rule.runOnUiThread { scope.launch { state.close(animationsDisabled = true) } }
        rule.waitForIdle()
        rule.runOnUiThread { focus.moveFocus(FocusDirection.Next) }
        rule.waitForIdle()
        assertTrue("with Search gone, Home takes it again", homeFocused)
    }

    private var homeFocused = false

    private fun follow(scope: CoroutineScope, state: V2SearchNavState, progress: Float) {
        rule.runOnIdle {
            scope.launch(start = CoroutineStart.UNDISPATCHED) { state.follow(progress) }
        }
    }

    @Test
    fun swipeUpFollowDrivesTheLayersAndRubberBandsPastTheEnd() {
        val (state, scope) = setStack()
        assertFalse(state.searchComposed)
        assertEquals(1f, v2SearchHomeScale(0f), 0.0001f)
        assertEquals(915f, v2SearchTranslationY(0f, height = 915f, fromTop = false), 0.0001f)
        assertEquals(0f, v2SearchTranslationY(1f, height = 915f, fromTop = false), 0.0001f)

        follow(scope, state, 0.25f)
        rule.mainClock.advanceTimeByFrame()
        assertEquals(0.25f, state.progress.value, 0.001f)
        assertTrue(state.searchComposed)
        assertFalse("finger follow must not ready focus", state.focusReady)
        assertEquals(0.99f, v2SearchHomeScale(state.progress.value), 0.0001f)
        assertEquals(0.75f, v2SearchHomeAlpha(state.progress.value), 0.0001f)
        assertEquals(0.25f, v2SearchLayerAlpha(state.progress.value), 0.0001f)
        assertEquals(686.25f, v2SearchTranslationY(state.progress.value, height = 915f, fromTop = false), 0.01f)
        // Coming from the top translates negatively before settling.
        assertEquals(-686.25f, v2SearchTranslationY(0.25f, height = 915f, fromTop = true), 0.01f)

        // Moving past the full height keeps following with rubber-band resistance.
        val banded = SwipeUpRule.progress(1.8f * 915f, 915f)
        follow(scope, state, banded)
        rule.mainClock.advanceTimeByFrame()
        val overdrag = state.progress.value
        assertTrue("rubber band keeps following past the end, was $overdrag", overdrag > 1f)
        assertTrue("rubber band resists extra travel, was $overdrag", overdrag < 1.5f)
        assertEquals(banded, overdrag, 0.001f)
        assertEquals(0f, v2SearchHomeAlpha(overdrag), 0.0001f)
        assertEquals(1f, v2SearchLayerAlpha(overdrag), 0.0001f)
        assertFalse(state.focusReady)
    }

    @Test
    fun swipeUpCancelSettlesBackToHomeWithinAMomentAndDropsSearch() {
        val (state, scope) = setStack()
        follow(scope, state, 0.4f)
        rule.mainClock.advanceTimeByFrame()
        rule.runOnIdle { scope.launch { state.close(animationsDisabled = false) } }
        rule.mainClock.advanceTimeBy(48)
        val mid = state.progress.value
        assertTrue("cancel springs back from $mid", mid < 0.4f && mid > 0f)
        assertFalse(state.focusReady)

        // The slow rubber band kept Search composed for most of a second after the finger left.
        rule.mainClock.advanceTimeBy(500)
        assertEquals(0f, state.progress.value, 0.001f)
        assertFalse(state.focusReady)
        assertFalse("Search layer is dropped after cancel", state.searchComposed)
    }

    @Test
    fun aSwipeCaughtWhileItSettlesBackGoesOnFromWhereItIs() {
        val (state, scope) = setStack()
        follow(scope, state, 0.4f)
        rule.mainClock.advanceTimeByFrame()
        rule.runOnIdle { scope.launch { state.close(animationsDisabled = false) } }
        rule.mainClock.advanceTimeBy(48)
        val caught = state.progress.value
        rule.runOnIdle { scope.launch { state.open(animationsDisabled = false) } }
        rule.mainClock.advanceTimeByFrame()
        assertEquals("opening must not jump", caught, state.progress.value, 0.08f)
        rule.mainClock.advanceTimeBy(1500)
        assertEquals(1f, state.progress.value, 0.001f)
        assertTrue(state.searchComposed)
    }

    @Test
    fun backMidTransitionReversesFromCurrentProgressWithoutJumping() {
        val (state, scope) = setStack()
        follow(scope, state, 0.3f)
        rule.runOnIdle { scope.launch { state.open(animationsDisabled = false) } }
        rule.mainClock.advanceTimeBy(48)
        val mid = state.progress.value
        assertTrue("the swipe is settling into Search, was $mid", mid > 0.3f && mid < 0.99f)

        // Back arrives mid-transition: reverse from wherever the animation is now.
        rule.runOnIdle { scope.launch { state.close(animationsDisabled = false) } }
        val reversedAt = state.progress.value
        assertEquals("reversal must not jump", mid, reversedAt, 0.02f)
        rule.mainClock.advanceTimeBy(80)
        val reversing = state.progress.value
        assertTrue("reversing should move toward Home, was $reversing", reversing < reversedAt)
        assertTrue(reversing >= 0f)

        rule.mainClock.advanceTimeBy(400)
        assertEquals(0f, state.progress.value, 0.001f)
        assertFalse(state.searchComposed)
    }

    @Test
    fun canceledBackSpringsBackToSearchAndRestoresFocusAtOnce() {
        val (state, scope) = setStack()
        follow(scope, state, 0.45f)
        rule.mainClock.advanceTimeByFrame()
        assertFalse(state.focusReady)
        rule.runOnIdle { scope.launch { state.open(animationsDisabled = false) } }
        rule.mainClock.advanceTimeBy(32)
        val mid = state.progress.value
        assertTrue("cancelled back springs toward Search from $mid", mid > 0.45f && mid < 1f)
        assertTrue("typing carries on while the surface is still on its way back", state.focusReady)
        var peak = mid
        repeat(90) {
            rule.mainClock.advanceTimeByFrame()
            peak = maxOf(peak, state.progress.value)
        }
        assertTrue("a cancelled back must not bounce Search past its place, peaked at $peak", peak <= 1.0001f)
        assertEquals(1f, state.progress.value, 0.001f)
        assertTrue("focus and keyboard return after cancel", state.focusReady)
    }

    @Test
    fun withReducedMotionACancelledSwipeAndACancelledBackSnap() {
        val (state, scope) = setStack()
        follow(scope, state, 0.4f)
        rule.runOnIdle { scope.launch(start = CoroutineStart.UNDISPATCHED) { state.close(animationsDisabled = true) } }
        assertEquals(0f, state.progress.value, 0f)
        assertFalse(state.searchComposed)

        follow(scope, state, 0.6f)
        rule.runOnIdle { scope.launch(start = CoroutineStart.UNDISPATCHED) { state.open(animationsDisabled = true) } }
        assertEquals(1f, state.progress.value, 0f)
        assertTrue(state.focusReady)
    }

    /** Progress [frames] frames after Search is let go at 0.6, falling at [speed]. */
    private fun V2SearchNavState.closeAt(speed: Float, frames: Int): Float {
        rule.runOnIdle {
            openStackScope.launch(start = CoroutineStart.UNDISPATCHED) {
                follow(0.6f)
                leaveByPull(speed)
                close(animationsDisabled = false)
            }
        }
        repeat(frames) { rule.mainClock.advanceTimeByFrame() }
        return progress.value
    }

    @Test
    fun aFlickClosesSearchAtTheFingersSpeedAndStopsAtHome() {
        val state = setOpenStack {}
        val still = state.closeAt(speed = 0f, frames = 3)
        rule.mainClock.advanceTimeBy(1000)
        val flicked = state.closeAt(speed = 4f, frames = 3)
        assertTrue("a flick must leave faster than a pull let go at rest, $flicked vs $still", flicked < still)

        rule.mainClock.advanceTimeBy(1000)
        var lowest = 1f
        state.closeAt(speed = 30f, frames = 0)
        repeat(30) {
            rule.mainClock.advanceTimeByFrame()
            lowest = minOf(lowest, state.progress.value)
        }
        assertEquals("Search must not fly past Home", 0f, lowest, 0.0001f)
        assertFalse(state.searchComposed)
    }

    @Test
    fun aSwipeSettlesIntoSearchAtTheFingersSpeedWithoutOvershootAndTakesTypingAtOnce() {
        val (state, scope) = setStack()
        fun openAt(speed: Float): Float {
            follow(scope, state, 0.2f)
            rule.runOnIdle {
                state.letGo(speed)
                scope.launch(start = CoroutineStart.UNDISPATCHED) { state.open(animationsDisabled = false) }
            }
            repeat(3) { rule.mainClock.advanceTimeByFrame() }
            return state.progress.value
        }
        val still = openAt(speed = 0f)
        rule.mainClock.advanceTimeBy(1000)
        val mid = openAt(speed = 5f)
        assertTrue("a flick opens faster than a swipe let go at rest, $mid vs $still", mid > still)

        rule.mainClock.advanceTimeBy(1000)
        var peak = openAt(speed = 90f)
        assertTrue(state.searchComposed)
        assertTrue("the field and keyboard never wait for the surface", state.focusReady)
        repeat(60) {
            rule.mainClock.advanceTimeByFrame()
            peak = maxOf(peak, state.progress.value)
        }
        assertEquals(1f, state.progress.value, 0.001f)
        assertTrue("open must not overshoot past Search, peaked at $peak", peak <= 1.0001f)
        assertTrue(state.focusReady)
    }

    @Test
    fun openFromARubberBandedSwipeSettlesBackToSearch() {
        val (state, scope) = setStack()
        follow(scope, state, 1.2f)
        rule.mainClock.advanceTimeByFrame()
        rule.runOnIdle { scope.launch { state.open(animationsDisabled = false) } }
        rule.mainClock.advanceTimeBy(1000)
        assertEquals(1f, state.progress.value, 0.001f)
        assertTrue(state.focusReady)
    }

    @Test
    fun closeAfterAPullContinuesDownFromWhereTheFingerLeftIt() {
        val state = setOpenStack {}
        // The pull hand-off: progress snaps to where the finger let go, then Search closes.
        rule.runOnIdle {
            openStackScope.launch(start = CoroutineStart.UNDISPATCHED) {
                state.snapProgress(0.6f)
                state.close(animationsDisabled = false)
            }
        }
        var previous = 0.6f
        repeat(4) {
            rule.mainClock.advanceTimeByFrame()
            val now = state.progress.value
            assertTrue("close must only move toward Home, went $previous -> $now", now <= previous + 0.0001f)
            previous = now
        }
        assertTrue("close is under way, was $previous", previous < 0.6f && previous > 0f)
        rule.mainClock.advanceTimeBy(1000)
        assertEquals(0f, state.progress.value, 0.001f)
        assertFalse(state.searchComposed)
        assertFalse(state.focusReady)
    }

    @Test
    fun withReducedMotionOpenAndCloseSnapInOneStep() {
        val (state, scope) = setStack()
        rule.runOnIdle { scope.launch(start = CoroutineStart.UNDISPATCHED) { state.open(animationsDisabled = true) } }
        assertEquals(1f, state.progress.value, 0.0001f)
        assertTrue(state.focusReady)

        rule.runOnIdle { scope.launch(start = CoroutineStart.UNDISPATCHED) { state.close(animationsDisabled = true) } }
        assertEquals(0f, state.progress.value, 0.0001f)
        assertFalse(state.searchComposed)
        assertFalse(state.focusReady)
    }

    @Test
    fun aTapOnAButtonInsideSearchReachesItAndATapOnEmptySearchSpaceDoesNotReachHome() {
        var buttonTaps = 0
        var homeTaps = 0
        rule.setContent {
            V2SearchSurfaceStack(
                state = remember { V2SearchNavState(initialSearch = true) },
                fromTop = false,
                onPullDismiss = {},
                home = {
                    Box(Modifier.fillMaxSize().testTag("home").clickable { homeTaps++ })
                },
                search = {
                    Box(Modifier.size(120.dp).testTag("button").clickable { buttonTaps++ })
                },
            )
        }
        rule.waitForIdle()

        // click() injects a move between down and up, as a real finger usually does.
        rule.onNodeWithTag("button").performTouchInput { click() }
        // Home's semantics are cleared under Search, so tap through the root, well clear of the button.
        rule.onRoot().performTouchInput { click(bottomCenter - androidx.compose.ui.geometry.Offset(0f, 40f)) }
        rule.waitForIdle()

        assertEquals("the tap must reach the button inside Search", 1, buttonTaps)
        assertEquals("Search must keep taps from the Home below it", 0, homeTaps)
    }

    /** Search over a Home that is one icon and otherwise empty, both counting what reaches them. */
    private fun setTappableStack(initialSearch: Boolean, onHomeTap: () -> Unit, onSearchTap: () -> Unit): V2SearchNavState {
        lateinit var state: V2SearchNavState
        rule.mainClock.autoAdvance = false
        rule.setContent {
            state = remember { V2SearchNavState(initialSearch) }
            openStackScope = rememberCoroutineScope()
            V2SearchSurfaceStack(
                state = state,
                fromTop = false,
                onPullDismiss = { openStackScope.launch { state.close(animationsDisabled = false) } },
                home = { Box(Modifier.size(120.dp).testTag("icon").clickable(onClick = onHomeTap)) },
                search = { Box(Modifier.fillMaxSize().testTag("search").clickable(onClick = onSearchTap)) },
            )
        }
        rule.mainClock.advanceTimeByFrame()
        return state
    }

    @Test
    fun aHomeIconAnswersOneFrameAfterAPullOnSearchIsReleased() {
        var homeTaps = 0
        var searchTaps = 0
        val state = setTappableStack(initialSearch = true, onHomeTap = { homeTaps++ }, onSearchTap = { searchTaps++ })
        rule.onNodeWithTag("search").performTouchInput {
            swipeDown(startY = top + 200f, endY = top + 500f, durationMillis = 200)
        }
        rule.mainClock.advanceTimeByFrame()
        val leaving = state.progress.value
        assertTrue("Search is still on its way out, at $leaving", state.searchComposed && leaving > 0.1f)

        rule.onRoot().performTouchInput { click(topLeft + androidx.compose.ui.geometry.Offset(60f, 60f)) }
        rule.mainClock.advanceTimeByFrame()
        assertEquals("the icon under the finger launches", 1, homeTaps)
        // Where Home is empty, the leaving rows must not catch the tap either.
        rule.onRoot().performTouchInput { click(bottomCenter - androidx.compose.ui.geometry.Offset(0f, 40f)) }
        rule.mainClock.advanceTimeByFrame()
        assertEquals("a row that is leaving takes nothing", 0, searchTaps)
        rule.onNodeWithTag("icon").assertExists()

        rule.mainClock.advanceTimeBy(1000)
        assertFalse(state.searchComposed)
    }

    @Test
    fun aHomeIconAnswersOneFrameAfterAShortSwipeIsLetGo() {
        var homeTaps = 0
        val state = setTappableStack(initialSearch = false, onHomeTap = { homeTaps++ }, onSearchTap = {})
        follow(openStackScope, state, 0.14f)
        rule.mainClock.advanceTimeByFrame()
        rule.runOnIdle {
            openStackScope.launch(start = CoroutineStart.UNDISPATCHED) { state.close(animationsDisabled = false) }
        }
        rule.mainClock.advanceTimeByFrame()
        assertTrue("Search is still on its way out", state.searchComposed)
        rule.onRoot().performTouchInput { click(topLeft + androidx.compose.ui.geometry.Offset(60f, 60f)) }
        rule.mainClock.advanceTimeByFrame()
        assertEquals(1, homeTaps)
    }

    @Test
    fun aTapOpensAndClosesSearchInOneStep() {
        val (state, scope) = setStack()
        rule.runOnIdle { scope.launch(start = CoroutineStart.UNDISPATCHED) { state.open(animationsDisabled = false) } }
        assertEquals("no finger moved it, so it is just there", 1f, state.progress.value, 0f)
        assertTrue(state.searchComposed)
        assertTrue("the field and keyboard are ready in the same pass", state.focusReady)

        rule.runOnIdle { scope.launch(start = CoroutineStart.UNDISPATCHED) { state.close(animationsDisabled = false) } }
        assertEquals(0f, state.progress.value, 0f)
        assertFalse(state.searchComposed)
        assertFalse(state.focusReady)
    }

    @Test
    fun aCutToHomeDropsTheSearchLayerEvenWhileItIsSettling() {
        val (state, scope) = setStack()
        follow(scope, state, 0.45f)
        rule.runOnIdle { scope.launch { state.open(animationsDisabled = false) } }
        rule.mainClock.advanceTimeBy(32)
        assertTrue(state.searchComposed)
        rule.runOnIdle { scope.launch(start = CoroutineStart.UNDISPATCHED) { state.cutToHome() } }
        rule.mainClock.advanceTimeByFrame()
        assertEquals(0f, state.progress.value, 0f)
        assertFalse(state.searchComposed)
        assertFalse(state.focusReady)
        assertEquals("whoever drives the surface looks again", 1, state.homeCuts)
    }

    @Test
    fun aCaughtSearchIsLetGoAtTheSpeedItMovesNotTheFingers() {
        val (state, scope) = setStack()
        follow(scope, state, 0.7f)
        rule.runOnIdle { scope.launch { state.close(animationsDisabled = false) } }
        rule.mainClock.advanceTimeByFrame()
        rule.runOnIdle { state.prepareFollow() }
        val caught = state.progress.value
        assertTrue("on its way out: $caught", caught in 0.3f..0.7f)
        rule.runOnIdle {
            state.letGo(2f)
            scope.launch(start = CoroutineStart.UNDISPATCHED) { state.open(animationsDisabled = false) }
        }
        assertEquals(2f * (1f - caught), state.progress.velocity, 0.01f)
    }

    @Test
    fun aNewSwipeTakesALeavingSearchOnFromWhereItIs() {
        val (state, scope) = setStack()
        follow(scope, state, 0.4f)
        rule.runOnIdle { scope.launch { state.close(animationsDisabled = false) } }
        rule.mainClock.advanceTimeBy(48)
        val caught = state.progress.value
        follow(scope, state, 0.02f)
        assertTrue("it must not drop back under the finger, $caught to ${state.progress.value}", state.progress.value >= caught)
        assertFalse(state.isLeaving)
        follow(scope, state, 1f)
        assertEquals(1f, state.progress.value, 0.001f)

        // The next swipe from Home starts from Home.
        rule.runOnIdle { scope.launch { state.close(animationsDisabled = true) } }
        rule.mainClock.advanceTimeByFrame()
        follow(scope, state, 0.02f)
        assertEquals(0.02f, state.progress.value, 0.001f)
    }

    @Test
    fun theFieldIsNeverReadyWhileSomethingCoversSearch() {
        var covered = true
        val state = V2SearchNavState(canType = { !covered })
        runBlocking { state.open(animationsDisabled = false) }
        assertFalse("Settings opened over it in the same frame", state.focusReady)
        runBlocking { state.open(animationsDisabled = false) }
        assertFalse("or during a back gesture that is then cancelled", state.focusReady)
        covered = false
        assertTrue("closing it hands the field back", state.focusReady)
    }

    @Test
    fun theSettleSpeedIsHeldToWhatTheSpringCanStop() {
        assertEquals(2f, settleSpeed(2f, remaining = 0.5f), 0f)
        assertEquals(0.5f * 38.73f, settleSpeed(100f, remaining = 0.5f), 0.01f)
        assertEquals(-0.5f * 38.73f, settleSpeed(-100f, remaining = -0.5f), 0.01f)
        assertEquals("moving away from the target needs no limit", -100f, settleSpeed(-100f, remaining = 0.5f), 0f)
    }

    @Test
    fun swipeUpFollowDoesNotRecomposePerFrame() {
        lateinit var state: V2SearchNavState
        lateinit var scope: CoroutineScope
        var compositions = 0
        rule.mainClock.autoAdvance = false
        rule.setContent {
            compositions++
            state = remember { V2SearchNavState() }
            scope = rememberCoroutineScope()
            V2SearchSurfaceStack(
                state = state,
                fromTop = false,
                home = { Box(Modifier.size(100.dp).testTag("home")) },
                search = { Box(Modifier.size(100.dp).testTag("search")) },
            )
        }
        rule.mainClock.advanceTimeByFrame()
        follow(scope, state, 0.05f)
        rule.mainClock.advanceTimeByFrame()
        val baseline = compositions

        for (step in 1..20) {
            follow(scope, state, step / 20f)
            rule.mainClock.advanceTimeByFrame()
        }
        assertEquals("follow must only invalidate draw layers, not recompose", baseline, compositions)
        assertTrue(state.progress.value > 0.9f)
    }

    /** The open stack's composition scope, for driving its state from a test. */
    private lateinit var openStackScope: CoroutineScope

    private fun setOpenStack(covered: Boolean = false, onPullDismiss: () -> Unit): V2SearchNavState {
        lateinit var state: V2SearchNavState
        rule.mainClock.autoAdvance = false
        rule.setContent {
            state = remember { V2SearchNavState(initialSearch = true) }
            openStackScope = rememberCoroutineScope()
            V2SearchSurfaceStack(
                state = state,
                fromTop = true,
                onPullDismiss = onPullDismiss,
                home = { Box(Modifier.fillMaxSize().testTag("home")) },
                search = {
                    Box(Modifier.fillMaxSize().testTag("search"))
                    if (covered) V2BackdropCover { 1f }
                },
            )
        }
        rule.mainClock.advanceTimeByFrame()
        return state
    }

    @Test
    fun aPullDownOnSearchClosesItAndLeavesDownwardEvenWhenItCameFromTheTop() {
        var dismissed = 0
        val state = setOpenStack { dismissed++ }
        rule.onNodeWithTag("search").performTouchInput { swipeDown(startY = top + 20f, endY = bottom, durationMillis = 300) }
        rule.mainClock.advanceTimeBy(500)
        assertEquals(1, dismissed)
        assertTrue("Search leaves downward after a pull", state.exitsDownward)
        assertTrue("Home comes back from where the finger left it, was ${state.progress.value}", state.progress.value < 1f)
    }

    @Test
    fun aShortSlowPullSpringsSearchBack() {
        var dismissed = 0
        setOpenStack { dismissed++ }
        rule.onNodeWithTag("search").performTouchInput {
            down(center)
            moveBy(androidx.compose.ui.geometry.Offset(0f, 60f), delayMillis = 200)
            moveBy(androidx.compose.ui.geometry.Offset(0f, 2f), delayMillis = 200)
            up()
        }
        rule.mainClock.advanceTimeBy(800)
        assertEquals(0, dismissed)
    }

    @Test
    fun aShortSlowPullOnTheFieldAtTheBottomClosesSearch() {
        var dismissed = 0
        setOpenStack { dismissed++ }
        rule.onNodeWithTag("search").performTouchInput {
            // Where the field sits: about 60 px above the bottom edge, with little room below.
            down(androidx.compose.ui.geometry.Offset(centerX, bottom - 60f))
            repeat(10) { moveBy(androidx.compose.ui.geometry.Offset(0f, 5f), delayMillis = 40) }
            moveBy(androidx.compose.ui.geometry.Offset(0f, 0f), delayMillis = 200)
            up()
        }
        rule.mainClock.advanceTimeBy(800)
        assertEquals("a short deliberate pull on the field closes Search", 1, dismissed)
    }

    @Test
    fun anOverlayOverSearchStopsThePull() {
        var dismissed = 0
        setOpenStack(covered = true) { dismissed++ }
        rule.onNodeWithTag("search").performTouchInput { swipeDown(startY = top + 20f, endY = bottom, durationMillis = 300) }
        rule.mainClock.advanceTimeBy(500)
        assertEquals("a sheet or menu over Search owns the swipe", 0, dismissed)
    }

    @Test
    fun aPullOnTheThreeDotMenuClosesTheMenuAndNotSearch() {
        var searchClosed = 0
        var menuClosed = 0
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                V2SearchSurfaceStack(
                    state = remember { V2SearchNavState(initialSearch = true) },
                    fromTop = false,
                    onPullDismiss = { searchClosed++ },
                    home = {},
                    search = {
                        Box(Modifier.fillMaxSize().testTag("search"))
                        V2OverflowMenuOverlay(
                            open = true,
                            anchor = Rect(336f, 837f, 384f, 885f),
                            actions = listOf(V2OverflowAction("Settings", V2Glyphs.Settings) {}),
                            onDismiss = { menuClosed++ },
                        )
                    },
                )
            }
        }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Settings").performTouchInput { swipeDown(startY = centerY, endY = centerY + 90f, durationMillis = 100) }
        rule.waitForIdle()
        assertEquals("a pull on the card closes the menu", 1, menuClosed)
        rule.onNodeWithTag("search").performTouchInput { swipeDown(startY = top + 20f, endY = bottom - 20f, durationMillis = 300) }
        rule.waitForIdle()
        assertEquals("a pull beside the card closes the menu", 2, menuClosed)
        assertEquals("the menu owns the swipe", 0, searchClosed)
    }

    @Test
    fun aPulledProgressScalesTheShownProgress() {
        assertEquals(1f, v2SearchPulledProgress(1f, 0f), 0.0001f)
        assertEquals(0.6f, v2SearchPulledProgress(1f, 0.4f), 0.0001f)
        assertEquals(0f, v2SearchPulledProgress(1f, 2f), 0.0001f)
    }

    @Test
    fun scrubbingTheAlphabetRailDownDoesNotPullSearchClosed() {
        var dismissed = 0
        val apps = ('A'..'L').map { letter -> "$letter app" }.map { title ->
            SettingResult(
                SettingDestination(
                    id = "setting:$title",
                    title = title,
                    keywords = emptyList(),
                    target = SettingTarget.Launcher(LauncherSettingsSection.Search),
                    category = SettingCategory.System,
                ),
            )
        }
        rule.mainClock.autoAdvance = true
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                V2SearchSurfaceStack(
                    state = remember { V2SearchNavState(initialSearch = true) },
                    fromTop = false,
                    onPullDismiss = { dismissed++ },
                    home = {},
                    search = {
                        LauncherScreen(
                            query = "",
                            sections = listOf(ResultSection(ResultSectionKind.Applications, apps)),
                            onQueryChange = {},
                            onLaunch = { _, _ -> },
                            icons = RowIcons(cached = { _, _ -> null }, lastShown = { null }, load = { _, _ -> null }),
                            iconStyleKey = 0,
                            onOpenSettings = {},
                            onShowActions = {},
                            onClose = {},
                            focusReady = false,
                        )
                    },
                )
            }
        }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Jump to A").performTouchInput {
            swipeDown(startY = centerY, endY = centerY + 300f, durationMillis = 300)
        }
        rule.waitForIdle()
        assertEquals("the rail owns its vertical drag", 0, dismissed)
    }
}
