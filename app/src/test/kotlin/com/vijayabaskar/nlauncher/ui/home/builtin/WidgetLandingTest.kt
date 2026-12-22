package com.vijayabaskar.nlauncher.ui.home.builtin

import android.content.ContentResolver
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.settings.PlacedWidget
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
import org.robolectric.annotation.GraphicsMode

/** A widget picked in the picker: Home turns to its page, then it comes in there, once. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class WidgetLandingTest {
    @get:Rule
    val rule = createComposeRule()

    private lateinit var resolver: ContentResolver
    private var previousScale = 1f
    private val landing = WidgetLanding()
    private var widgets by mutableStateOf(listOf(widget(1)))
    private var settledPage by mutableIntStateOf(0)
    private var isHomeShown by mutableStateOf(true)
    private val shownPages = mutableListOf<Int>()
    private val haptics = mutableListOf<HapticFeedbackType>()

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

    private fun widget(id: Int, page: Int = 0) = PlacedWidget(appWidgetId = id, provider = "p/.W", page = page)

    /** Every widget as a white square on black, so its middle pixel is its opacity. */
    private fun setHome() {
        rule.setContent {
            CompositionLocalProvider(
                LocalHapticFeedback provides object : HapticFeedback {
                    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                        haptics += hapticFeedbackType
                    }
                },
            ) {
                Column(Modifier.fillMaxSize().background(Color.Black)) {
                    if (isHomeShown) {
                        WidgetLandingEffect(landing, widgets, settledPage = { settledPage }, onShowPage = { page -> shownPages += page })
                        widgets.forEach { placed ->
                            Box(Modifier.size(100.dp).testTag("widget${placed.appWidgetId}")) {
                                Box(Modifier.fillMaxSize().widgetLanding(landing, placed.appWidgetId).background(Color.White))
                            }
                        }
                    }
                }
            }
        }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
    }

    private fun opacity(id: Int): Float {
        val pixels = rule.onNodeWithTag("widget$id").captureToImage().toPixelMap()
        return pixels[pixels.width / 2, pixels.height / 2].red
    }

    private fun change(write: () -> Unit) {
        rule.runOnUiThread(write)
        rule.waitForIdle()
        // One frame places the widget and finds it, the next starts its landing.
        repeat(2) {
            rule.mainClock.advanceTimeByFrame()
            rule.waitForIdle()
        }
    }

    @Test
    fun aPickedWidgetFadesInWhereItLandsWithOneHaptic() {
        setHome()
        landing.expect(widgets)
        change { widgets = widgets + widget(2) }
        assertTrue("just placed: ${opacity(2)}", opacity(2) < 0.5f)
        assertEquals("the others stay", 1f, opacity(1), 0.01f)
        rule.mainClock.advanceTimeBy(60)
        val partWay = opacity(2)
        assertTrue("part way: $partWay", partWay in 0.05f..0.99f)
        rule.mainClock.advanceTimeBy(300)
        assertEquals(1f, opacity(2), 0.01f)
        assertEquals(listOf(HapticFeedbackType.Confirm), haptics)
        assertEquals("already on its page", emptyList<Int>(), shownPages)
        assertNull(landing.arrival)
    }

    @Test
    fun onAnotherPageItWaitsHiddenForHomeToGetThere() {
        setHome()
        landing.expect(widgets)
        change { widgets = widgets + widget(2, page = 3) }
        rule.mainClock.advanceTimeBy(400)
        assertEquals(listOf(3), shownPages)
        assertEquals("hidden until the page shows", 0f, opacity(2), 0.01f)
        assertEquals(emptyList<HapticFeedbackType>(), haptics)
        change { settledPage = 3 }
        rule.mainClock.advanceTimeBy(300)
        assertEquals(1f, opacity(2), 0.01f)
        assertEquals(1, haptics.size)
    }

    @Test
    fun aPageThatNeverSettlesDoesNotKeepItHidden() {
        setHome()
        landing.expect(widgets)
        change { widgets = widgets + widget(2, page = 3) }
        rule.mainClock.advanceTimeBy(1_500)
        assertEquals(1f, opacity(2), 0.01f)
    }

    @Test
    fun leavingHomePartWayLeavesTheWidgetShown() {
        setHome()
        landing.expect(widgets)
        change { widgets = widgets + widget(2) }
        rule.mainClock.advanceTimeBy(48)
        change { isHomeShown = false }
        change { isHomeShown = true }
        assertEquals(1f, opacity(2), 0.01f)
        assertNull(landing.arrival)
    }

    @Test
    fun aSecondPickTakesOverAndTheFirstWidgetShows() {
        setHome()
        landing.expect(widgets)
        change { widgets = widgets + widget(2) }
        rule.mainClock.advanceTimeBy(48)
        landing.expect(widgets)
        change { widgets = widgets + widget(3) }
        assertEquals(1f, opacity(2), 0.01f)
        assertTrue(opacity(3) < 0.5f)
        rule.mainClock.advanceTimeBy(300)
        assertEquals(1f, opacity(3), 0.01f)
    }

    @Test
    fun withAnimationsOffItIsThereAtOnceAndStillFelt() {
        setAnimatorScale(0f)
        setHome()
        landing.expect(widgets)
        change { widgets = widgets + widget(2) }
        rule.mainClock.advanceTimeByFrame()
        assertEquals(1f, opacity(2), 0.01f)
        assertEquals(1, haptics.size)
    }

    @Test
    fun afterARefusedPickTheNextWidgetJustShows() {
        setHome()
        landing.expect(widgets)
        landing.cancel()
        change { widgets = widgets + widget(2, page = 3) }
        assertEquals(1f, opacity(2), 0.01f)
        assertEquals(emptyList<Int>(), shownPages)
        assertEquals(emptyList<HapticFeedbackType>(), haptics)
    }

    @Test
    fun aWidgetNobodyPickedOrAWholeRestoreJustShows() {
        setHome()
        change { widgets = widgets + widget(2) }
        assertEquals(1f, opacity(2), 0.01f)
        landing.expect(widgets)
        change { widgets = widgets + widget(3) + widget(4) }
        assertEquals(1f, opacity(3), 0.01f)
        assertEquals(1f, opacity(4), 0.01f)
        assertEquals(emptyList<HapticFeedbackType>(), haptics)
    }
}
