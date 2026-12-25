package com.vijayabaskar.nlauncher.ui.home.clock

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.NLauncherHomeTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.WallpaperTone
import com.vijayabaskar.nlauncher.ui.home.rememberClockTime
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.ZoneId
import java.time.ZonedDateTime

/** The dot clock as its minute changes, read from the pixels at the middle of each dot. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DotClockTest {
    @get:Rule
    val rule = createComposeRule()

    private val time = mutableStateOf("12:43")
    private lateinit var view: View

    private fun show() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            view = LocalView.current
            NLauncherHomeTheme(ThemeSettings(mode = ThemeMode.Dark), WallpaperTone.Dark) {
                Box(Modifier.size(FigureWidth.dp, FigureHeight.dp).background(Color.Black)) { DotFigure(time.value) }
            }
        }
        rule.mainClock.advanceTimeBy(500)
    }

    /** Writes the time and announces it, which nothing else does while the clock is held, then runs one frame. */
    private fun changeTo(next: String) {
        rule.runOnUiThread {
            time.value = next
            Snapshot.sendApplyNotifications()
        }
        rule.mainClock.advanceTimeByFrame()
    }

    private fun pixels(): IntArray {
        val bitmap = Bitmap.createBitmap(FigureWidth, FigureHeight, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { view.draw(Canvas(bitmap)) }
        return IntArray(FigureWidth * FigureHeight).also {
            bitmap.getPixels(it, 0, FigureWidth, 0, 0, FigureWidth, FigureHeight)
        }
    }

    /** How lit the dot at [column] of the last digit is, from its colour between unlit and lit. */
    private fun levelOf(column: Int, row: Int): Float {
        val x = ((LastDigitColumn + column + 0.5f) * Pitch).toInt()
        val y = ((row + 0.5f) * Pitch).toInt()
        val shade = pixels()[y * FigureWidth + x] and 0xFF
        return (shade - UnlitShade) / (LitShade - UnlitShade)
    }

    private fun assertLevel(expected: Float, column: Int, row: Int) =
        assertEquals("dot $column of row $row", expected, levelOf(column, row), 0.03f)

    // From 3 to 4, row 0 has dot 1 going out and dot 0 coming on, row 3 has 0 coming on, and row 6
    // has 1 going out.

    @Test
    fun `a new minute is whole in one frame`() {
        show()
        assertLevel(1f, column = 1, row = 0)
        assertLevel(1f, column = 1, row = 6)

        changeTo("12:44")
        assertLevel(0f, column = 1, row = 0)
        assertLevel(1f, column = 0, row = 0)
        assertLevel(1f, column = 0, row = 3)
        assertLevel(0f, column = 1, row = 6)
        val first = pixels()
        rule.mainClock.advanceTimeBy(500)
        assertArrayEquals("nothing moves after it", first, pixels())
    }

    @Test
    fun `nothing is redrawn between minutes`() {
        show()
        // Drawing clears the dirty mark, so it says whether anything was invalidated since.
        pixels()
        assertFalse(view.isDirty)
        changeTo("12:44")
        assertTrue("a new minute should invalidate the figure", view.isDirty)
        pixels()
        var writes = 0
        val observer = Snapshot.registerApplyObserver { changed, _ -> writes += changed.size }
        try {
            rule.mainClock.advanceTimeBy(59_000)
        } finally {
            observer.dispose()
        }
        assertFalse(view.isDirty)
        assertEquals(0, writes)
    }

    @Test
    fun `a tick, a set clock and a new time zone each bring the time`() {
        val evening = ZonedDateTime.of(2026, 12, 17, 18, 45, 0, 0, ZoneId.of("UTC"))
        var clock = evening
        lateinit var shown: ZonedDateTime
        rule.setContent { shown = rememberClockTime(LocalContext.current) { clock } }
        rule.waitForIdle()
        assertEquals(evening, shown)

        val changes = listOf(
            Intent.ACTION_TIME_TICK to evening.plusMinutes(1),
            Intent.ACTION_TIME_CHANGED to evening.plusHours(3),
            Intent.ACTION_TIMEZONE_CHANGED to evening.withZoneSameInstant(ZoneId.of("Asia/Kolkata")),
        )
        for ((action, next) in changes) {
            clock = next
            RuntimeEnvironment.getApplication().sendBroadcast(Intent(action))
            rule.waitForIdle()
            assertEquals(action, next, shown)
        }
    }

    @Test
    fun `a hidden launcher hears no ticks and shows the right time as it returns`() {
        val owner = object : LifecycleOwner {
            val registry = LifecycleRegistry(this)
            override val lifecycle: Lifecycle get() = registry
        }
        val evening = ZonedDateTime.of(2026, 12, 17, 18, 45, 0, 0, ZoneId.of("UTC"))
        var clock = evening
        lateinit var shown: ZonedDateTime
        rule.runOnUiThread { owner.registry.currentState = Lifecycle.State.RESUMED }
        rule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                shown = rememberClockTime(LocalContext.current) { clock }
            }
        }
        rule.waitForIdle()

        rule.runOnUiThread { owner.registry.currentState = Lifecycle.State.CREATED }
        clock = evening.plusHours(2)
        RuntimeEnvironment.getApplication().sendBroadcast(Intent(Intent.ACTION_TIME_TICK))
        rule.waitForIdle()
        assertEquals(evening, shown)

        rule.runOnUiThread { owner.registry.currentState = Lifecycle.State.STARTED }
        rule.waitForIdle()
        assertEquals(clock, shown)
    }

    private companion object {
        /** The largest pitch, in pixels at this density; the box leaves room for it. */
        const val Pitch = 13
        const val FigureWidth = 25 * Pitch
        const val FigureHeight = 7 * Pitch
        const val LastDigitColumn = 20

        /** Home's unlit and lit dot on black, in 0 to 255. */
        const val UnlitShade = 25.5f
        const val LitShade = 247f
    }
}
