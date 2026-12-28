package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.IntSize
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.V2Surface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Home's small marks: the notification badge arriving on an icon, and the page dots under a finger. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class HomeMarksTest {
    @get:Rule
    val rule = createComposeRule()

    private var count by mutableIntStateOf(0)
    private var position by mutableFloatStateOf(0f)

    private fun show(content: @Composable () -> Unit) {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) { content() }
            }
        }
        frame()
    }

    private fun step(ms: Long) {
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(ms)
    }

    private fun frame() = step(16)

    private fun badgeShown(): Boolean =
        rule.onAllNodes(hasContentDescription("notification", substring = true)).fetchSemanticsNodes().isNotEmpty()

    /** The columns of the screen's middle row that are lit, as runs of neighbours. */
    private fun litRuns(): List<IntRange> {
        val pixels = rule.onRoot().captureToImage().toPixelMap()
        val y = pixels.height / 2
        val lit = (0 until pixels.width).filter { x -> pixels[x, y].luminance() > 0.02f }
        return lit.fold(emptyList()) { runs, x ->
            if (runs.isNotEmpty() && x == runs.last().last + 1) runs.dropLast(1) + listOf(runs.last().first..x) else runs + listOf(x..x)
        }
    }

    private fun widthOf(run: IntRange): Int = run.last - run.first + 1

    /** The badge's drawn size: the box around every lit pixel. */
    private fun badgeSize(): IntSize {
        val pixels = rule.onRoot().captureToImage().toPixelMap()
        val columns = mutableSetOf<Int>()
        val rows = mutableSetOf<Int>()
        for (y in 0 until pixels.height) {
            for (x in 0 until pixels.width) {
                if (pixels[x, y].luminance() > 0.02f) {
                    columns += x
                    rows += y
                }
            }
        }
        if (columns.isEmpty()) return IntSize.Zero
        return IntSize(columns.max() - columns.min() + 1, rows.max() - rows.min() + 1)
    }

    private fun drawnBadge(): Int = badgeSize().width

    @Test
    fun aBadgeAlreadyThereIsDrawnWholeAtOnce() {
        count = 3
        show { IconBadge(count) }
        val first = drawnBadge()
        step(600)
        assertEquals("nothing pops when the icon appears", drawnBadge(), first)
    }

    @Test
    fun oneDigitIsACircleAndTwoAPill() {
        count = 3
        show { IconBadge(count) }
        val one = badgeSize()
        assertEquals(one.height, one.width)
        count = 12
        frame()
        val two = badgeSize()
        assertTrue("$two", two.width > two.height)
    }

    @Test
    fun aBadgeComesAndGoesInOneFrame() {
        show { IconBadge(count) }
        assertTrue(!badgeShown())
        repeat(2) {
            count = 1
            frame()
            val first = drawnBadge()
            step(600)
            assertTrue("drawn", first > 0)
            assertEquals("whole at once", drawnBadge(), first)
            count = 0
            frame()
            assertTrue(!badgeShown())
        }
    }

    @Test
    fun theWideDotMovesWithTheFinger() {
        count = 3
        show { HomePageDots(count = count, position = { position }, label = "Page 1 of 3") }
        assertEquals(listOf(16, 6, 6), litRuns().map(::widthOf))
        position = 0.5f
        frame()
        assertEquals("halfway between two pages", listOf(11, 11, 6), litRuns().map(::widthOf))
        position = 2f
        frame()
        assertEquals(listOf(6, 6, 16), litRuns().map(::widthOf))
    }

    private fun dots(): Rect? = rule.onAllNodesWithTag("home_page_dots").fetchSemanticsNodes().singleOrNull()?.boundsInRoot

    @Test
    fun theDotsShowOnlyWhileThePagesMoveAndAMomentAfter() {
        count = 3
        var moving by mutableStateOf(false)
        show {
            HomePageDots(
                count = count,
                position = { position },
                label = "Page 1 of 3",
                shown = rememberShownWhileMoving { moving },
            )
        }
        step(1000)
        assertEquals("nothing at rest", emptyList<IntRange>(), litRuns())
        val place = dots()
        assertTrue("TalkBack still finds the page", place != null)

        moving = true
        step(200)
        val swiping = litRuns()
        assertEquals(listOf(16, 6, 6), swiping.map(::widthOf))
        moving = false
        step(500)
        assertEquals("they linger", swiping, litRuns())

        // The next swipe starts before they have gone: they stay, and the wait starts over.
        moving = true
        step(300)
        assertEquals(swiping, litRuns())
        moving = false
        step(500)
        assertEquals(swiping, litRuns())
        step(400)
        assertEquals("then leave", emptyList<IntRange>(), litRuns())
        assertEquals("and moved nothing", place, dots())
    }

    @Test
    fun aFlickThatIsOverAtOnceStillShowsTheDotsWhole() {
        count = 3
        var moving by mutableStateOf(false)
        show {
            HomePageDots(count = count, position = { position }, label = "Page 1 of 3", shown = rememberShownWhileMoving { moving })
        }
        moving = true
        frame()
        moving = false
        step(200)
        assertEquals(listOf(16, 6, 6), litRuns().map(::widthOf))
        step(800)
        assertEquals(emptyList<IntRange>(), litRuns())
    }

    @Test
    fun aPageAddedOrRemovedChangesTheDotsInOneFrame() {
        count = 1
        show { HomePageDots(count = count, position = { position }, label = "Page 1 of 2") }
        assertEquals("one page needs none", null, dots())
        count = 2
        frame()
        assertEquals(listOf(16, 6), litRuns().map(::widthOf))
        assertEquals(28f, checkNotNull(dots()).width, 0f)
        count = 3
        frame()
        assertEquals(listOf(16, 6, 6), litRuns().map(::widthOf))
        assertEquals(40f, checkNotNull(dots()).width, 0f)
        count = 1
        frame()
        assertEquals(null, dots())
    }
}
