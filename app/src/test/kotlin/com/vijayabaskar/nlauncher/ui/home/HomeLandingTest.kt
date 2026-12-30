package com.vijayabaskar.nlauncher.ui.home

import android.content.ContentResolver
import android.provider.Settings
import androidx.compose.ui.test.junit4.createComposeRule
import com.vijayabaskar.nlauncher.homegrid.HomeItemKey
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class HomeLandingTest {
    @get:Rule
    val rule = createComposeRule()

    private lateinit var resolver: ContentResolver
    private var previousScale = 1f
    private val landing = HomeLanding()
    private val icon = HomeItemKey.App("com.example.mail")
    private val other = HomeItemKey.App("com.example.maps")

    @Before
    fun rememberScale() {
        resolver = RuntimeEnvironment.getApplication().contentResolver
        previousScale = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        setAnimatorScale(1f)
    }

    @After
    fun restoreScale() = setAnimatorScale(previousScale)

    private fun setAnimatorScale(scale: Float) {
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, scale)
    }

    private fun show() {
        rule.setContent { HomeLandingEffect(landing) }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
    }

    private fun play(key: HomeItemKey) {
        rule.runOnUiThread { landing.play(key) }
        rule.waitForIdle()
    }

    private fun frame() {
        rule.mainClock.advanceTimeByFrame()
        rule.waitForIdle()
    }

    @Test
    fun theIconPopsFromSmallAndHomeSettlesFromItsZoomThenBothRest() {
        show()
        play(icon)
        assertEquals(LandingHomeStartScale, landing.homeScale(), 0.001f)
        assertEquals(LandingIconStartScale, landing.iconScale(icon), 0.001f)
        assertEquals("only the launched icon pops", 1f, landing.iconScale(other), 0.001f)

        repeat(3) { frame() }
        assertTrue("zooming in settles toward 1: ${landing.homeScale()}", landing.homeScale() in 1f..LandingHomeStartScale)
        assertTrue("the icon grows toward 1: ${landing.iconScale(icon)}", landing.iconScale(icon) in LandingIconStartScale..1f)

        rule.mainClock.advanceTimeBy(1_500)
        rule.waitForIdle()
        assertNull(landing.arrival)
        assertEquals(1f, landing.homeScale(), 0f)
        assertEquals(1f, landing.iconScale(icon), 0f)
    }

    @Test
    fun withAnimationsOffItSnapsToRestWithoutPlaying() {
        setAnimatorScale(0f)
        show()
        play(icon)
        repeat(3) { frame() }
        assertNull(landing.arrival)
        assertEquals(1f, landing.homeScale(), 0f)
        assertEquals(1f, landing.iconScale(icon), 0f)
    }

    @Test
    fun cuttingPartWayStopsAtRestAtOnce() {
        show()
        play(icon)
        repeat(3) { frame() }
        rule.runOnUiThread { landing.cut() }
        assertNull(landing.arrival)
        assertEquals(1f, landing.homeScale(), 0f)
        assertEquals(1f, landing.iconScale(icon), 0f)
    }

    @Test
    fun aNewLandingTakesOverFromTheOldIcon() {
        show()
        play(icon)
        repeat(3) { frame() }
        play(other)
        assertEquals(1f, landing.iconScale(icon), 0f)
        assertEquals(LandingIconStartScale, landing.iconScale(other), 0.001f)
        rule.mainClock.advanceTimeBy(1_500)
        rule.waitForIdle()
        assertNull(landing.arrival)
    }
}
