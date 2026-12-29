package com.vijayabaskar.nlauncher.ui.home.builtin

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.settings.WidgetFace
import com.vijayabaskar.nlauncher.theme.NLauncherHomeTheme
import com.vijayabaskar.nlauncher.theme.WallpaperTone
import com.vijayabaskar.nlauncher.weather.HourForecast
import com.vijayabaskar.nlauncher.weather.TemperatureUnit
import com.vijayabaskar.nlauncher.weather.WeatherCell
import com.vijayabaskar.nlauncher.weather.WeatherCondition
import com.vijayabaskar.nlauncher.weather.WeatherGlyph
import com.vijayabaskar.nlauncher.weather.WeatherNow
import com.vijayabaskar.nlauncher.weather.WeatherReport
import com.vijayabaskar.nlauncher.weather.WeatherSymbol
import com.vijayabaskar.nlauncher.weather.WeatherWidgetState
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import org.junit.Assert.assertEquals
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

    @Test
    fun `tapping opens the forecast while swiping up cycles to the next hours`() {
        val now = Instant.parse("2026-12-20T10:00:00Z")
        val symbol = WeatherSymbol(WeatherCondition.PartlyCloudy, WeatherGlyph.PartSun)
        val report = WeatherReport(
            now = WeatherNow(now, 21.0, symbol),
            todayHighC = 24.0,
            todayLowC = 16.0,
            hours = (1..4).map { step ->
                HourForecast(now.plusSeconds(step * 3600L), 20.0 - step, symbol)
            },
            days = emptyList(),
        )
        val state = WeatherWidgetState.Ready(report, WeatherCell.of(51.51, -0.13), placeName = null, age = null)
        val face = mutableStateOf(WidgetFace.WeatherNow)
        var opened = 0
        val format = WeatherFormat(Locale.UK, ZoneId.of("UTC"), is24Hour = true)
        composeRule.setContent {
            NLauncherHomeTheme(ThemeSettings(), WallpaperTone.Dark) {
                Box(Modifier.size(176.dp).testTag("weather")) {
                    WeatherWidgetContent(
                        state = state,
                        unit = TemperatureUnit.Celsius,
                        spanW = 2,
                        spanH = 2,
                        format = format,
                        actions = WeatherActions(onOpen = { opened++ }),
                        face = face.value,
                        onCycleFace = {
                            face.value = if (face.value == WidgetFace.WeatherNow) WidgetFace.WeatherHours else WidgetFace.WeatherNow
                        },
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("weather").performTouchInput { click() }
        composeRule.waitForIdle()
        assertEquals(1, opened)
        assertEquals(WidgetFace.WeatherNow, face.value)

        composeRule.onNodeWithTag("weather").performTouchInput { swipeUp() }
        composeRule.waitForIdle()
        assertEquals(WidgetFace.WeatherHours, face.value)
        assertEquals(1, opened)
    }
}
