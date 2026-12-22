package com.vijayabaskar.nlauncher.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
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

/** The slider is [SliderWidth] px wide with 13 dots, so a dot's cell is 10 px. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class V2DotSliderTest {
    @get:Rule
    val rule = createComposeRule()

    private val value = mutableFloatStateOf(0.5f)
    private val changes = mutableListOf<Float>()
    private val finished = mutableListOf<Float>()
    private val haptics = mutableListOf<HapticFeedbackType>()
    private val scroll = ScrollState(0)

    @Composable
    private fun Themed(content: @Composable () -> Unit) {
        val recorder = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                haptics += hapticFeedbackType
            }
        }
        NLauncherTheme(ThemeSpec(mode = ThemeMode.Dark)) {
            CompositionLocalProvider(LocalHapticFeedback provides recorder, content = content)
        }
    }

    private fun showInAScrollingPage() {
        rule.setContent {
            Themed {
                Column(Modifier.size(200.dp, 300.dp).testTag("page").verticalScroll(scroll)) {
                    Box(Modifier.height(100.dp))
                    V2DotSlider(
                        value = value.floatValue,
                        onValueChange = { next ->
                            changes += next
                            value.floatValue = next
                        },
                        onValueChangeFinished = { next -> finished += next },
                        modifier = Modifier.width(SliderWidth.dp).testTag("slider"),
                    )
                    Box(Modifier.height(1000.dp))
                }
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun aVerticalDragThatStartsOnTheSliderScrollsThePageAndChangesNothing() {
        showInAScrollingPage()

        rule.onNodeWithTag("slider").performTouchInput {
            down(Offset(20f, centerY))
            repeat(10) { moveBy(Offset(1f, -12f)) }
            up()
        }
        rule.waitForIdle()

        assertTrue("the page scrolls, was ${scroll.value}", scroll.value > 50)
        assertEquals("the setting is left alone", emptyList<Float>(), changes)
        assertEquals("and nothing is saved", emptyList<Float>(), finished)
        assertEquals(emptyList<HapticFeedbackType>(), haptics)
    }

    @Test
    fun aTouchDownReportsNothingAndATapSetsTheValueOnUp() {
        showInAScrollingPage()

        rule.onNodeWithTag("slider").performTouchInput { down(Offset(104f, centerY)) }
        rule.waitForIdle()
        assertEquals(emptyList<Float>(), changes)

        rule.onNodeWithTag("slider").performTouchInput { up() }
        rule.waitForIdle()
        assertEquals(listOf(0.8f), changes)
        assertEquals(listOf(0.8f), finished)
        assertEquals("one tick for the step", listOf(V2HapticType.Tick.platformType), haptics)
    }

    @Test
    fun aHorizontalDragFollowsTheFingerThatWentDown() {
        showInAScrollingPage()

        rule.onNodeWithTag("slider").performTouchInput {
            down(0, Offset(20f, centerY))
            moveTo(0, Offset(60f, centerY))
            down(1, Offset(120f, centerY))
            moveTo(1, Offset(125f, centerY))
            moveTo(0, Offset(91f, centerY))
            up(0)
            up(1)
        }
        rule.waitForIdle()

        assertEquals(0.7f, changes.last(), 0.001f)
        assertTrue("the second finger never sets the value: $changes", changes.none { it > 0.75f })
        assertEquals("one save, where the first finger lifted", listOf(0.7f), finished)
        assertEquals("the page stays put", 0, scroll.value)
    }

    private companion object {
        const val SliderWidth = 130
    }
}
