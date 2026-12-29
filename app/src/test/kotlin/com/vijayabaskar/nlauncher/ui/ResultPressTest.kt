package com.vijayabaskar.nlauncher.ui

import android.view.ViewConfiguration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.settingsearch.LauncherSettingsSection
import com.vijayabaskar.nlauncher.settingsearch.SettingCategory
import com.vijayabaskar.nlauncher.settingsearch.SettingDestination
import com.vijayabaskar.nlauncher.settingsearch.SettingTarget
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

/** How a result answers a finger: a row fills and stays its size, a tile shrinks, and a long press never waits. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class ResultPressTest {
    @get:Rule
    val rule = createComposeRule()

    private val wifi = SettingResult(
        SettingDestination(
            id = "setting:wifi",
            title = "Wi-Fi",
            keywords = emptyList(),
            target = SettingTarget.Launcher(LauncherSettingsSection.Search),
            category = SettingCategory.Network,
        ),
    )

    private val icons = RowIcons(cached = { _, _ -> null }, lastShown = { null }, load = { _, _ -> null })

    /** Half the screen wide, so nothing it grows into is cut off by the root. */
    private fun show(content: @Composable () -> Unit) {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Box(Modifier.width(200.dp)) { content() }
                }
            }
        }
        rule.mainClock.advanceTimeByFrame()
    }

    private fun showRow(onLaunch: () -> Unit = {}, onShowActions: () -> Unit = {}) = show {
        ProductionResultRow(
            result = wifi,
            isHighlighted = false,
            topHit = false,
            icons = icons,
            iconStyleKey = 0,
            badgeCount = 0,
            onLaunch = { _, _ -> onLaunch() },
            onShowActions = { onShowActions() },
        )
    }

    private fun showTile(onShowActions: () -> Unit = {}) = show {
        SearchGridLine(
            results = listOf(wifi),
            columns = 1,
            icons = icons,
            iconStyleKey = 0,
            badgeCount = { 0 },
            onLaunch = { _, _ -> },
            onShowActions = { onShowActions() },
        )
    }

    private fun shownWidth(): Float = rule.onNodeWithText("Wi-Fi").fetchSemanticsNode().boundsInRoot.width

    /** Holds a finger on the result until [shown] turns true, and returns how long that took. */
    private fun holdUntil(shown: () -> Boolean): Long {
        rule.onNodeWithText("Wi-Fi").performTouchInput { down(center) }
        val start = rule.mainClock.currentTime
        while (!shown() && rule.mainClock.currentTime - start < 2_000L) rule.mainClock.advanceTimeByFrame()
        return rule.mainClock.currentTime - start
    }

    private fun assertActionsDidNotWait(heldMs: Long) {
        val limit = ViewConfiguration.getLongPressTimeout() + 2 * FrameMs
        assertTrue("actions must open when the hold is recognised; took $heldMs ms", heldMs <= limit)
    }

    @Test
    fun aPressedRowKeepsItsSize() {
        showRow()
        val rest = shownWidth()
        rule.onNodeWithText("Wi-Fi").performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(200)
        assertEquals("a row is as wide as its list, so its press is a fill", rest, shownWidth(), 0.01f)
    }

    @Test
    fun aPressedGridTileShrinks() {
        showTile()
        val rest = shownWidth()
        rule.onNodeWithText("Wi-Fi").performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(200)
        assertTrue("a tile stands alone, so its press is a scale", shownWidth() < rest)
    }

    @Test
    fun aLongPressOnARowOpensItsActionsAtOnceAndTheRowStaysPut() {
        var actions = 0
        var launches = 0
        showRow(onLaunch = { launches++ }, onShowActions = { actions++ })
        val rest = shownWidth()
        assertActionsDidNotWait(holdUntil { actions > 0 })
        repeat(20) {
            rule.mainClock.advanceTimeByFrame()
            assertEquals("the sheet covers it, so it does not lift", rest, shownWidth(), 0f)
        }
        rule.onNodeWithText("Wi-Fi").performTouchInput { up() }
        rule.mainClock.advanceTimeByFrame()
        assertEquals(1, actions)
        assertEquals("a long press is not a tap", 0, launches)
    }

    @Test
    fun aLongPressOnAGridTileOpensItsActionsAtOnce() {
        var actions = 0
        showTile(onShowActions = { actions++ })
        assertActionsDidNotWait(holdUntil { actions > 0 })
        assertEquals(1, actions)
    }

    private companion object {
        const val FrameMs = 16
    }
}
