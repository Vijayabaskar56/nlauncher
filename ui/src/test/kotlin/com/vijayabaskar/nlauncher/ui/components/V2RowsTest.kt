package com.vijayabaskar.nlauncher.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.LauncherColors
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.ThemeSpec
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.theme.V2Surface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Rows, choices, segments and the stepper. 1 dp is 1 px here. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class V2RowsTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val felt = mutableListOf<HapticFeedbackType>()
    private lateinit var colors: LauncherColors

    private fun setContent(content: @Composable () -> Unit) {
        val haptics = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                felt += hapticFeedbackType
            }
        }
        rule.setContent {
            NLauncherTheme(ThemeSpec(mode = ThemeMode.Dark), surface = V2Surface.Page) {
                colors = LauncherTheme.colors
                CompositionLocalProvider(LocalHapticFeedback provides haptics) {
                    Box(Modifier.background(Color.Black)) { content() }
                }
            }
        }
    }

    private fun screen(): Bitmap = rule.runOnUiThread {
        val view = rule.activity.window.decorView
        Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
    }

    /** The brightest red level inside [area]: how strongly light ink shows on a dark ground. */
    private fun Bitmap.brightest(area: Rect): Int = levels(area).max()

    private fun Bitmap.darkest(area: Rect): Int = levels(area).min()

    private fun Bitmap.levels(area: Rect): List<Int> =
        (area.top.toInt() until area.bottom.toInt()).flatMap { y ->
            (area.left.toInt() until area.right.toInt()).map { x -> android.graphics.Color.red(getPixel(x, y)) }
        }

    private fun boundsOf(text: String): Rect =
        rule.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode().boundsInWindow

    private fun step(state: MutableState<Int>, value: Int) {
        state.value = value
        Snapshot.sendApplyNotifications()
    }

    // Heights

    /** To within 1 dp of the design's heights, because text rounds its line height to whole pixels. */
    @Test
    @Config(qualifiers = "w412dp-h915dp-xhdpi")
    fun aRowIsAsHighAsItsLinesWhateverTrailsIt() {
        val lines = listOf(null, "One line", "A second line long enough that it has to wrap on to a third one of its own")
        val trails: Map<String, @Composable (String?, Modifier) -> Unit> = mapOf(
            "chevron" to { subtitle, modifier -> V2SettingsRow("Title", modifier, subtitle, onClick = {}) },
            "switch" to { subtitle, modifier -> V2SettingsRow("Title", modifier, subtitle, V2SettingsTrailing.Switch) },
            "value" to { subtitle, modifier -> V2SettingsRow("Title", modifier, subtitle, V2SettingsTrailing.ValueOnly, "1.0") },
            "action" to { subtitle, modifier ->
                V2SettingsRow("Title", modifier, subtitle, action = { Box(Modifier.size(V2Spacing.touchTarget)) })
            },
            "check" to { subtitle, modifier -> V2ChoiceRow("Title", selected = true, onClick = {}, modifier = modifier, subtitle = subtitle) },
        )
        setContent {
            Column(Modifier.width(280.dp).verticalScroll(rememberScrollState())) {
                trails.forEach { (name, row) ->
                    lines.forEachIndexed { index, line -> row(line, Modifier.testTag("$name$index")) }
                }
            }
        }
        listOf(52f, 71f, 90f).forEachIndexed { index, expected ->
            val heights = trails.keys.associateWith { name ->
                rule.onNodeWithTag("$name$index").fetchSemanticsNode().size.height / 2f
            }
            assertEquals("one height whatever trails: $heights", 1, heights.values.toSet().size)
            assertEquals(expected, heights.values.first(), 1f)
        }
    }

    @Test
    fun aRowLedByARealIconIsSixtyHighWithOneLineOrTwo() {
        val icon: @Composable () -> Unit = { Box(Modifier.size(V2Spacing.leadingPlate)) }
        setContent {
            Column {
                V2SettingsRow("One", Modifier.testTag("one"), leading = icon, leadingSize = V2Spacing.leadingPlate)
                V2ChoiceRow("Two", true, {}, Modifier.testTag("two"), "Second line", icon, V2Spacing.leadingPlate)
            }
        }
        assertEquals(60, rule.onNodeWithTag("one").fetchSemanticsNode().size.height)
        assertEquals(60, rule.onNodeWithTag("two").fetchSemanticsNode().size.height)
    }

    // Disabled

    @Test
    fun aDisabledRowDoesNotAnswerAndKeepsItsReasonReadable() {
        var changes = 0
        val enabled = mutableStateOf(true)
        setContent {
            V2SettingsRow(
                title = "Blur",
                subtitle = "Reason",
                trailing = V2SettingsTrailing.Switch,
                onCheckedChange = { changes++ },
                enabled = enabled.value,
                modifier = Modifier.testTag("row"),
            )
        }
        val titleBefore = screen().brightest(boundsOf("Blur"))
        val reasonBefore = screen().brightest(boundsOf("Reason"))
        rule.onNodeWithTag("row").assertIsEnabled().assertIsOff()

        enabled.value = false
        rule.waitForIdle()
        rule.onNodeWithTag("row").assertIsNotEnabled().performTouchInput { down(center); up() }
        rule.waitForIdle()
        assertEquals(0, changes)
        assertTrue(felt.isEmpty())
        val titleAfter = screen().brightest(boundsOf("Blur"))
        assertEquals("the title is at 0.38", titleBefore * V2Spacing.disabledAlpha, titleAfter.toFloat(), 4f)
        assertEquals("the reason is untouched", reasonBefore, screen().brightest(boundsOf("Reason")))
    }

    @Test
    fun aDisabledSliderRowTakesNoValueAndReadsAsDisabled() {
        var changes = 0
        setContent {
            V2DotSliderRow("Blur", "Off", 0f, onValueChange = { changes++ }, onValueChangeFinished = { changes++ }, enabled = false)
        }
        rule.onNodeWithContentDescription("Blur").assertIsNotEnabled().performTouchInput { down(center); up() }
        rule.waitForIdle()
        assertEquals(0, changes)
    }

    @Test
    fun aSliderHasALineOfItsOwn() {
        setContent { V2DotSliderRow("Blur", "Off", 0f, subtitle = "How much", onValueChange = {}) }
        val slider = rule.onNodeWithContentDescription("Blur").fetchSemanticsNode().boundsInWindow
        assertTrue("under the second line", slider.top >= boundsOf("How much").bottom)
        assertEquals("as wide as the row's content", 412f - 2 * 18f, slider.width, 1f)
    }

    @Test
    fun flippingASwitchRowIsFelt() {
        setContent { V2SettingsRow("Icons", trailing = V2SettingsTrailing.Switch, modifier = Modifier.testTag("row")) }
        rule.onNodeWithTag("row").performClick()
        assertEquals(listOf(HapticFeedbackType.ToggleOn), felt)
    }

    @Test
    fun aHeldRowRunsItsHoldOnceAndNotItsTap() {
        val calls = mutableListOf<String>()
        setContent {
            Column {
                V2SettingsRow("Opens", onClick = { calls += "tap" }, onLongClick = { calls += "opens" })
                V2SettingsRow("Switches", trailing = V2SettingsTrailing.Switch, onCheckedChange = { calls += "tap" }, onLongClick = { calls += "switches" })
                V2SettingsRow("Says", trailing = V2SettingsTrailing.None, onLongClick = { calls += "says" })
                V2SettingsRow("Waits", onClick = { calls += "tap" }, enabled = false, onLongClick = { calls += "waits" })
            }
        }
        for (title in listOf("Opens", "Switches", "Says", "Waits")) {
            felt.clear()
            rule.onNodeWithText(title).performTouchInput { longClick() }
            rule.waitForIdle()
            assertEquals("$title is felt once", 1, felt.size)
        }
        assertEquals(listOf("opens", "switches", "says", "waits"), calls)
    }

    @Test
    fun aSwitchRowThatCanBeHeldIsStillASwitch() {
        val checked = mutableStateOf(false)
        setContent {
            V2SettingsRow(
                "Icons",
                trailing = V2SettingsTrailing.Switch,
                checked = checked.value,
                onCheckedChange = { checked.value = it },
                onLongClick = {},
                modifier = Modifier.testTag("row"),
            )
        }
        rule.onNodeWithTag("row").assertIsOff().assert(hasRole(Role.Switch)).performClick()
        rule.onNodeWithTag("row").assertIsOn()
        assertEquals(listOf(HapticFeedbackType.ToggleOn), felt)
    }

    @Test
    fun aHoldThatMovesOrLiftsEarlyIsNoHold() {
        var holds = 0
        setContent { Box(Modifier.size(200.dp).testTag("held").v2Hold { holds++ }) }
        rule.onNodeWithTag("held").performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis / 2)
            up()
        }
        rule.onNodeWithTag("held").performTouchInput {
            down(center)
            moveBy(Offset(0f, viewConfiguration.touchSlop * 2))
            advanceEventTime(viewConfiguration.longPressTimeoutMillis * 2)
            up()
        }
        rule.waitForIdle()
        assertEquals(0, holds)
        assertTrue(felt.isEmpty())
    }

    @Test
    fun aPressOnTheTopHitsSolidPlateShows() {
        val source = V2ResultSurface.Solid
        rule.mainClock.autoAdvance = false
        setContent { V2ResultRow("Chrome", Modifier.fillMaxWidth().testTag("row"), topHit = true, surface = source, onClick = {}) }
        rule.mainClock.advanceTimeByFrame()
        val area = rule.onNodeWithTag("row").fetchSemanticsNode().boundsInWindow
        val clear = Offset(area.center.x, area.top + 3f)
        assertEquals(colors.tile2.toArgb(), screen().getPixel(clear.x.toInt(), clear.y.toInt()))
        rule.onNodeWithTag("row").performTouchInput { down(center) }
        rule.mainClock.advanceTimeByFrame()
        assertEquals(colors.tile3.toArgb(), screen().getPixel(clear.x.toInt(), clear.y.toInt()))
    }

    @Test
    fun aRowFillsWithoutMovingWhenPressed() {
        val interactions = MutableInteractionSource()
        rule.mainClock.autoAdvance = false
        setContent { V2SettingsRow("Icons", Modifier.testTag("row"), onClick = {}, interactionSource = interactions) }
        rule.mainClock.advanceTimeByFrame()
        interactions.tryEmit(PressInteraction.Press(Offset.Zero))
        rule.mainClock.advanceTimeBy(160)
        val bounds = rule.onNodeWithTag("row").fetchSemanticsNode().boundsInWindow
        val shot = screen()
        assertEquals("the fill reaches the row's corner", colors.tile2.toArgb(), shot.getPixel(bounds.left.toInt(), bounds.top.toInt()))
        assertEquals(colors.tile2.toArgb(), shot.getPixel(bounds.right.toInt() - 1, bounds.bottom.toInt() - 1))
    }

    // Choices

    @Test
    fun oneChoiceIsARadioButtonAndSeveralAreCheckboxes() {
        var picks = 0
        setContent {
            Column {
                V2ChoiceRow("One", selected = true, onClick = { picks++ }, modifier = Modifier.testTag("one"))
                V2ChoiceRow("Many", selected = true, onClick = { picks++ }, modifier = Modifier.testTag("many"), multiple = true)
                V2ChoiceRow("Off", selected = false, onClick = { picks++ }, modifier = Modifier.testTag("off"), enabled = false)
            }
        }
        rule.onNodeWithTag("one").assert(hasRole(Role.RadioButton)).assertIsSelected().performClick()
        rule.onNodeWithTag("many").assert(hasRole(Role.Checkbox)).assertIsOn().performClick()
        rule.onNodeWithTag("off").assertIsNotEnabled().performTouchInput { down(center); up() }
        rule.waitForIdle()
        assertEquals(2, picks)
    }

    private fun hasRole(role: Role) = SemanticsMatcher.expectValue(SemanticsProperties.Role, role)

    /** Where a choice row draws its check: the last 20 dp before the row's end padding. */
    private val checkArea get() = rule.onNodeWithTag("row").fetchSemanticsNode().boundsInWindow.let { row ->
        Rect(row.right - 38f, row.center.y - 10f, row.right - 18f, row.center.y + 10f)
    }

    @Test
    fun theCheckFadesInAndTurnsBackFromWhereItIs() {
        rule.mainClock.autoAdvance = false
        val selected = mutableStateOf(0)
        setContent { V2ChoiceRow("One", selected.value == 1, {}, Modifier.testTag("row")) }
        rule.mainClock.advanceTimeByFrame()
        assertEquals("no check yet", 0, screen().brightest(checkArea))

        step(selected, 1)
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeBy(32)
        val midway = screen().brightest(checkArea)
        assertTrue("part way in, was $midway", midway in 20..225)

        step(selected, 0)
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeByFrame()
        val caught = screen().brightest(checkArea)
        assertTrue("goes back from $midway, was $caught", caught in 1..midway + 25)
        rule.mainClock.advanceTimeBy(300)
        assertEquals(0, screen().brightest(checkArea))

        step(selected, 1)
        rule.mainClock.advanceTimeBy(400)
        assertTrue(screen().brightest(checkArea) > 225)
    }

    @Test
    fun theCheckAppearsAtOnceWithoutAnimations() = withReducedMotion {
        rule.mainClock.autoAdvance = false
        val selected = mutableStateOf(0)
        setContent { V2ChoiceRow("One", selected.value == 1, {}, Modifier.testTag("row")) }
        rule.mainClock.advanceTimeByFrame()
        step(selected, 1)
        repeat(3) { rule.mainClock.advanceTimeByFrame() }
        assertTrue(screen().brightest(checkArea) > 225)
    }

    // Segments

    private val options = listOf("HHHH", "MMMM")

    @Composable
    private fun Segments(selected: MutableState<Int>, state: V2SegmentedState? = null) {
        V2SegmentedControl(options, selected.value, { selected.value = it }, Modifier.width(300.dp).testTag("control"), state = state)
    }

    @Test
    fun aLabelTakesThePillsInkOnlyWhereThePillCoversIt() {
        rule.mainClock.autoAdvance = false
        val selected = mutableStateOf(0)
        val state = V2SegmentedState()
        setContent { Segments(selected, state) }
        repeat(3) { rule.mainClock.advanceTimeByFrame() }
        val label = boundsOf("MMMM")
        val track = rule.onNodeWithTag("control").fetchSemanticsNode().boundsInWindow.left + V2Spacing.segmentedTrackPadding.value

        step(selected, 1)
        // Stop once the pill's leading edge is well inside the second label.
        var pillEnd = 0f
        for (frame in 1..30) {
            rule.mainClock.advanceTimeByFrame()
            pillEnd = track + state.pillLeftPx + state.pillWidthPx
            if (pillEnd > label.left + 6f) break
        }
        assertTrue("the pill is part way over the label: $pillEnd in $label", pillEnd > label.left + 6f && pillEnd < label.right - 6f)
        val shot = screen()
        val covered = Rect(label.left, label.top, pillEnd - 2f, label.bottom)
        val clear = Rect(pillEnd + 2f, label.top, label.right, label.bottom)
        assertTrue("dark ink on the pill", shot.darkest(covered) < 80)
        assertTrue("light ink off it, was ${shot.brightest(clear)}", shot.brightest(clear) in 120..200)

        // Turn back part way: the label is all light again once the pill has left.
        step(selected, 0)
        rule.mainClock.advanceTimeBy(600)
        assertEquals(0f, state.pillLeftPx, 0.5f)
        assertTrue(screen().brightest(label) in 120..200)
    }

    @Test
    fun aSegmentTurnsAtOnceWithoutAnimations() = withReducedMotion {
        rule.mainClock.autoAdvance = false
        val selected = mutableStateOf(0)
        val state = V2SegmentedState()
        setContent { Segments(selected, state) }
        repeat(3) { rule.mainClock.advanceTimeByFrame() }
        step(selected, 1)
        repeat(3) { rule.mainClock.advanceTimeByFrame() }
        assertEquals(state.pillWidthPx, state.pillLeftPx, 0.01f)
        assertTrue("the whole label is dark on the pill", screen().darkest(boundsOf("MMMM")) < 80)
    }

    @Test
    fun aSegmentTicksOncePerChangeByTheUser() {
        val selected = mutableStateOf(0)
        setContent { Segments(selected) }
        rule.onNodeWithText("MMMM").performClick()
        rule.onNodeWithText("MMMM").performClick()
        rule.waitForIdle()
        assertEquals(listOf(HapticFeedbackType.SegmentTick), felt)
        selected.value = 0
        rule.waitForIdle()
        assertEquals("a change from outside is not felt", 1, felt.size)
    }

    @Test
    fun aDisabledSegmentDoesNotAnswer() {
        var picks = 0
        setContent { V2SegmentedControl(options, 0, { picks++ }, enabled = false) }
        rule.onNodeWithText("MMMM").assertIsNotEnabled().performTouchInput { down(center); up() }
        rule.waitForIdle()
        assertEquals(0, picks)
        assertTrue(felt.isEmpty())
    }

    @Test
    fun segmentsAreEquallyWideAndACompactOneFillsTheWidthItIsGiven() {
        setContent {
            Column {
                V2SegmentedControl(listOf("Personal", "Work"), 0, {}, Modifier.width(133.dp), compact = true)
                V2SegmentedControl(listOf("A", "Longest"), 0, {}, compact = true)
            }
        }
        fun width(text: String) = rule.onNodeWithText(text).fetchSemanticsNode().size.width
        assertEquals("133 less 3 either side, halved", 63.5f, width("Personal").toFloat(), 0.51f)
        assertEquals(63.5f, width("Work").toFloat(), 0.51f)
        assertEquals("both as wide as the longer one", width("A").toFloat(), width("Longest").toFloat(), 1f)
    }

    @Test
    fun aCompactTrackStaysAroundItsPillInALowRow() {
        setContent {
            Box(Modifier.padding(top = 40.dp).height(32.dp).testTag("row")) {
                V2SegmentedControl(listOf("A", "B"), 0, {}, Modifier.width(133.dp), compact = true)
            }
        }
        val row = rule.onNodeWithTag("row").fetchSemanticsNode().boundsInWindow
        val shot = screen()
        // Straight above the second option, where no pill covers the track.
        val x = row.left.toInt() + 90
        fun red(y: Float) = android.graphics.Color.red(shot.getPixel(x, y.toInt()))
        assertTrue("the track reaches the row's top", red(row.top + 1f) > 0)
        assertTrue("and its bottom", red(row.bottom - 2f) > 0)
        assertEquals("and no further", 0, red(row.top - 2f))
    }

    // Stepper

    @Test
    fun theStepperTicksWithinItsRangeAndRefusesAtItsEnd() {
        val value = mutableStateOf(4)
        setContent { V2Stepper(value.value, { value.value = it }, 3..5, "Fewer", "More") }
        rule.onNodeWithContentDescription("More").assertIsEnabled().performClick()
        rule.waitForIdle()
        assertEquals(5, value.value)
        rule.onNodeWithContentDescription("5").assertExists()
        rule.onNodeWithContentDescription("More")
            .assertIsNotEnabled()
            .performTouchInput { down(center); up() }
        rule.waitForIdle()
        assertEquals(5, value.value)
        assertEquals(listOf(HapticFeedbackType.SegmentTick, HapticFeedbackType.Reject), felt)
        rule.onNodeWithContentDescription("Fewer").assertIsEnabled()
    }

    @Test
    fun aDisabledStepperSaysNothing() {
        var changes = 0
        setContent { V2Stepper(4, { changes++ }, 3..5, "Fewer", "More", enabled = false) }
        rule.onNodeWithContentDescription("More").assertIsNotEnabled().performTouchInput { down(center); up() }
        rule.waitForIdle()
        assertEquals(0, changes)
        assertTrue(felt.isEmpty())
    }

    /** Android's own reduce-motion switch, which Compose's frame clock knows nothing about. */
    private fun withReducedMotion(block: () -> Unit) {
        val resolver = rule.activity.contentResolver
        Settings.Secure.putInt(resolver, "reduce_motion", 1)
        try {
            block()
        } finally {
            Settings.Secure.putInt(resolver, "reduce_motion", 0)
        }
    }
}
