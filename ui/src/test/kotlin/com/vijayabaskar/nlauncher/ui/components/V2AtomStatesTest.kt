package com.vijayabaskar.nlauncher.ui.components

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertRangeInfoEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.ThemeSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** What the atoms say and do in each state. Native graphics, since label widths need real text. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class V2AtomStatesTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val haptics = mutableListOf<HapticFeedbackType>()
    private var taps = 0

    private fun show(content: @Composable () -> Unit) {
        val recorder = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                haptics += hapticFeedbackType
            }
        }
        rule.setContent {
            NLauncherTheme(ThemeSpec(mode = ThemeMode.Dark)) {
                CompositionLocalProvider(LocalHapticFeedback provides recorder, content = content)
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun aDisabledButtonSaysSoAndIgnoresATap() {
        show { V2ActionButton("Save", onClick = { taps++ }, enabled = false) }

        rule.onNodeWithText("Save").assertIsNotEnabled().performTouchInput { down(center); up() }
        rule.waitForIdle()
        assertEquals(0, taps)
    }

    @Test
    fun aDisabledChipSaysSoAndIgnoresATap() {
        show { V2Chip("Apps", onClick = { taps++ }, onRemove = { taps++ }, enabled = false) }

        rule.onNodeWithText("Apps").assertIsNotEnabled().performTouchInput { down(center); up() }
        rule.onNodeWithContentDescription("Remove Apps").assertIsNotEnabled()
        rule.waitForIdle()
        assertEquals(0, taps)
    }

    @Test
    fun aDisabledSwitchSaysSoAndStaysAsItIs() {
        show { V2Switch(checked = true, onCheckedChange = { taps++ }, enabled = false, modifier = Modifier.testTag("switch")) }

        rule.onNodeWithTag("switch").assertIsNotEnabled().performTouchInput { down(center); up() }
        rule.waitForIdle()
        assertEquals(0, taps)
        assertEquals(emptyList<HapticFeedbackType>(), haptics)
    }

    @Test
    fun aDisabledSliderSaysSoAndWhereItStandsAndIgnoresADrag() {
        show {
            V2DotSlider(0.5f, Modifier.width(130.dp).testTag("slider"), onValueChange = { taps++ }, enabled = false)
        }

        rule.onNodeWithTag("slider")
            .assertIsNotEnabled()
            .assertRangeInfoEquals(ProgressBarRangeInfo(0.5f, 0f..1f))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.SetProgress))
            .performTouchInput { swipeRight() }
        rule.waitForIdle()
        assertEquals(0, taps)
    }

    @Test
    fun aDisabledIconButtonSaysSoAndIgnoresATap() {
        show { V2IconButton(V2Glyphs.Plus, "Wider", onClick = { taps++ }, enabled = false) }

        rule.onNodeWithContentDescription("Wider").assertIsNotEnabled().performTouchInput { down(center); up() }
        rule.waitForIdle()
        assertEquals(0, taps)
    }

    @Test
    fun aButtonThatDisablesItselfOnTapIsDrawnAtRestAgain() {
        rule.mainClock.autoAdvance = false
        val enabled = mutableStateOf(true)
        lateinit var state: V2PressState
        rule.setContent {
            state = rememberV2PressState()
            Box(Modifier.size(100.dp).testTag("save").v2PressScale(state, enabled = enabled.value))
        }
        rule.mainClock.advanceTimeByFrame()
        rule.onNodeWithTag("save").performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(200)
        assertEquals(1f, state.fraction, 0.001f)

        rule.onNodeWithTag("save").performTouchInput { up() }
        rule.runOnUiThread { enabled.value = false }
        rule.mainClock.advanceTimeBy(1000)
        assertEquals(0f, state.fraction, 0.001f)
    }

    @Test
    fun aSwitchPlaysItsHapticForAFingerAndNotForAChangeFromOutside() {
        val checked = mutableStateOf(false)
        show {
            V2Switch(checked = checked.value, onCheckedChange = { checked.value = it }, modifier = Modifier.testTag("switch"))
        }
        checked.value = true
        rule.waitForIdle()
        checked.value = false
        rule.waitForIdle()
        assertEquals("nobody touched it", emptyList<HapticFeedbackType>(), haptics)

        rule.onNodeWithTag("switch").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("switch").performClick()
        rule.waitForIdle()
        assertEquals(listOf(HapticFeedbackType.ToggleOn, HapticFeedbackType.ToggleOff), haptics)
    }

    @Test
    fun aSwitchIsAFullTargetAloneAndOnlyItsTrackInARow() {
        show {
            Row {
                V2Switch(checked = false, onCheckedChange = {}, modifier = Modifier.testTag("alone"))
                V2Switch(checked = false, onCheckedChange = null, modifier = Modifier.testTag("in row"))
            }
        }
        rule.onNodeWithTag("alone").assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        val inRow = rule.onNodeWithTag("in row", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertEquals(40f, (inRow.right - inRow.left).value, 0.5f)
    }

    @Test
    fun aChipKeepsItsWidthWhenItIsSelected() {
        val selected = mutableStateOf(false)
        show {
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                V2Chip("Shortcuts and settings", selected = selected.value, onClick = {}, modifier = Modifier.testTag("chip"))
                Box(Modifier.size(10.dp).testTag("neighbour"))
            }
        }
        val before = rule.onNodeWithTag("neighbour").getUnclippedBoundsInRoot().left
        assertTrue("the label has a real width", before > 100.dp)
        selected.value = true
        rule.waitForIdle()
        assertEquals(before, rule.onNodeWithTag("neighbour").getUnclippedBoundsInRoot().left)
    }

    @Test
    fun aRemovableChipHasTwoTargetsWithTheirOwnNames() {
        var removed = 0
        show { V2Chip("Work", onClick = { taps++ }, onRemove = { removed++ }) }

        val remove = rule.onNodeWithContentDescription("Remove Work")
        remove.assertHasClickAction().assertWidthIsEqualTo(48.dp).assertHeightIsAtLeast(48.dp)
        remove.performClick()
        rule.waitForIdle()
        assertEquals(1, removed)
        assertEquals("the X does not also pick the chip", 0, taps)

        rule.onNodeWithText("Work").performTouchInput { down(androidx.compose.ui.geometry.Offset(12f, centerY)); up() }
        rule.waitForIdle()
        assertEquals(1, taps)
        assertEquals(1, removed)
    }

    @Test
    fun anIconButtonIsA48DpTargetWhateverItsPlate() {
        show { V2IconButton(V2Glyphs.Play, "Play", onClick = { taps++ }, plate = V2IconPlate.Inverse, plateSize = 36.dp) }

        val button = rule.onNodeWithContentDescription("Play")
        button.assertIsEnabled().assertWidthIsEqualTo(48.dp).assertHeightIsAtLeast(48.dp).performClick()
        rule.waitForIdle()
        assertEquals(1, taps)
    }
}
