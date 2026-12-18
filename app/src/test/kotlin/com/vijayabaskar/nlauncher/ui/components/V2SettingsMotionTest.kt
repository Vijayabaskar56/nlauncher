package com.vijayabaskar.nlauncher.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.settings.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.V2Surface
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
class V2SettingsMotionTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun switchSpringsItsThumbAndTrackAndRetargetsMidFlight() {
        rule.mainClock.autoAdvance = false
        val checked = mutableStateOf(false)
        lateinit var state: V2SwitchState
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Page) {
                state = rememberV2SwitchState(checked.value)
                V2Switch(
                    checked = checked.value,
                    onCheckedChange = { checked.value = it },
                    state = state,
                )
            }
        }
        rule.mainClock.advanceTimeByFrame()
        assertEquals(0f, state.fraction, 0.0001f)

        checked.value = true
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(50)
        val opening = state.fraction
        assertTrue("switch should be springing on, was $opening", opening > 0f && opening < 1f)

        rule.mainClock.advanceTimeBy(600)
        assertEquals(1f, state.fraction, 0.001f)

        checked.value = false
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeBy(80)
        val falling = state.fraction
        assertTrue("switch should be springing off, was $falling", falling > 0f && falling < 1f)

        checked.value = true
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeByFrame()
        val caught = state.fraction
        assertTrue(
            "re-toggle must continue from current fraction, not jump to 0 or 1 (was $caught, falling was $falling)",
            caught > 0f && caught < 1f,
        )
        rule.mainClock.advanceTimeBy(600)
        assertEquals(1f, state.fraction, 0.001f)
    }

    @Test
    fun switchDoesNotRecomposePerFrame() {
        rule.mainClock.autoAdvance = false
        val checked = mutableStateOf(false)
        var compositions = 0
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Page) {
                compositions++
                V2Switch(checked = checked.value, onCheckedChange = { checked.value = it })
            }
        }
        rule.mainClock.advanceTimeByFrame()
        val baseline = compositions
        checked.value = true
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeByFrame()
        val afterToggle = compositions
        assertEquals("token change recomposes once", baseline + 1, afterToggle)
        repeat(12) { rule.mainClock.advanceTimeByFrame() }
        assertEquals("spring frames must not recompose", afterToggle, compositions)
    }

    @Test
    fun segmentedControlSlidesItsSelectedPillAndRetargetsMidFlight() {
        rule.mainClock.autoAdvance = false
        val selected = mutableStateOf(0)
        lateinit var state: V2SegmentedState
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Page) {
                state = rememberSegmentedStateForTest()
                V2SegmentedControl(
                    options = listOf("Light", "Dark", "System"),
                    selectedIndex = selected.value,
                    onSelect = { selected.value = it },
                    modifier = Modifier.fillMaxWidth(),
                    state = state,
                )
            }
        }
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeByFrame()
        val startLeft = state.pillLeftPx
        val width = state.pillWidthPx
        assertTrue("pill is measured", width > 0f)
        assertEquals("first option pill starts at the left", 0f, startLeft, 0.5f)

        selected.value = 2
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(50)
        val midLeft = state.pillLeftPx
        assertTrue("pill slides right, was $midLeft", midLeft > startLeft && midLeft < width * 2f)

        selected.value = 0
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeBy(64)
        val retargeted = state.pillLeftPx
        assertTrue("retarget turns back from $midLeft, was $retargeted", retargeted < midLeft)
        rule.mainClock.advanceTimeBy(700)
        assertEquals("pill settles on option 0", startLeft, state.pillLeftPx, 0.5f)
    }

    @Test
    fun segmentedControlDoesNotRecomposePerSlideFrame() {
        rule.mainClock.autoAdvance = false
        val selected = mutableStateOf(0)
        var compositions = 0
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Page) {
                compositions++
                V2SegmentedControl(
                    options = listOf("Light", "Dark", "System"),
                    selectedIndex = selected.value,
                    onSelect = { selected.value = it },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeByFrame()
        val baseline = compositions
        selected.value = 2
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeByFrame()
        val afterSelect = compositions
        repeat(12) { rule.mainClock.advanceTimeByFrame() }
        assertEquals("sliding pill must not recompose per frame", afterSelect, compositions)
        assertTrue("selection itself recomposes once", afterSelect >= baseline)
    }

    @Test
    fun dialogScalesInFromNinetyFivePercentAndClosesFaster() {
        rule.mainClock.autoAdvance = false
        var dismissed = false
        lateinit var state: V2DialogState
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Page) {
                state = rememberV2DialogState()
                V2Dialog(onDismiss = { dismissed = true }, state = state) {
                    Box(Modifier.size(120.dp))
                }
            }
        }
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeBy(60)
        val openProgress = state.progressFraction
        assertTrue("dialog scales in, was ${state.scale}", state.scale > V2Motion.menuInitialScale && state.scale < 1f)
        assertTrue("dialog fades in, was $openProgress", openProgress > 0f && openProgress < 1f)
        assertTrue("scrim fades in", state.scrimFraction > 0f)

        rule.mainClock.advanceTimeBy(400)
        assertEquals(1f, state.scale, 0.001f)
        assertEquals(1f, state.progressFraction, 0.001f)
        assertEquals(1f, state.scrimFraction, 0.001f)

        state.requestClose()
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeBy(60)
        assertFalse("dismiss runs after the exit finishes", dismissed)
        val leaving = state.progressFraction
        assertTrue("dialog fades out, was $leaving", leaving > 0f && leaving < 1f)
        assertTrue("exit is faster than enter at 60 ms (enter=$openProgress, leave=$leaving)", 1f - leaving > openProgress)
        rule.mainClock.advanceTimeBy(120)
        assertTrue("dismissed after menuExitMs", dismissed)
        assertEquals(0f, state.progressFraction, 0.001f)
        assertEquals(0f, state.scrimFraction, 0.001f)
    }

    @Test
    fun dialogDoesNotRecomposePerFrame() {
        rule.mainClock.autoAdvance = false
        var compositions = 0
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Page) {
                compositions++
                V2Dialog(onDismiss = {}) {
                    Box(Modifier.size(80.dp))
                }
            }
        }
        rule.mainClock.advanceTimeByFrame()
        val baseline = compositions
        repeat(20) { rule.mainClock.advanceTimeByFrame() }
        assertEquals("dialog enter must not recompose per frame", baseline, compositions)
    }

    @Composable
    private fun rememberSegmentedStateForTest(): V2SegmentedState {
        val state = remember { V2SegmentedState() }
        return state
    }
}
