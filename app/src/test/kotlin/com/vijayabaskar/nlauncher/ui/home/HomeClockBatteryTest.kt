package com.vijayabaskar.nlauncher.ui.home

import android.content.Intent
import android.os.BatteryManager
import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.settings.ClockFace
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.NLauncherHomeTheme
import com.vijayabaskar.nlauncher.theme.WallpaperTone
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** The clock follows the battery while Home is in front, and only then. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class HomeClockBatteryTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val showBattery = mutableStateOf(true)
    private val isShowing = mutableStateOf(true)

    @Suppress("DEPRECATION")
    private fun batteryIs(percent: Int, status: Int = BatteryManager.BATTERY_STATUS_DISCHARGING) {
        RuntimeEnvironment.getApplication().sendStickyBroadcast(
            Intent(Intent.ACTION_BATTERY_CHANGED)
                .putExtra(BatteryManager.EXTRA_LEVEL, percent)
                .putExtra(BatteryManager.EXTRA_SCALE, 100)
                .putExtra(BatteryManager.EXTRA_STATUS, status),
        )
        rule.waitForIdle()
    }

    private fun setClock() = rule.setContent {
        NLauncherHomeTheme(ThemeSettings(), WallpaperTone.Dark) {
            HomeClock(
                face = ClockFace.DotDigital,
                showNextAlarm = false,
                rowHeight = 120.dp,
                showBattery = showBattery.value,
                isShowing = { isShowing.value },
            )
        }
    }

    private fun assertSpoken(text: String) = rule.onNode(hasContentDescription(text, substring = true)).assertExists()

    private fun assertNotSpoken(text: String) = rule.onNode(hasContentDescription(text, substring = true)).assertDoesNotExist()

    @Test
    fun `the level shows at once and follows a change`() {
        batteryIs(82)
        setClock()
        assertSpoken("battery 82 percent")
        assertNotSpoken("charging")

        batteryIs(83, BatteryManager.BATTERY_STATUS_CHARGING)
        assertSpoken("battery 83 percent, charging")
    }

    @Test
    fun `behind Search the clock stops listening, and catches up when Home is back`() {
        batteryIs(82)
        setClock()
        isShowing.value = false
        rule.waitForIdle()

        batteryIs(40)
        assertSpoken("battery 82 percent")

        isShowing.value = true
        rule.waitForIdle()
        assertSpoken("battery 40 percent")
    }

    @Test
    fun `switched off, the clock says nothing about the battery`() {
        showBattery.value = false
        batteryIs(82)
        setClock()
        assertNotSpoken("battery")
    }
}
