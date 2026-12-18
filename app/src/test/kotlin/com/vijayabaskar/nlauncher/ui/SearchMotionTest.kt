package com.vijayabaskar.nlauncher.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.settings.AllAppsLayout
import com.vijayabaskar.nlauncher.settings.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.settingsearch.LauncherSettingsSection
import com.vijayabaskar.nlauncher.settingsearch.SettingCategory
import com.vijayabaskar.nlauncher.settingsearch.SettingDestination
import com.vijayabaskar.nlauncher.settingsearch.SettingTarget
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.components.V2AZRail
import com.vijayabaskar.nlauncher.ui.components.V2AZRailState
import com.vijayabaskar.nlauncher.ui.components.V2BottomSheet
import com.vijayabaskar.nlauncher.ui.components.V2SheetState
import com.vijayabaskar.nlauncher.ui.components.rememberV2SheetState
import com.vijayabaskar.nlauncher.ui.components.V2EnterOnce
import com.vijayabaskar.nlauncher.ui.components.V2HighlightState
import com.vijayabaskar.nlauncher.ui.components.V2OverflowAction
import com.vijayabaskar.nlauncher.ui.components.V2OverflowMenuOverlay
import com.vijayabaskar.nlauncher.ui.components.V2PlacementState
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.v2AnimatePlacement
import com.vijayabaskar.nlauncher.ui.components.rememberV2AZRailState
import com.vijayabaskar.nlauncher.ui.components.rememberV2HighlightState
import com.vijayabaskar.nlauncher.ui.components.v2HighlightPlate
import androidx.compose.runtime.mutableStateListOf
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
    fun railBubblePopsInFollowsTheFingerSwapsLettersAndFadesOutFaster() {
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
        // First letter change ticks the haptic and starts the bubble pop.
        assertTrue(haptic.seen.contains(HapticFeedbackType.SegmentTick))
        val downY = state.bubbleCenterY
        assertTrue("bubble starts at finger y, was $downY", downY in 0f..20f)

        rule.mainClock.advanceTimeBy(60)
        val enterFraction = state.bubbleFraction
        assertTrue("bubble fades in partway, was $enterFraction", enterFraction > 0f && enterFraction < 1f)
        rule.mainClock.advanceTimeBy(500)
        assertEquals(1f, state.bubbleFraction, 0.001f)
        assertEquals(1f, state.bubbleScaleValue, 0.06f)
        assertEquals('A', state.displayedLetter)

        // Drag to B: follows the finger 1:1 and swaps the bubble letter with a crossfade/slide.
        rule.onNodeWithContentDescription("Jump to A").performTouchInput { moveTo(Offset(center.x, center.y + 14f)) }
        assertEquals("bubble centre tracks finger", 20.5f, state.bubbleCenterY, 1.5f)
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeBy(40)
        assertTrue("letter swap is mid-flight, was ${state.swapFraction}", state.swapFraction in 0.01f..0.99f)
        assertEquals('B', state.displayedLetter)
        assertEquals('A', state.previousLetter)
        assertTrue("second letter ticked", haptic.seen.count { it == HapticFeedbackType.SegmentTick } >= 2)
        rule.mainClock.advanceTimeBy(200)
        assertEquals(1f, state.swapFraction, 0.001f)

        // Release: the bubble fades out faster than it came in.
        rule.onNodeWithContentDescription("Jump to A").performTouchInput { up() }
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeBy(60)
        val afterExit = state.bubbleFraction
        assertTrue("bubble has mostly faded, was $afterExit", afterExit < 0.4f)
        assertTrue(
            "exit moves more than enter did at the same time (enter=$enterFraction, after=$afterExit)",
            1f - afterExit > enterFraction,
        )
        rule.mainClock.advanceTimeBy(200)
        assertEquals(0f, state.bubbleFraction, 0.001f)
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
    fun highlightPlateMovesBetweenRowsAndRetargetsMidFlight() {
        rule.mainClock.autoAdvance = false
        val first = Rect(0f, 0f, 200f, 56f)
        val second = Rect(0f, 64f, 200f, 120f)
        val target = mutableStateOf(first)
        lateinit var state: V2HighlightState
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                state = rememberV2HighlightState()
                LaunchedEffect(target.value) {
                    state.show(target.value, animate = true)
                }
                Box(Modifier.size(200.dp, 140.dp).v2HighlightPlate(state))
            }
        }
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeBy(300)
        assertEquals(first, state.bounds)
        assertEquals(1f, state.alphaValue, 0.001f)

        target.value = second
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(80)
        val midTop = state.bounds.top
        assertTrue("plate moves from row 1 toward row 2, was $midTop", midTop > first.top && midTop < second.top)
        assertEquals(200f, state.bounds.width, 0.5f)

        // Target changes mid-flight: the plate continues from where it is, never jumps.
        target.value = first
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(16)
        val peak = maxOf(midTop, state.bounds.top)
        rule.mainClock.advanceTimeBy(48)
        val retargetedTop = state.bounds.top
        assertTrue("retarget must turn back from $peak, was $retargetedTop", retargetedTop < peak)
        assertTrue("retarget must not jump to the target, was $retargetedTop", retargetedTop > first.top)
        rule.mainClock.advanceTimeBy(600)
        assertEquals(first, state.bounds)

        target.value = second
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(600)
        assertEquals(second, state.bounds)
    }

    private fun setting(id: String, title: String) = SettingResult(
        SettingDestination(
            id = "setting:$id",
            title = title,
            keywords = emptyList(),
            target = SettingTarget.Launcher(LauncherSettingsSection.Search),
            category = SettingCategory.System,
        ),
    )

    @Test
    fun allAppsListEntersOncePerOpenWithCappedStaggerAndNotPerRecomposition() {
        rule.mainClock.autoAdvance = false
        val enter = V2EnterOnce()
        val apps = listOf(
            setting("alpha", "Alpha"),
            setting("bravo", "Bravo"),
            setting("charlie", "Charlie"),
            setting("delta", "Delta"),
            setting("echo", "Echo"),
            setting("foxtrot", "Foxtrot"),
            setting("golf", "Golf"),
            setting("hotel", "Hotel"),
        )
        val icons = RowIcons(cached = { _, _ -> null }, lastShown = { null }, load = { _, _ -> null })
        val tick = mutableStateOf(0)
        rule.setContent {
            tick.value
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                AllAppsScreenV2(
                    apps = apps,
                    tags = emptyList(),
                    appTags = emptyMap(),
                    icons = icons,
                    iconStyleKey = 0,
                    badgeCount = { 0 },
                    onLaunch = {},
                    onShowActions = {},
                    onEditTags = {},
                    layout = AllAppsLayout.List,
                    enter = enter,
                )
            }
        }
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeBy(60)
        val firstFraction = enter.fractionOf("setting:alpha")
        assertTrue("first row entered partway, was $firstFraction", firstFraction > 0f && firstFraction < 1f)
        assertEquals("items past the stagger cap wait", 0f, enter.fractionOf("setting:delta"), 0.0001f)

        rule.mainClock.advanceTimeBy((V2Motion.listEnterMs + V2Motion.listStaggerDelayMs(V2Motion.listStaggerCap) + 200).toLong())
        apps.forEach { app ->
            assertEquals("${app.id} settled in", 1f, enter.fractionOf(app.id), 0.001f)
        }

        // A parent recomposition must not replay the entrance.
        tick.value++
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeBy(16)
        apps.forEach { app ->
            assertEquals("${app.id} stays settled across recomposition", 1f, enter.fractionOf(app.id), 0.001f)
        }
        assertFalse(enter.fractionOf("setting:alpha") < 1f)
    }

    @Test
    fun rerankedRowsSlideFromTheirOldPositionAndRetargetMidFlight() {
        rule.mainClock.autoAdvance = false
        val state = V2PlacementState()
        val order = mutableStateListOf("a", "b")
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                Column {
                    order.forEach { id ->
                        Box(
                            Modifier
                                .size(width = 100.dp, height = 40.dp)
                                .v2AnimatePlacement(id, state),
                        )
                    }
                }
            }
        }
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeByFrame()
        assertEquals(0f, state.shiftOf("a"), 0.001f)

        rule.runOnIdle { order.reverse() }
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeByFrame()
        val start = state.shiftOf("a")
        assertTrue("a starts translated from its old top position, was $start", start < -30f && start <= 0f)

        rule.mainClock.advanceTimeBy(80)
        val mid = state.shiftOf("a")
        assertTrue("a is still sliding toward its new slot, was $mid (start $start)", mid > start && mid < 0f)

        // Re-rank back mid-flight: the shift continues from the current visual position.
        rule.runOnIdle { order.reverse() }
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeByFrame()
        val afterRetarget = state.shiftOf("a")
        assertTrue(
            "retarget must start from the current offset, was $afterRetarget (mid $mid)",
            afterRetarget > 20f && afterRetarget < 60f,
        )
        rule.mainClock.advanceTimeBy(1200)
        assertEquals(0f, state.shiftOf("a"), 0.01f)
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
    fun typingThenClearingDoesNotReplayTheFirstOpenStagger() {
        rule.mainClock.autoAdvance = false
        val query = mutableStateOf("")
        val enter = V2EnterOnce()
        val apps = listOf(
            setting("alpha", "Alpha"),
            setting("bravo", "Bravo"),
            setting("charlie", "Charlie"),
        )
        val icons = RowIcons(cached = { _, _ -> null }, lastShown = { null }, load = { _, _ -> null })
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                LauncherScreen(
                    query = query.value,
                    sections = listOf(ResultSection(ResultSectionKind.Applications, apps)),
                    onQueryChange = { query.value = it },
                    onLaunch = {},
                    icons = icons,
                    iconStyleKey = 0,
                    onOpenSettings = {},
                    onShowActions = {},
                    onClose = {},
                    enter = enter,
                )
            }
        }
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeBy(1000)
        assertEquals(1f, enter.fractionOf("Applications-setting:alpha"), 0.001f)

        query.value = "a"
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeByFrame()
        query.value = ""
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeBy(16)
        assertEquals(
            "clearing the query keeps settled rows instead of replaying the stagger",
            1f,
            enter.fractionOf("Applications-setting:alpha"),
            0.001f,
        )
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
