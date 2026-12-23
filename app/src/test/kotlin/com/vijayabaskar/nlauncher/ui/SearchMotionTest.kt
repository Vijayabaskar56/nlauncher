package com.vijayabaskar.nlauncher.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.components.V2AZRail
import com.vijayabaskar.nlauncher.ui.components.V2AZRailState
import com.vijayabaskar.nlauncher.ui.components.V2BottomSheet
import com.vijayabaskar.nlauncher.ui.components.V2SheetState
import com.vijayabaskar.nlauncher.ui.components.rememberV2SheetState
import com.vijayabaskar.nlauncher.ui.components.V2OverflowAction
import com.vijayabaskar.nlauncher.ui.components.V2OverflowMenuOverlay
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.rememberV2AZRailState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import android.provider.Settings

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class SearchMotionTest {
    @get:Rule
    val rule = createComposeRule()

    private class RecordingHaptic : HapticFeedback {
        val seen = mutableListOf<HapticFeedbackType>()
        override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
            seen += hapticFeedbackType
        }
    }

    @Test
    fun theRailBubbleShowsTheLetterUnderTheFingerAtOnceAndFadesOnlyAsItLeaves() {
        rule.mainClock.autoAdvance = false
        val haptic = RecordingHaptic()
        val active = mutableStateOf<Char?>(null)
        val showBubble = mutableStateOf(false)
        lateinit var state: V2AZRailState
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                CompositionLocalProvider(LocalHapticFeedback provides haptic) {
                    state = rememberV2AZRailState()
                    V2AZRail(
                        activeLetter = active.value,
                        showBubble = showBubble.value,
                        letters = listOf('A', 'B', 'C'),
                        letterDescription = { "Jump to $it" },
                        onSelect = { letter ->
                            active.value = letter
                            showBubble.value = true
                        },
                        onTouchChange = { touching -> if (!touching) showBubble.value = false },
                        state = state,
                    )
                }
            }
        }
        rule.mainClock.advanceTimeByFrame()
        assertEquals(0f, state.bubbleFraction, 0.0001f)

        rule.onNodeWithContentDescription("Jump to A").performTouchInput { down(center) }
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeByFrame()
        assertTrue(haptic.seen.contains(HapticFeedbackType.SegmentTick))
        assertEquals("the bubble is there as the finger lands", 1f, state.bubbleFraction, 0f)
        assertEquals('A', state.bubbleLetter)
        assertTrue("beside the finger, was ${state.bubbleCenterY}", state.bubbleCenterY in 0f..20f)

        rule.onNodeWithContentDescription("Jump to A").performTouchInput { moveTo(Offset(center.x, center.y + 14f)) }
        assertEquals("the bubble follows the finger", 20.5f, state.bubbleCenterY, 1.5f)
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeByFrame()
        assertEquals("the new letter shows in the next frame", 'B', state.bubbleLetter)
        assertEquals(1f, state.bubbleFraction, 0f)
        assertTrue("second letter ticked", haptic.seen.count { it == HapticFeedbackType.SegmentTick } >= 2)

        rule.onNodeWithContentDescription("Jump to A").performTouchInput { up() }
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeBy(48)
        assertTrue("the bubble fades as it leaves, was ${state.bubbleFraction}", state.bubbleFraction in 0.01f..0.99f)
        assertEquals("still saying the letter it was left on", 'B', state.bubbleLetter)
        rule.mainClock.advanceTimeBy(V2Motion.fastMs.toLong())
        assertEquals(0f, state.bubbleFraction, 0f)
    }

    @Test
    fun railDragDoesNotRecomposePerMove() {
        rule.mainClock.autoAdvance = false
        val haptic = RecordingHaptic()
        val active = mutableStateOf<Char?>('A')
        var compositions = 0
        lateinit var state: V2AZRailState
        rule.setContent {
            compositions++
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                CompositionLocalProvider(LocalHapticFeedback provides haptic) {
                    state = rememberV2AZRailState()
                    V2AZRail(
                        activeLetter = active.value,
                        showBubble = true,
                        letters = listOf('A', 'B', 'C'),
                        letterDescription = { "Jump to $it" },
                        onSelect = { letter -> active.value = letter },
                        onTouchChange = {},
                        state = state,
                    )
                }
            }
        }
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeBy(500)
        val baseline = compositions

        rule.onNodeWithContentDescription("Jump to A").performTouchInput { down(center) }
        repeat(10) { step ->
            rule.onNodeWithContentDescription("Jump to A").performTouchInput {
                moveTo(Offset(center.x, center.y + (step % 3 - 1) * 2f))
            }
            rule.mainClock.advanceTimeByFrame()
        }
        rule.onNodeWithContentDescription("Jump to A").performTouchInput { up() }
        rule.mainClock.advanceTimeBy(300)

        assertNotNull(state)
        assertEquals("dragging inside one letter must not recompose", baseline, compositions)
    }

    @Test
    fun sheetCloseMidOpenContinuesFromCurrentFractionAndFadesScrim() {
        rule.mainClock.autoAdvance = false
        var dismissed = false
        lateinit var state: V2SheetState
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                state = rememberV2SheetState()
                V2BottomSheet(onDismiss = { dismissed = true }, state = state) {
                    Box(Modifier.size(200.dp, 120.dp))
                }
            }
        }
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeBy(60)
        val opening = state.visibleFraction
        assertTrue("sheet is mid-open, was $opening", opening > 0f && opening < 1f)

        state.requestClose()
        rule.mainClock.advanceTimeByFrame()
        val caught = state.visibleFraction
        assertTrue(
            "close catches the sheet where it is without jumping, was $caught (opening $opening)",
            caught <= opening + 0.05f && caught >= 0f,
        )
        rule.mainClock.advanceTimeBy(400)
        assertTrue(dismissed)
        assertEquals(0f, state.visibleFraction, 0.001f)
    }

    @Test
    fun overflowMenuOpensAnchoredAndHonoursAnimationsDisabled() {
        rule.mainClock.autoAdvance = false
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val resolver = context.contentResolver
        val previousScale = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        try {
            val open = mutableStateOf(false)
            var settingsClicked = false
            rule.setContent {
                NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                    V2OverflowMenuOverlay(
                        open = open.value,
                        anchor = Rect(336f, 837f, 384f, 885f),
                        actions = listOf(
                            V2OverflowAction("Settings", V2Glyphs.Settings) { settingsClicked = true },
                            V2OverflowAction("All apps", V2Glyphs.Grid) {},
                        ),
                        onDismiss = { open.value = false },
                    )
                }
            }
            rule.mainClock.advanceTimeByFrame()
            rule.runOnIdle { open.value = true }
            Snapshot.sendApplyNotifications()
            rule.mainClock.advanceTimeByFrame()
            rule.mainClock.advanceTimeByFrame()
            rule.onNodeWithContentDescription("Settings").assertExists()
            rule.onNodeWithContentDescription("Settings").performClick()
            rule.runOnIdle {}
            assertTrue("action ran on tap", settingsClicked)
            assertFalse("menu dismisses on action", open.value)
        } finally {
            Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, previousScale)
        }
    }

    @Test
    fun sheetSpringsOpenFadesTheScrimAndClosesFaster() {
        rule.mainClock.autoAdvance = false
        var dismissed = false
        lateinit var state: V2SheetState
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                state = rememberV2SheetState()
                V2BottomSheet(onDismiss = { dismissed = true }, state = state) {
                    Box(Modifier.size(200.dp, 120.dp))
                }
            }
        }
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeBy(80)
        val opening = state.visibleFraction
        assertTrue("sheet springs up from below, was $opening", opening > 0f && opening < 1f)
        assertTrue("scrim fades in, was ${state.scrimFraction}", state.scrimFraction > 0f)
        rule.mainClock.advanceTimeBy(900)
        assertEquals(1f, state.visibleFraction, 0.001f)
        assertEquals(1f, state.scrimFraction, 0.001f)

        state.requestClose()
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeBy(100)
        assertFalse(dismissed)
        assertTrue("sheet is still leaving mid-close, was ${state.visibleFraction}", state.visibleFraction > 0f && state.visibleFraction < 1f)
        val scrimAt100 = state.scrimFraction
        assertTrue("scrim fades out faster than the sheet, was $scrimAt100", scrimAt100 < 0.2f)
        rule.mainClock.advanceTimeBy(260)
        assertTrue(dismissed)
        assertEquals(0f, state.visibleFraction, 0.001f)
        assertEquals(0f, state.scrimFraction, 0.001f)
    }
}
