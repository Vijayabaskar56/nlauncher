package com.vijayabaskar.nlauncher.ui.home.clock

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.provider.Settings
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
import com.vijayabaskar.nlauncher.ui.home.ClockReading
import com.vijayabaskar.nlauncher.ui.home.LocalClockMotionAllowed
import com.vijayabaskar.nlauncher.ui.home.rememberClockMotionAllowed
import com.vijayabaskar.nlauncher.ui.home.rememberClockReading
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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

/** The minute turn on screen, read from the pixels at the middle of each dot. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MinuteTurnMotionTest {
    @get:Rule
    val rule = createComposeRule()

    private val time = mutableStateOf("12:43")
    private val turnedTo = mutableStateOf<Long?>(null)
    private val allowed = mutableStateOf(true)
    private lateinit var view: View

    private fun show() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            view = LocalView.current
            NLauncherHomeTheme(ThemeSettings(mode = ThemeMode.Dark), WallpaperTone.Dark) {
                Box(Modifier.size(FigureWidth.dp, FigureHeight.dp).background(Color.Black)) {
                    DotFigure(
                        time = time.value,
                        turnedTo = turnedTo.value,
                        motionAllowed = { allowed.value },
                    )
                }
            }
        }
        rule.mainClock.advanceTimeBy(500)
    }

    /** Writes state and announces it, which nothing else does while the clock is held. */
    private fun change(write: () -> Unit) = rule.runOnUiThread {
        write()
        Snapshot.sendApplyNotifications()
    }

    /** Changes the time as the tick of [minute] does and steps to the first frame of the turn. */
    private fun tick(to: String, minute: Long) {
        change {
            time.value = to
            turnedTo.value = minute
        }
        // One frame composes the new time, the next starts its clock.
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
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

    // From 3 to 4, row 0 has dots 1 and 2 going out and 0 coming on, row 3 has 0 coming on, and
    // row 6 has 1 going out.

    @Test
    fun `the old figure holds until the turn starts`() {
        show()
        tick("12:44", minute = 1)
        assertLevel(1f, column = 1, row = 0)
        assertLevel(0f, column = 0, row = 0)
        assertLevel(1f, column = 1, row = 6)
    }

    @Test
    fun `at 33 ms only the top rows have moved`() {
        show()
        tick("12:44", minute = 1)
        rule.mainClock.advanceTimeBy(32)
        assertLevel(0.13f, column = 1, row = 0)
        assertLevel(0.69f, column = 0, row = 0)
        assertLevel(0f, column = 0, row = 3)
        assertLevel(1f, column = 1, row = 6)
    }

    @Test
    fun `at 80 ms the middle is changing and the bottom has begun`() {
        show()
        tick("12:44", minute = 1)
        rule.mainClock.advanceTimeBy(80)
        assertLevel(0f, column = 1, row = 0)
        assertLevel(0.97f, column = 0, row = 0)
        assertLevel(0.79f, column = 0, row = 3)
        assertLevel(0.91f, column = 1, row = 6)
    }

    @Test
    fun `at 160 ms the top and middle are done`() {
        show()
        tick("12:44", minute = 1)
        rule.mainClock.advanceTimeBy(160)
        assertLevel(1f, column = 0, row = 0)
        assertLevel(1f, column = 0, row = 3)
        assertLevel(0f, column = 1, row = 6)
    }

    @Test
    fun `a settled turn leaves the same pixels as a snap`() {
        show()
        tick("12:44", minute = 1)
        rule.mainClock.advanceTimeBy(300)
        val turned = pixels()
        change {
            turnedTo.value = null
            time.value = "12:43"
        }
        rule.mainClock.advanceTimeByFrame()
        change { time.value = "12:44" }
        rule.mainClock.advanceTimeByFrame()
        assertArrayEquals(pixels(), turned)
    }

    @Test
    fun `another minute midway carries on from the dots on screen`() {
        show()
        tick("12:44", minute = 1)
        rule.mainClock.advanceTimeBy(80)
        // A 5 lights that dot again. The first turn plays one more frame before the new time composes.
        tick("12:45", minute = 2)
        val caught = dotLevel(from = 1f, lit = false, row = 6, elapsedMs = 96f)
        assertTrue("the bottom row should be part way, was $caught", caught > 0.1f && caught < 0.9f)
        assertLevel(caught, column = 1, row = 6)
        // It waits for its row's turn, then goes up from there.
        rule.mainClock.advanceTimeBy(64)
        assertLevel(caught, column = 1, row = 6)
        rule.mainClock.advanceTimeBy(48)
        assertLevel(dotLevel(caught, lit = true, row = 6, elapsedMs = 112f), column = 1, row = 6)
        rule.mainClock.advanceTimeBy(300)
        assertLevel(1f, column = 1, row = 6)
    }

    @Test
    fun `a change that no tick brought snaps`() {
        show()
        change { time.value = "12:44" }
        rule.mainClock.advanceTimeByFrame()
        assertLevel(0f, column = 1, row = 6)
        assertLevel(1f, column = 0, row = 0)
    }

    @Test
    fun `with animations off the figure snaps`() {
        val resolver = RuntimeEnvironment.getApplication().contentResolver
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        try {
            show()
            change {
                time.value = "12:44"
                turnedTo.value = 1
            }
            rule.mainClock.advanceTimeByFrame()
            assertLevel(0f, column = 1, row = 6)
            assertLevel(1f, column = 0, row = 0)
        } finally {
            Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        }
    }

    @Test
    fun `a turn jumps to its end when Home stops being free`() {
        show()
        tick("12:44", minute = 1)
        rule.mainClock.advanceTimeBy(32)
        change { allowed.value = false }
        rule.mainClock.advanceTimeByFrame()
        assertLevel(0f, column = 1, row = 6)
        assertLevel(1f, column = 0, row = 3)
    }

    @Test
    fun `nothing is redrawn between minutes`() {
        show()
        tick("12:44", minute = 1)
        // Drawing clears the dirty mark, so it says whether anything was invalidated since.
        pixels()
        assertFalse(view.isDirty)
        rule.mainClock.advanceTimeByFrame()
        assertTrue("a frame of the turn should invalidate the figure", view.isDirty)
        rule.mainClock.advanceTimeBy(320)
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

    // The broadcasts that bring a new time.

    private val evening = ZonedDateTime.of(2026, 12, 17, 18, 45, 0, 0, ZoneId.of("UTC"))
    private var clock = evening
    private lateinit var reading: ClockReading

    private fun listen() {
        rule.setContent {
            reading = rememberClockReading(LocalContext.current, { allowed.value }, { clock })
        }
        rule.waitForIdle()
    }

    private fun broadcast(action: String, now: ZonedDateTime) {
        clock = now
        RuntimeEnvironment.getApplication().sendBroadcast(Intent(action))
        rule.waitForIdle()
        assertEquals(now, reading.now)
    }

    @Test
    fun `only a tick on a free Home turns the clock`() {
        listen()
        assertNull(reading.turnedTo)
        broadcast(Intent.ACTION_TIME_TICK, evening.plusMinutes(1))
        val first = reading.turnedTo
        assertNotNull(first)
        broadcast(Intent.ACTION_TIME_TICK, evening.plusMinutes(2))
        assertNotNull(reading.turnedTo)
        assertFalse(first == reading.turnedTo)
        broadcast(Intent.ACTION_TIME_CHANGED, evening.plusMinutes(3))
        assertNull(reading.turnedTo)
        broadcast(Intent.ACTION_TIMEZONE_CHANGED, evening.plusMinutes(4))
        assertNull(reading.turnedTo)
        allowed.value = false
        broadcast(Intent.ACTION_TIME_TICK, evening.plusMinutes(5))
        assertNull(reading.turnedTo)
    }

    @Test
    fun `the clock may move only while Home is resumed and free`() {
        val owner = object : LifecycleOwner {
            override val lifecycle = LifecycleRegistry(this)
        }
        lateinit var motionAllowed: () -> Boolean
        rule.setContent {
            CompositionLocalProvider(
                LocalLifecycleOwner provides owner,
                LocalClockMotionAllowed provides { allowed.value },
            ) { motionAllowed = rememberClockMotionAllowed() }
        }
        rule.runOnIdle {
            owner.lifecycle.currentState = Lifecycle.State.RESUMED
            assertTrue(motionAllowed())
            allowed.value = false
            assertFalse(motionAllowed())
            allowed.value = true
            owner.lifecycle.currentState = Lifecycle.State.STARTED
            assertFalse(motionAllowed())
        }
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
