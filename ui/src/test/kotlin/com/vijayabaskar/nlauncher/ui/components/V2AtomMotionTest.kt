package com.vijayabaskar.nlauncher.ui.components

import android.provider.Settings
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.ThemeSpec
import com.vijayabaskar.nlauncher.theme.V2Motion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** The atoms' own motion, stepped by hand: midway, interrupted, and with animations disabled. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class V2AtomMotionTest {
    @get:Rule
    val rule = createComposeRule()

    // --- The slider's swell ---------------------------------------------------------------------

    private val value = mutableFloatStateOf(0.1f)
    private lateinit var slider: V2DotSliderState

    /** 130 px wide with 13 dots, so a dot's cell is 10 px and dot 7's centre is at 75. */
    private fun showSlider(onValue: (Float) -> Unit = { value.floatValue = it }) {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            NLauncherTheme(ThemeSpec(mode = ThemeMode.Dark)) {
                slider = rememberV2DotSliderState(value.floatValue)
                V2DotSlider(
                    value = value.floatValue,
                    onValueChange = onValue,
                    state = slider,
                    modifier = Modifier.width(130.dp).testTag("slider"),
                )
            }
        }
        rule.mainClock.advanceTimeByFrame()
    }

    private fun drag(vararg xs: Float) = rule.onNodeWithTag("slider").performTouchInput {
        xs.forEach { x -> moveTo(Offset(x, centerY)) }
    }

    @Test
    fun theSwellIsLargestUnderTheFingerAndNeighboursNeverTouch() {
        assertEquals(V2Motion.sliderHeldScale, sliderDotSwell(0f, held = 1f), 0.001f)
        assertEquals(V2Motion.sliderNeighbourScale, sliderDotSwell(1f, held = 1f), 0.001f)
        assertEquals(1f, sliderDotSwell(2f, held = 1f), 0.001f)
        assertEquals("at rest nothing swells", 1f, sliderDotSwell(0f, held = 0f), 0.001f)
        for (step in 0..10) {
            val toOne = step / 10f
            // A dot's diameter is 0.7 of its cell, so two radii of 0.35 must stay inside one.
            val reach = 0.35f * (sliderDotSwell(toOne, 1f) + sliderDotSwell(1f - toOne, 1f))
            assertTrue("dots touch at $toOne: $reach", reach < 1f)
        }
    }

    @Test
    fun theDotUnderTheFingerSwellsAndSettlesBack() {
        showSlider()
        rule.onNodeWithTag("slider").performTouchInput { down(Offset(20f, centerY)) }
        rule.mainClock.advanceTimeBy(200)
        assertEquals("a finger that has not moved does not swell it", 0f, slider.held, 0.001f)

        drag(50f, 75f)
        settleState()
        val midway = slider.held
        assertTrue("partway swollen, was $midway", midway > 0f && midway < 1f)
        assertTrue(slider.dotScale(7, 13) > slider.dotScale(6, 13))
        assertEquals("lit exactly to the finger, without a tween", 75f / 130f, slider.shown, 0.001f)

        rule.mainClock.advanceTimeBy(200)
        assertEquals(V2Motion.sliderHeldScale, slider.dotScale(7, 13), 0.001f)
        assertEquals(V2Motion.sliderNeighbourScale, slider.dotScale(6, 13), 0.001f)

        rule.onNodeWithTag("slider").performTouchInput { up() }
        settleState()
        rule.mainClock.advanceTimeBy(1000)
        assertEquals(1f, slider.dotScale(7, 13), 0.001f)
    }

    @Test
    fun aSecondDragCatchesTheSwellOnItsWayBack() {
        showSlider()
        rule.onNodeWithTag("slider").performTouchInput { down(Offset(20f, centerY)) }
        drag(50f, 75f)
        settleState()
        rule.mainClock.advanceTimeBy(300)
        rule.onNodeWithTag("slider").performTouchInput { up() }
        settleState()
        val leaving = slider.held
        assertTrue("on its way back, was $leaving", leaving > 0f && leaving < 1f)

        rule.onNodeWithTag("slider").performTouchInput { down(Offset(75f, centerY)) }
        drag(100f)
        settleState()
        assertTrue("carries on from $leaving, was ${slider.held}", slider.held > 0f && slider.held < 1f)
        rule.mainClock.advanceTimeBy(300)
        assertEquals(1f, slider.held, 0.001f)
    }

    @Test
    fun aTapTweensTheDotsAndNeverSwells() {
        showSlider()
        rule.onNodeWithTag("slider").performTouchInput { down(Offset(117f, centerY)); up() }
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeBy(32)
        assertTrue("partway to the tap, was ${slider.shown}", slider.shown > 0.1f && slider.shown < 0.9f)
        assertEquals(0f, slider.held, 0.001f)
        rule.mainClock.advanceTimeBy(300)
        assertEquals(0.9f, slider.shown, 0.001f)
    }

    @Test
    fun aCallerThatRoundsTheValueDoesNotPullTheDotsOffTheFinger() {
        showSlider(onValue = { next -> value.floatValue = if (next < 0.5f) 0f else 1f })
        rule.onNodeWithTag("slider").performTouchInput { down(Offset(20f, centerY)) }
        drag(50f, 78f)
        settleState()
        rule.mainClock.advanceTimeBy(400)
        assertEquals(0.6f, slider.shown, 0.001f)
        rule.onNodeWithTag("slider").performTouchInput { up() }
        settleState()
        rule.mainClock.advanceTimeBy(400)
        assertEquals("and settles on the value it was given", 1f, slider.shown, 0.001f)
    }

    @Test
    fun theSliderNeitherSwellsNorTweensWithAnimationsDisabled() = withReducedMotion {
        showSlider()
        rule.onNodeWithTag("slider").performTouchInput { down(Offset(20f, centerY)) }
        drag(50f, 75f)
        settleState()
        rule.mainClock.advanceTimeBy(200)
        assertTrue(slider.isDragging)
        assertEquals(1f, slider.dotScale(7, 13), 0.001f)
        assertEquals(75f / 130f, slider.shown, 0.001f)
        rule.onNodeWithTag("slider").performTouchInput { up() }

        value.floatValue = 1f
        settleState()
        assertEquals("a change from outside lands in one step", 1f, slider.shown, 0.001f)
    }

    // --- The icon button's glyph ----------------------------------------------------------------

    private val glyph = mutableStateOf<ImageVector>(V2Glyphs.Play)
    private lateinit var swap: V2GlyphSwapState

    private fun showGlyph() {
        rule.mainClock.autoAdvance = false
        swap = V2GlyphSwapState(glyph.value)
        rule.setContent {
            NLauncherTheme(ThemeSpec(mode = ThemeMode.Dark)) {
                V2SwappingGlyph(glyph = glyph.value, size = 20.dp, tint = { Color.White }, state = swap)
            }
        }
        rule.mainClock.advanceTimeByFrame()
    }

    private fun want(next: ImageVector) {
        glyph.value = next
        settleState()
    }

    /**
     * Applies a state change made by the test or a finger, then runs three frames: one recomposes,
     * the next is where an animation starts, and the third is the first that shows it moving.
     */
    private fun settleState() {
        Snapshot.sendApplyNotifications()
        repeat(3) { rule.mainClock.advanceTimeByFrame() }
    }

    @Test
    fun theOldGlyphLeavesBeforeTheNewOneGrowsIn() {
        showGlyph()
        assertEquals("a button appears with its glyph in place", 1f, swap.presence, 0.001f)

        want(V2Glyphs.Check)
        rule.mainClock.advanceTimeBy(16)
        assertSame(V2Glyphs.Play, swap.shown)
        assertTrue("the old one is leaving, was ${swap.presence}", swap.presence < 1f)

        rule.mainClock.advanceTimeBy(V2Motion.glyphSwapOutMs.toLong())
        assertSame(V2Glyphs.Check, swap.shown)
        assertTrue("the new one is coming in, was ${swap.presence}", swap.presence < 1f)
        assertTrue(swap.scale >= V2Motion.glyphSwapScale && swap.scale < 1f)

        rule.mainClock.advanceTimeBy(200)
        assertEquals(1f, swap.presence, 0.001f)
        assertEquals(1f, swap.scale, 0.001f)
    }

    @Test
    fun aChangeStraightBackBringsTheSameGlyphBackFromWhereItIs() {
        showGlyph()
        want(V2Glyphs.Check)
        val leaving = swap.presence
        assertTrue("on its way out, was $leaving", leaving > 0f && leaving < 1f)

        want(V2Glyphs.Play)
        assertSame(V2Glyphs.Play, swap.shown)
        assertTrue("never jumps to gone, was ${swap.presence}", swap.presence > 0f)
        rule.mainClock.advanceTimeBy(200)
        assertSame(V2Glyphs.Play, swap.shown)
        assertEquals(1f, swap.presence, 0.001f)
    }

    @Test
    fun theGlyphChangesInOneStepWithAnimationsDisabled() = withReducedMotion {
        showGlyph()
        want(V2Glyphs.Check)
        assertSame(V2Glyphs.Check, swap.shown)
        assertEquals(1f, swap.presence, 0.001f)
    }

    // --- The message pill and its check ---------------------------------------------------------

    private lateinit var check: V2DotCheckState

    private fun showCheck() {
        rule.mainClock.autoAdvance = false
        check = V2DotCheckState()
        rule.setContent { NLauncherTheme(ThemeSpec(mode = ThemeMode.Dark)) { V2DotCheck(state = check) } }
        rule.mainClock.advanceTimeByFrame()
    }

    @Test
    fun theCheckLightsDotByDotAfterThePillArrives() {
        showCheck()
        rule.mainClock.advanceTimeBy(V2Motion.dotCheckDelayMs - 16L)
        assertEquals("it waits for the pill", 0f, check.lit(0), 0.001f)

        rule.mainClock.advanceTimeBy(80)
        assertTrue("a pen's order: ${(0..6).map(check::lit)}", check.lit(0) > check.lit(3) && check.lit(3) > check.lit(6))

        rule.mainClock.advanceTimeBy(200)
        for (dot in 0..6) assertEquals(1f, check.lit(dot), 0.001f)
    }

    @Test
    fun theCheckIsDrawnWholeWithAnimationsDisabled() = withReducedMotion {
        showCheck()
        for (dot in 0..6) assertEquals(1f, check.lit(dot), 0.001f)
    }

    private val message = mutableStateOf<String?>("Removed Chrome")
    private var undone = 0

    private fun showPill() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            NLauncherTheme(ThemeSpec(mode = ThemeMode.Dark)) {
                Box {
                    V2MessagePill(message = message.value, actionLabel = "Undo", onAction = { undone++ }, success = true)
                }
            }
        }
        rule.mainClock.advanceTimeByFrame()
    }

    @Test
    fun thePillIsSpokenAndItsActionIsAButton() {
        showPill()
        rule.onNode(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)).assertExists()
        rule.onNodeWithText("Undo").performClick()
        assertEquals(1, undone)
    }

    @Test
    fun thePillKeepsItsTextWhileItLeavesAndItsActionIsThenInert() {
        showPill()
        message.value = null
        settleState()
        rule.mainClock.advanceTimeBy(48)
        rule.onNodeWithText("Removed Chrome").assertExists()
        rule.onNodeWithText("Undo").performClick()
        assertEquals("there is nothing left to undo", 0, undone)

        rule.mainClock.advanceTimeBy(300)
        rule.onNodeWithText("Removed Chrome").assertDoesNotExist()
    }

    @Test
    fun aMessageThatArrivesWhileThePillLeavesTakesItOver() {
        showPill()
        message.value = null
        settleState()
        rule.mainClock.advanceTimeBy(48)
        message.value = "Added to Home"
        settleState()
        rule.mainClock.advanceTimeBy(400)
        rule.onNodeWithText("Added to Home").assertExists()
        rule.onNodeWithText("Removed Chrome").assertDoesNotExist()
    }

    @Test
    fun thePillLeavesAtOnceWithAnimationsDisabled() = withReducedMotion {
        showPill()
        message.value = null
        settleState()
        rule.mainClock.advanceTimeByFrame()
        rule.onNodeWithText("Removed Chrome").assertDoesNotExist()
    }

    private fun withReducedMotion(block: () -> Unit) {
        val resolver = RuntimeEnvironment.getApplication().contentResolver
        Settings.Secure.putInt(resolver, "reduce_motion", 1)
        try {
            block()
        } finally {
            Settings.Secure.putInt(resolver, "reduce_motion", 0)
        }
    }
}
