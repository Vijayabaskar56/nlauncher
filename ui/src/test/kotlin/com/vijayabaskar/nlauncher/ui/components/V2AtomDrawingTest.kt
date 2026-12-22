package com.vijayabaskar.nlauncher.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** What the search pill and the app circle draw, read back from their pixels. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class V2AtomDrawingTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private var accent = 0
    private var inverse = 0
    private var tile = 0
    private val nothing = Color.Black.toArgb()

    @Before
    fun stepTheClockByHand() {
        rule.mainClock.autoAdvance = false
    }

    private fun show(content: @Composable () -> Unit) {
        rule.setContent {
            NLauncherTheme(ThemeSpec(mode = ThemeMode.Dark)) {
                accent = LauncherTheme.colors.accent.toArgb()
                inverse = LauncherTheme.colors.inverse.toArgb()
                tile = LauncherTheme.colors.tile.toArgb()
                Box(Modifier.fillMaxSize().background(Color.Black)) { content() }
            }
        }
        rule.mainClock.advanceTimeBy(1000)
    }

    /** The top-left of the window, where every control here sits. */
    private fun picture(): Bitmap = rule.runOnUiThread {
        val view = rule.activity.window.decorView
        Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
    }

    /** The columns of the 300 dp pill that hold any pure red. */
    private fun redColumns(): List<Int> {
        val origin = rule.onNodeWithTag("pill").fetchSemanticsNode().positionInWindow
        val bitmap = picture()
        return (0 until 300).filter { x ->
            (0 until 60).any { y -> bitmap.getPixel(origin.x.toInt() + x, origin.y.toInt() + y) == accent }
        }
    }

    @Test
    fun theOnlyRedInATypingPillIsItsMark() {
        show {
            V2AskPill(Modifier.width(300.dp).testTag("pill"), mode = V2AskPillMode.Typing, query = "ch", showEnter = false)
        }
        val red = redColumns()
        assertTrue("the mark's centre is red", red.isNotEmpty())
        assertTrue("the cursor is ink, not red: $red", red.all { it < 60 })
    }

    @Test
    fun theMarkGivesItsRedToEnter() {
        show {
            V2AskPill(Modifier.width(300.dp).testTag("pill"), mode = V2AskPillMode.Typing, query = "ch", showEnter = true)
        }
        val red = redColumns()
        assertTrue("Enter is red", red.isNotEmpty())
        assertTrue("and nothing else is: $red", red.all { it > 240 })
    }

    @Test
    fun aPressedPillShrinksWithItsPlate() {
        show { V2AskPill(Modifier.width(300.dp).testTag("pill"), onPillClick = {}, contentDescription = "Search") }
        fun edge(): Int {
            val origin = rule.onNodeWithTag("pill").fetchSemanticsNode().positionInWindow
            return picture().getPixel(origin.x.toInt(), origin.y.toInt() + 30)
        }
        assertNotEquals("the plate's start edge", nothing, edge())

        rule.onNodeWithTag("pill").performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(300)
        assertEquals("the plate has drawn in from its edge", nothing, edge())
        rule.onNodeWithTag("pill").performTouchInput { up() }
    }

    @Test
    fun aCirclesPlateFadesOverWhenItIsSelected() {
        val selected = mutableStateOf(false)
        show {
            V2AppCircle(Modifier.testTag("circle"), selected = selected.value, onClick = {}) { Box(Modifier.size(1.dp)) }
        }
        fun plate(): Int {
            val origin = rule.onNodeWithTag("circle").fetchSemanticsNode().positionInWindow
            return picture().getPixel(origin.x.toInt() + 32, origin.y.toInt() + 12)
        }
        assertEquals(tile, plate())

        selected.value = true
        Snapshot.sendApplyNotifications()
        repeat(4) { rule.mainClock.advanceTimeByFrame() }
        val midway = plate()
        assertTrue("part way over", midway != tile && midway != inverse)

        rule.mainClock.advanceTimeBy(1000)
        assertEquals(inverse, plate())
    }

    @Test
    fun aSlidersOuterDotsReachItsEdges() {
        show { V2DotSlider(value = 1f, modifier = Modifier.width(300.dp).testTag("slider"), onValueChange = {}) }
        val origin = rule.onNodeWithTag("slider").fetchSemanticsNode().positionInWindow
        val bitmap = picture()
        val lit = (0 until 300).filter { x -> bitmap.getPixel(origin.x.toInt() + x, origin.y.toInt() + 24) != nothing }
        assertTrue("starts at the edge, was ${lit.first()}", lit.first() <= 1)
        assertTrue("ends at the edge, was ${lit.last()}", lit.last() >= 298)
    }
}
