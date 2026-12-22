package com.vijayabaskar.nlauncher.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.ThemeSpec
import com.vijayabaskar.nlauncher.theme.V2Motion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Reads the pixels under a control, since an indication has no other output. 1 dp is 1 px here. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class V2IndicationsTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private var fill = 0
    private var ink = 0

    @Before
    fun stepTheClockByHand() {
        rule.mainClock.autoAdvance = false
    }

    private fun setContent(content: @Composable () -> Unit) {
        rule.setContent {
            NLauncherTheme(ThemeSpec(mode = ThemeMode.Dark)) {
                fill = LauncherTheme.colors.tile2.toArgb()
                ink = LauncherTheme.colors.text.toArgb()
                Box(Modifier.fillMaxSize().background(Color.Black)) { content() }
            }
        }
        rule.mainClock.advanceTimeByFrame()
    }

    /** The colour [offset] from the top-left corner of the control tagged "control". */
    private fun pixel(offset: Offset): Int {
        val at = rule.onNodeWithTag("control").fetchSemanticsNode().positionInWindow + offset
        return rule.runOnUiThread {
            val view = rule.activity.window.decorView
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            bitmap.getPixel(at.x.toInt(), at.y.toInt())
        }
    }

    private fun red(color: Int): Int = android.graphics.Color.red(color)

    private val nothing = Color.Black.toArgb()
    private val middle = Offset(50f, 25f)

    @Test
    fun aPlainClickableFillsAtOnceOnPressAndFadesOutOnRelease() {
        setContent { Box(Modifier.size(100.dp, 50.dp).testTag("control").clickable {}) }
        assertEquals("nothing is drawn at rest", nothing, pixel(middle))

        rule.onNodeWithTag("control").performTouchInput { down(center) }
        rule.mainClock.advanceTimeByFrame()
        assertEquals("the whole fill shows within a frame", fill, pixel(middle))

        rule.onNodeWithTag("control").performTouchInput { up() }
        rule.mainClock.advanceTimeBy(48)
        val leaving = red(pixel(middle))
        assertTrue("the fill is partway out, was $leaving", leaving in 1 until red(fill))

        rule.mainClock.advanceTimeBy(V2Motion.pressFillOutMs + 32L)
        assertEquals(nothing, pixel(middle))
    }

    @Test
    fun aSecondPressMidFadeFillsAgainAtOnce() {
        val source = MutableInteractionSource()
        setContent { Box(Modifier.size(100.dp, 50.dp).testTag("control").clickable(source, V2FillIndication()) {}) }
        val first = PressInteraction.Press(Offset.Zero)
        source.tryEmit(first)
        rule.mainClock.advanceTimeByFrame()
        source.tryEmit(PressInteraction.Release(first))
        rule.mainClock.advanceTimeBy(48)
        assertTrue(red(pixel(middle)) < red(fill))

        source.tryEmit(PressInteraction.Press(Offset.Zero))
        rule.mainClock.advanceTimeByFrame()
        assertEquals(fill, pixel(middle))
        rule.mainClock.advanceTimeBy(400)
        assertEquals("the first release's fade does not carry on under a held press", fill, pixel(middle))
    }

    @Test
    fun aScrollThatStartsOnARowClearsItsFill() {
        setContent {
            Column(Modifier.size(100.dp, 200.dp).verticalScroll(rememberScrollState())) {
                Box(Modifier.size(100.dp, 50.dp).testTag("control").clickable {})
                Box(Modifier.height(1000.dp))
            }
        }
        rule.onNodeWithTag("control").performTouchInput { down(center) }
        // A row in a scroller waits out the platform's tap delay before it fills.
        rule.mainClock.advanceTimeBy(150)
        assertEquals(fill, pixel(middle))

        rule.onNodeWithTag("control").performTouchInput { moveBy(Offset(0f, -(viewConfiguration.touchSlop + 2f))) }
        rule.mainClock.advanceTimeBy(V2Motion.pressFillOutMs + 48L)
        assertEquals("the finger is still down, and the row has let go", nothing, pixel(middle))
    }

    @Test
    fun aQuickTapStillShowsWithAnimationsOffAndTheFillLeavesInOneStep() = withReducedMotion {
        val source = MutableInteractionSource()
        setContent { Box(Modifier.size(100.dp, 50.dp).testTag("control").clickable(source, V2FillIndication()) {}) }
        val press = PressInteraction.Press(Offset.Zero)
        source.tryEmit(press)
        // Within the press's own frame, as a tap in a scrolling list is.
        source.tryEmit(PressInteraction.Release(press))
        rule.mainClock.advanceTimeBy(64)
        assertEquals(fill, pixel(middle))
        rule.mainClock.advanceTimeBy(V2Motion.pressFillOutMs.toLong())
        assertEquals(nothing, pixel(middle))
    }

    @Test
    fun keyboardFocusHoldsTheFill() {
        val source = MutableInteractionSource()
        setContent { Box(Modifier.size(100.dp, 50.dp).testTag("control").clickable(source, V2FillIndication()) {}) }
        val focus = FocusInteraction.Focus()
        source.tryEmit(focus)
        rule.mainClock.advanceTimeBy(500)
        assertEquals(fill, pixel(middle))
        source.tryEmit(FocusInteraction.Unfocus(focus))
        rule.mainClock.advanceTimeBy(500)
        assertEquals(nothing, pixel(middle))
    }

    @Test
    fun theFocusRingIgnoresAPressAndFollowsItsShapeOnFocus() {
        val source = MutableInteractionSource()
        setContent { Box(Modifier.size(100.dp, 50.dp).testTag("control").clickable(source, V2FocusRing) {}) }
        val topEdge = Offset(50f, 1f)
        val corner = Offset(1f, 1f)
        source.tryEmit(PressInteraction.Press(Offset.Zero))
        rule.mainClock.advanceTimeByFrame()
        assertEquals(nothing, pixel(middle))
        assertEquals(nothing, pixel(topEdge))

        val focus = FocusInteraction.Focus()
        source.tryEmit(focus)
        rule.mainClock.advanceTimeByFrame()
        assertEquals("a ring, two pixels deep", ink, pixel(topEdge))
        assertEquals("not a fill", nothing, pixel(middle))
        assertEquals("a pill leaves its corner empty", nothing, pixel(corner))

        source.tryEmit(FocusInteraction.Unfocus(focus))
        rule.mainClock.advanceTimeByFrame()
        assertEquals(nothing, pixel(topEdge))
    }

    @Test
    fun theFocusRingTakesAnotherShape() {
        val source = MutableInteractionSource()
        setContent {
            Box(Modifier.size(100.dp, 50.dp).testTag("control").clickable(source, V2FocusRing(RectangleShape)) {})
        }
        source.tryEmit(FocusInteraction.Focus())
        rule.mainClock.advanceTimeByFrame()
        assertEquals("a square ring reaches its corner", ink, pixel(Offset(1f, 1f)))
    }

    @Test
    fun aSwitchDrawsNothingOnPress() {
        setContent { V2Switch(checked = false, onCheckedChange = {}, modifier = Modifier.testTag("control")) }
        // The touch target above the 28 dp track.
        val aboveTrack = Offset(20f, 6f)
        assertEquals(nothing, pixel(aboveTrack))
        rule.onNodeWithTag("control").performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(100)
        assertEquals(nothing, pixel(aboveTrack))
    }

    @Test
    fun aSegmentDrawsNothingOnPress() {
        setContent {
            V2SegmentedControl(listOf("One", "Two"), selectedIndex = 0, onSelect = {}, modifier = Modifier.testTag("control"))
        }
        // Inside the second segment, clear of its label and of the pill on the first.
        val beside = Offset(230f, 24f)
        val rest = pixel(beside)
        rule.onNodeWithTag("control").performTouchInput { down(beside) }
        rule.mainClock.advanceTimeBy(100)
        assertEquals(rest, pixel(beside))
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
