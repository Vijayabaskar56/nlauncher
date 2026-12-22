package com.vijayabaskar.nlauncher.ui.components

import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.V2Motion
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class V2MotionTest {
    @get:Rule
    val rule = createComposeRule()

    /** The press scale of the 100 dp boxes these tests press, at 1 px to the dp. */
    private val pressedScale = V2Motion.pressScaleFor(100.dp)
    private val V2PressState.scale: Float get() = scaleFor(Size(100f, 100f), Density(1f))

    private fun withAnimatorScale(scale: Float, block: () -> Unit) {
        val context = RuntimeEnvironment.getApplication()
        val resolver = context.contentResolver
        val previous = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, scale)
        try {
            block()
        } finally {
            Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, previous)
        }
    }

    @Test
    fun pressScaleAndAlphaStepWithTheClockAndSpringBack() {
        rule.mainClock.autoAdvance = false
        lateinit var state: V2PressState
        rule.setContent {
            state = rememberV2PressState()
            Box(
                Modifier
                    .size(100.dp)
                    .testTag("press")
                    .v2PressScale(state),
            )
        }
        rule.mainClock.advanceTimeByFrame()
        assertEquals(1f, state.scale, 0.0001f)
        assertEquals(1f, state.alpha, 0.0001f)

        rule.onNodeWithTag("press").performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(60)
        val midDown = state.scale
        assertTrue("press should be partway down, was $midDown", midDown < 1f && midDown > pressedScale)
        assertTrue(state.alpha < 1f && state.alpha > V2Motion.pressAlpha)

        rule.mainClock.advanceTimeBy(200)
        assertEquals(pressedScale, state.scale, 0.001f)
        assertEquals(V2Motion.pressAlpha, state.alpha, 0.001f)

        rule.onNodeWithTag("press").performTouchInput { up() }
        rule.mainClock.advanceTimeBy(30)
        val midUp = state.scale
        assertTrue("press should spring back, was $midUp", midUp > pressedScale && midUp < 1f)

        rule.mainClock.advanceTimeBy(1500)
        assertEquals(1f, state.scale, 0.001f)
        assertEquals(1f, state.alpha, 0.001f)
    }

    @Test
    fun aSecondPressMidReleaseContinuesFromTheCurrentScale() {
        rule.mainClock.autoAdvance = false
        lateinit var state: V2PressState
        rule.setContent {
            state = rememberV2PressState()
            Box(
                Modifier
                    .size(100.dp)
                    .testTag("press")
                    .v2PressScale(state),
            )
        }
        rule.mainClock.advanceTimeByFrame()

        rule.onNodeWithTag("press").performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(50)
        val pressed = state.scale
        rule.onNodeWithTag("press").performTouchInput { up() }
        rule.mainClock.advanceTimeBy(32)
        val releasing = state.scale
        assertTrue("release should move back toward 1, was $releasing", releasing > pressed)

        rule.onNodeWithTag("press").performTouchInput { down(center) }
        assertEquals("new press must not jump", releasing, state.scale, 0.02f)

        rule.mainClock.advanceTimeBy(32)
        assertTrue("second press continues from current value", state.scale < releasing && state.scale > pressedScale)
    }

    @Test
    fun aPressLetsGoOnceTheFingerSetsOffToScroll() {
        rule.mainClock.autoAdvance = false
        lateinit var state: V2PressState
        rule.setContent {
            state = rememberV2PressState()
            Column(Modifier.size(100.dp, 200.dp).verticalScroll(rememberScrollState())) {
                Box(Modifier.size(100.dp).testTag("press").v2PressScale(state).clickable {})
                Box(Modifier.height(1000.dp))
            }
        }
        rule.mainClock.advanceTimeByFrame()

        rule.onNodeWithTag("press").performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(200)
        assertEquals("the consumed down does not end the press", pressedScale, state.scale, 0.001f)

        rule.onNodeWithTag("press").performTouchInput { moveBy(Offset(0f, -(viewConfiguration.touchSlop / 2f))) }
        rule.mainClock.advanceTimeBy(200)
        assertEquals("a wobble inside touch slop is still a press", pressedScale, state.scale, 0.001f)

        rule.onNodeWithTag("press").performTouchInput { moveBy(Offset(0f, -viewConfiguration.touchSlop)) }
        rule.mainClock.advanceTimeBy(1000)
        assertEquals("released with the finger still down", 1f, state.scale, 0.001f)

        rule.onNodeWithTag("press").performTouchInput { moveBy(Offset(0f, viewConfiguration.touchSlop * 1.5f)) }
        rule.mainClock.advanceTimeBy(200)
        assertEquals("coming back does not press it again", 1f, state.scale, 0.001f)
    }

    @Test
    fun aPressSnapsBothWaysWhenAnimationsAreDisabled() = withAnimatorScale(0f) {
        rule.mainClock.autoAdvance = false
        lateinit var state: V2PressState
        rule.setContent {
            state = rememberV2PressState()
            Box(Modifier.size(100.dp).testTag("press").v2PressScale(state))
        }
        rule.mainClock.advanceTimeByFrame()
        rule.onNodeWithTag("press").performTouchInput { down(center) }
        rule.mainClock.advanceTimeByFrame()
        assertEquals(pressedScale, state.scale, 0.0001f)
        rule.onNodeWithTag("press").performTouchInput { up() }
        rule.mainClock.advanceTimeByFrame()
        assertEquals(1f, state.scale, 0.0001f)
    }

    @Test
    fun pressAnimationDoesNotRecomposePerFrame() {
        rule.mainClock.autoAdvance = false
        var compositions = 0
        lateinit var state: V2PressState
        rule.setContent {
            compositions++
            state = rememberV2PressState()
            Box(
                Modifier
                    .size(100.dp)
                    .testTag("press")
                    .v2PressScale(state),
            )
        }
        rule.mainClock.advanceTimeByFrame()
        val baseline = compositions

        rule.onNodeWithTag("press").performTouchInput { down(center) }
        repeat(12) { rule.mainClock.advanceTimeByFrame() }
        rule.onNodeWithTag("press").performTouchInput { up() }
        repeat(12) { rule.mainClock.advanceTimeByFrame() }
        rule.mainClock.advanceTimeBy(500)

        assertEquals(baseline, compositions)
    }

    @Test
    fun liftStepsWithTheClockAndSettlesBackWithASpring() {
        rule.mainClock.autoAdvance = false
        val lifted = mutableStateOf(false)
        lateinit var state: V2LiftState
        rule.setContent {
            state = rememberV2LiftState()
            Box(
                Modifier
                    .size(100.dp)
                    .v2Lift(lifted = lifted.value, state = state),
            )
        }
        rule.mainClock.advanceTimeByFrame()
        assertEquals(0f, state.fraction, 0.0001f)
        assertEquals(1f, state.scale, 0.0001f)

        lifted.value = true
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(80)
        val midLift = state.fraction
        assertTrue("lift should be partway up, was $midLift", midLift > 0f && midLift < 1f)
        assertTrue(state.scale > 1f && state.scale < V2Motion.dragLiftScale)

        rule.mainClock.advanceTimeBy(300)
        assertEquals(1f, state.fraction, 0.001f)
        assertEquals(V2Motion.dragLiftScale, state.scale, 0.001f)

        lifted.value = false
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(80)
        val midSettle = state.fraction
        assertTrue("settle should be partway down, was $midSettle", midSettle < 1f && midSettle > 0f)

        rule.mainClock.advanceTimeBy(1500)
        assertEquals(0f, state.fraction, 0.001f)
        assertEquals(1f, state.scale, 0.001f)
    }

    @Test
    fun togglingLiftMidAnimationContinuesFromTheCurrentFraction() {
        rule.mainClock.autoAdvance = false
        val lifted = mutableStateOf(true)
        lateinit var state: V2LiftState
        rule.setContent {
            state = rememberV2LiftState(initialLifted = true)
            Box(
                Modifier
                    .size(100.dp)
                    .v2Lift(lifted = lifted.value, state = state),
            )
        }
        rule.mainClock.advanceTimeByFrame()
        assertEquals(1f, state.fraction, 0.0001f)

        lifted.value = false
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(48)
        val falling = state.fraction
        assertTrue("drop should be partway down, was $falling", falling > 0f && falling < 1f)

        lifted.value = true
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeByFrame()
        val atReLift = state.fraction
        assertTrue("re-lift must not jump to 1, was $atReLift", atReLift > 0f && atReLift < falling)
        rule.mainClock.advanceTimeBy(32)
        val towardLifted = state.fraction
        assertTrue("re-lift should climb from $atReLift, was $towardLifted", towardLifted > atReLift)
        assertTrue("re-lift should still be animating 32 ms in, was $towardLifted", towardLifted < 1f)

        rule.mainClock.advanceTimeBy(300)
        assertEquals(1f, state.fraction, 0.001f)
    }

    @Test
    fun liftAnimationDoesNotRecomposePerFrame() {
        rule.mainClock.autoAdvance = false
        val lifted = mutableStateOf(false)
        var compositions = 0
        lateinit var state: V2LiftState
        rule.setContent {
            compositions++
            state = rememberV2LiftState()
            Box(
                Modifier
                    .size(100.dp)
                    .v2Lift(lifted = lifted.value, state = state),
            )
        }
        rule.mainClock.advanceTimeByFrame()
        lifted.value = true
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeByFrame()
        val baseline = compositions

        repeat(12) { rule.mainClock.advanceTimeByFrame() }
        assertEquals(baseline, compositions)
        assertTrue("lift should be moving or settled, was ${state.fraction}", state.fraction > 0f)

        lifted.value = false
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeByFrame()
        val afterToggle = compositions
        repeat(12) { rule.mainClock.advanceTimeByFrame() }
        assertEquals(afterToggle, compositions)
        assertTrue(state.fraction >= 0f && state.fraction <= 1f)
    }

    @Test
    fun listEnterStaggersThenSettlesWithACappedStagger() {
        rule.mainClock.autoAdvance = false
        val states = List(5) { V2ListEnterState() }
        rule.setContent {
            Column {
                states.forEachIndexed { index, state ->
                    Box(
                        Modifier
                            .size(20.dp)
                            .v2ListEnter(index = index, state = state),
                    )
                }
            }
        }
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeBy(60)

        assertTrue("item 0 has started", states[0].fraction > 0f)
        assertTrue("item 1 has started", states[1].fraction > 0f)
        assertEquals("item 3 waits for its capped delay", 0f, states[3].fraction, 0.0001f)
        assertEquals("items past the cap share the last delay", states[3].fraction, states[4].fraction, 0.0001f)

        rule.mainClock.advanceTimeBy(100)
        assertTrue("item 3 has started after its delay", states[3].fraction > 0f)
        assertEquals("capped items move together", states[3].fraction, states[4].fraction, 0.001f)
        assertTrue("earlier item leads later one", states[0].fraction > states[3].fraction)

        rule.mainClock.advanceTimeBy(600)
        states.forEach { assertEquals(1f, it.fraction, 0.001f) }
    }

    /** A list whose rows enter through [enter]; keys added to [keys] appear as new rows. */
    private fun setEnteringRows(enter: V2EnterOnce, keys: MutableState<List<String>>) {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            Column {
                keys.value.forEach { key ->
                    key(key) { Box(Modifier.size(20.dp).v2ListEnter(enter.indexFor(key), state = enter.stateFor(key))) }
                }
            }
        }
        rule.mainClock.advanceTimeByFrame()
    }

    private fun MutableState<List<String>>.show(vararg shown: String) {
        value = shown.toList()
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeByFrame()
    }

    @Test
    fun aRowFirstSeenAfterTheEntranceHasSettledStartsInPlace() {
        val enter = V2EnterOnce()
        val keys = mutableStateOf(listOf("a", "b"))
        setEnteringRows(enter, keys)
        rule.mainClock.advanceTimeBy(48)
        assertTrue("the first rows enter, was ${enter.fractionOf("a")}", enter.fractionOf("a") in 0.01f..0.99f)
        rule.mainClock.advanceTimeBy(1000)

        keys.show("a", "b", "late")
        assertEquals("a late row does not fade in", 1f, enter.fractionOf("late"), 0f)
        keys.show("b", "late")
        keys.show("a", "b", "late")
        assertEquals("nor does one that comes back", 1f, enter.fractionOf("a"), 0f)
    }

    @Test
    fun aRowFirstSeenDuringTheEntranceStillEnters() {
        val enter = V2EnterOnce()
        val keys = mutableStateOf(listOf("a"))
        setEnteringRows(enter, keys)
        rule.mainClock.advanceTimeBy(48)
        keys.show("a", "b")
        assertEquals("it joins the entrance", 0f, enter.fractionOf("b"), 0.01f)
        rule.mainClock.advanceTimeBy(1000)
        assertEquals("and finishes it, though the first row settled before it", 1f, enter.fractionOf("b"), 0f)
    }

    @Test
    fun aRowRemovedMidEntranceDoesNotKeepTheEntranceOpen() {
        val enter = V2EnterOnce()
        val keys = mutableStateOf(listOf("a", "b"))
        setEnteringRows(enter, keys)
        rule.mainClock.advanceTimeBy(48)
        keys.show("b")
        rule.mainClock.advanceTimeBy(1000)
        keys.show("b", "late")
        assertEquals(1f, enter.fractionOf("late"), 0f)
    }

    @Test
    fun listEnterIsSkippedWhenAnimationsAreDisabled() = withAnimatorScale(0f) {
        rule.mainClock.autoAdvance = false
        val state = V2ListEnterState()
        var disabledInComposition = false
        rule.setContent {
            disabledInComposition = rememberAnimationsDisabled()
            Box(
                Modifier
                    .size(20.dp)
                    .v2ListEnter(index = 0, state = state),
            )
        }
        rule.mainClock.advanceTimeByFrame()

        assertTrue(disabledInComposition)
        assertEquals("reduced motion snaps to the final state", 1f, state.fraction, 0.0001f)
    }

    @Test
    fun listEnterAnimationDoesNotRecomposePerFrame() {
        rule.mainClock.autoAdvance = false
        var compositions = 0
        val states = List(4) { V2ListEnterState() }
        rule.setContent {
            compositions++
            Column {
                states.forEachIndexed { index, state ->
                    Box(
                        Modifier
                            .size(20.dp)
                            .v2ListEnter(index = index, state = state),
                    )
                }
            }
        }
        rule.mainClock.advanceTimeByFrame()
        val baseline = compositions

        repeat(20) { rule.mainClock.advanceTimeByFrame() }
        assertEquals(baseline, compositions)
        states.forEach { assertEquals(1f, it.fraction, 0.001f) }
    }

    @Test
    fun hapticsWrapThePlatformTypesForTheFourGestureMoments() {
        val seen = mutableListOf<HapticFeedbackType>()
        val feedback = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                seen += hapticFeedbackType
            }
        }

        feedback.performV2Haptic(V2HapticType.Lift)
        feedback.performV2Haptic(V2HapticType.Drop)
        feedback.performV2Haptic(V2HapticType.Threshold)
        feedback.performV2Haptic(V2HapticType.Tick)

        assertEquals(
            listOf(
                HapticFeedbackType.LongPress,
                HapticFeedbackType.Confirm,
                HapticFeedbackType.GestureThresholdActivate,
                HapticFeedbackType.SegmentTick,
            ),
            seen,
        )
        assertEquals(HapticFeedbackType.LongPress, V2HapticType.Lift.platformType)
        assertEquals(HapticFeedbackType.Confirm, V2HapticType.Drop.platformType)
        assertEquals(HapticFeedbackType.GestureThresholdActivate, V2HapticType.Threshold.platformType)
        assertEquals(HapticFeedbackType.SegmentTick, V2HapticType.Tick.platformType)
        assertEquals(HapticFeedbackType.ToggleOn, V2HapticType.ToggleOn.platformType)
        assertEquals(HapticFeedbackType.ToggleOff, V2HapticType.ToggleOff.platformType)
        assertEquals(HapticFeedbackType.Reject, V2HapticType.Reject.platformType)
    }

    @Test
    fun aStateFractionStartsInPlaceAndTurnsBackFromWhereItIs() {
        rule.mainClock.autoAdvance = false
        val on = mutableStateOf(true)
        lateinit var fraction: State<Float>
        var compositions = 0
        rule.setContent {
            compositions++
            fraction = rememberV2StateFraction(on.value)
        }
        rule.mainClock.advanceTimeByFrame()
        assertEquals("no entrance", 1f, fraction.value, 0f)

        on.value = false
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(48)
        val falling = fraction.value
        assertTrue("partway off, was $falling", falling > 0f && falling < 1f)
        val afterToggle = compositions

        on.value = true
        Snapshot.sendApplyNotifications()
        // The fade still runs for the frame in which the new target is composed, then turns back.
        val turning = listOf(falling) + List(4) {
            rule.mainClock.advanceTimeByFrame()
            fraction.value
        }
        assertTrue("never starts over from off, was $turning", turning.all { it > 0f })
        assertTrue("no frame jumps, was $turning", turning.zipWithNext().all { (a, b) -> abs(b - a) < 0.4f })
        assertTrue("on its way back on, was $turning", turning.last() > turning.min())
        rule.mainClock.advanceTimeBy(400)
        assertEquals(1f, fraction.value, 0f)
        assertEquals("one more composition for the second toggle, none per frame", afterToggle + 1, compositions)
    }

    @Test
    fun aStateFractionSnapsWhenAnimationsAreDisabled() = withAnimatorScale(0f) {
        rule.mainClock.autoAdvance = false
        val on = mutableStateOf(false)
        lateinit var fraction: State<Float>
        rule.setContent { fraction = rememberV2StateFraction(on.value) }
        rule.mainClock.advanceTimeByFrame()
        on.value = true
        Snapshot.sendApplyNotifications()
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
        assertEquals(1f, fraction.value, 0f)
    }

    @Test
    fun animationsDisabledReadsTheAnimatorDurationScale() = withAnimatorScale(0f) {
        val context = RuntimeEnvironment.getApplication()
        assertTrue(animationsDisabled(context))
        assertEquals(0f, Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f), 0.0001f)
    }

    @Test
    fun animationsDisabledIsFalseAtNormalScale() = withAnimatorScale(1f) {
        val context = RuntimeEnvironment.getApplication()
        assertFalse(animationsDisabled(context))
    }

    @Test
    fun animationsDisabledHonoursEitherSignal() {
        assertTrue(animationsDisabled(animatorDurationScale = 0f, reduceMotion = false))
        assertTrue(animationsDisabled(animatorDurationScale = 1f, reduceMotion = true))
        assertFalse(animationsDisabled(animatorDurationScale = 1f, reduceMotion = false))
        assertFalse(animationsDisabled(animatorDurationScale = 0.5f, reduceMotion = false))
    }
}
