package com.vijayabaskar.nlauncher.ui.home.builtin

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.NLauncherHomeTheme
import com.vijayabaskar.nlauncher.theme.WallpaperTone
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The widget as Home places it, with its real service and stored settings. On a fresh install
 * online results are off, so it says weather is off and sends nothing.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WeatherWidgetTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun aFreshInstallShowsWeatherOff() {
        composeRule.setContent {
            NLauncherHomeTheme(ThemeSettings(), WallpaperTone.Dark) {
                WeatherWidget(Modifier.size(200.dp), spanW = 2, spanH = 2)
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTextCount("Weather is off") > 0
        }
        composeRule.onNodeWithText("Weather is off").assertIsDisplayed()
    }

    private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onAllNodesWithTextCount(text: String): Int =
        onAllNodes(androidx.compose.ui.test.hasText(text)).fetchSemanticsNodes().size
}
