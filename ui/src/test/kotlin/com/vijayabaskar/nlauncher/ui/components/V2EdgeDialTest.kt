package com.vijayabaskar.nlauncher.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.ThemeSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class V2EdgeDialTest {
    @get:Rule
    val rule = createComposeRule()

    private val state = V2EdgeDialState()
    private val picked = mutableListOf<Char>()
    private var letters by mutableStateOf(('A'..'Z').toList())
    private var ticks = 0
    private var stops = 0
    private var taps = 0
    private var compositions = 0

    /** The dial's own, in a list 600 px tall: 26 letters over 544 px, centred. */
    private val slot = 544f / 25f

    private fun yOf(letter: Char): Float = 28f + (letter - 'A') * slot

    @Before
    fun show() {
        rule.mainClock.autoAdvance = false
        val haptic = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                when (hapticFeedbackType) {
                    V2HapticType.Tick.platformType -> ticks++
                    V2HapticType.Threshold.platformType -> stops++
                }
            }
        }
        rule.setContent {
            NLauncherTheme(ThemeSpec(mode = ThemeMode.Dark)) {
                CompositionLocalProvider(LocalHapticFeedback provides haptic) {
                    V2EdgeDial(
                        letters = letters,
                        letterDescription = { letter -> "Jump to $letter" },
                        onSelect = { index -> picked += letters[index] },
                        modifier = Modifier.size(400.dp, 600.dp).testTag("dial"),
                        state = state,
                    ) {
                        compositions++
                        Box(Modifier.fillMaxSize().clickable { taps++ })
                    }
                }
            }
        }
        rule.mainClock.advanceTimeBy(100)
    }

    private val dial get() = rule.onNodeWithTag("dial")

    private fun drag(from: Offset, by: Offset, steps: Int = 10) {
        dial.performTouchInput { down(from) }
        repeat(steps) {
            dial.performTouchInput { moveBy(by / steps.toFloat()) }
            rule.mainClock.advanceTimeByFrame()
        }
    }

    /** Rests a finger beside [letter] until the dial is out. */
    private fun holdAt(letter: Char) {
        dial.performTouchInput { down(Offset(395f, yOf(letter))) }
        rule.mainClock.advanceTimeBy(150)
    }

    @Test
    fun aRestingFingerBringsItOutOnTheLetterBesideIt() {
        assertFalse(state.isShown)
        holdAt('M')
        assertTrue(state.isShown)
        assertEquals('M', state.letter)
        assertEquals("the list goes there at once", listOf('M'), picked)
        assertEquals("coming out is not a step", 0, ticks + stops)
    }

    @Test
    fun itGrowsOutOfTheEdgeAndDrawsBackIn() {
        dial.performTouchInput { down(Offset(395f, yOf('M'))) }
        while (!state.isShown) rule.mainClock.advanceTimeByFrame()
        repeat(3) { rule.mainClock.advanceTimeByFrame() }
        assertTrue("growing, was ${state.fraction}", state.fraction in 0.01f..0.99f)
        rule.mainClock.advanceTimeBy(600)
        assertEquals(1f, state.fraction, 0.001f)
        dial.performTouchInput { up() }
        while (state.isShown) rule.mainClock.advanceTimeByFrame()
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
        assertTrue("drawing back, was ${state.fraction}", state.fraction in 0.01f..0.99f)
        assertEquals("still reading its letter", 'M', state.letter)
        rule.mainClock.advanceTimeBy(300)
        assertEquals(0f, state.fraction, 0f)
        assertNull(state.letter)
    }

    @Test
    fun fingerDownIsAlwaysALaterLetterAndEachOneTicks() {
        drag(from = Offset(395f, yOf('C')), by = Offset(0f, slot * 5), steps = 50)
        assertEquals('H', state.letter)
        assertEquals("$picked", ('C'..'H').toList(), picked)
        assertEquals(5, ticks)
        repeat(50) {
            dial.performTouchInput { moveBy(Offset(0f, -slot / 10)) }
            rule.mainClock.advanceTimeByFrame()
        }
        assertEquals("the same height is the same letter again", 'C', state.letter)
    }

    @Test
    fun itStopsAtBothEndsWithALittleGiveAndNeverComesRound() {
        drag(from = Offset(395f, yOf('C')), by = Offset(0f, -yOf('C')), steps = 40)
        assertEquals('A', state.letter)
        assertEquals("pushed as far as it gives", -0.5f, state.position, 0.001f)
        assertEquals("the end is felt once, and firmer", 1, stops)
        assertEquals(1, ticks)
        dial.performTouchInput { up() }
        rule.mainClock.advanceTimeBy(400)
        assertEquals("then springs back onto A", 0f, state.position, 0.02f)
        assertEquals(listOf('C', 'B', 'A'), picked)

        holdAt('Y')
        dial.performTouchInput { moveTo(Offset(395f, 599f)) }
        rule.mainClock.advanceTimeByFrame()
        assertEquals('Z', state.letter)
        assertEquals(2, stops)
    }

    @Test
    fun letGoItSettlesOnTheNearestLetterThenGoes() {
        holdAt('K')
        dial.performTouchInput { moveTo(Offset(395f, yOf('K') + slot * 0.3f)) }
        rule.mainClock.advanceTimeByFrame()
        assertEquals(10.3f, state.position, 0.01f)
        dial.performTouchInput { up() }
        rule.mainClock.advanceTimeBy(400)
        assertEquals(10f, state.position, 0.02f)
        assertTrue("it waits for a second go", state.isShown)
        rule.mainClock.advanceTimeBy(1_000)
        assertFalse(state.isShown)
        assertEquals(listOf('K'), picked)
    }

    @Test
    fun aSecondFingerBeforeItGoesCarriesOnWithIt() {
        holdAt('K')
        dial.performTouchInput { up() }
        rule.mainClock.advanceTimeBy(400)
        // Further in than the edge: the dial's own lines reach there while it is out.
        dial.performTouchInput { down(Offset(330f, yOf('P'))) }
        rule.mainClock.advanceTimeBy(1_500)
        assertTrue("it stays while the finger does", state.isShown)
        assertEquals('P', state.letter)
        assertEquals(0, taps)
    }

    @Test
    fun aTapAtTheEdgeStillReachesTheList() {
        dial.performTouchInput { down(Offset(395f, 300f)); up() }
        rule.mainClock.advanceTimeBy(50)
        assertFalse(state.isShown)
        assertEquals(1, taps)
    }

    @Test
    fun aSidewaysDragIsLeftForBack() {
        drag(from = Offset(399f, 300f), by = Offset(-120f, 10f))
        assertFalse(state.isShown)
    }

    @Test
    fun aDragElsewhereIsTheLists() {
        drag(from = Offset(300f, 300f), by = Offset(0f, -100f))
        assertFalse(state.isShown)
    }

    @Test
    fun anotherListUnderTheFingerPutsItAway() {
        holdAt('M')
        letters = listOf('B', 'C')
        rule.mainClock.advanceTimeBy(50)
        dial.performTouchInput { moveBy(Offset(0f, 40f)) }
        rule.mainClock.advanceTimeBy(50)
        assertFalse(state.isShown)
        assertEquals(listOf('M'), picked)
        dial.performTouchInput { up() }
        rule.mainClock.advanceTimeBy(50)
        assertEquals(0f, state.fraction, 0f)
    }

    @Test
    fun draggingRecomposesNothing() {
        val before = compositions
        drag(from = Offset(395f, 300f), by = Offset(0f, -120f), steps = 40)
        assertTrue(picked.isNotEmpty())
        assertEquals(before, compositions)
    }

    @Test
    fun everyLetterIsAButtonWhereTheDialHasItWhileItIsHidden() {
        val button = rule.onNodeWithContentDescription("Jump to S")
        assertEquals(yOf('S'), button.fetchSemanticsNode().boundsInRoot.center.y, slot / 4)
        button.performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf('S'), picked)
        assertFalse("a screen reader's jump needs no dial", state.isShown)
    }
}
