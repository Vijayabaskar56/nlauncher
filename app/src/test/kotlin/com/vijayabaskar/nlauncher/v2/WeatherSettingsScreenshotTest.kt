package com.vijayabaskar.nlauncher.v2

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.TemperatureUnitChoice
import com.vijayabaskar.nlauncher.settings.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.settings.WeatherLocationMode
import com.vijayabaskar.nlauncher.settings.WeatherPlace
import com.vijayabaskar.nlauncher.settings.WeatherSettings
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.components.V2StatusBar
import com.vijayabaskar.nlauncher.ui.settings.SettingsSectionPage
import com.vijayabaskar.nlauncher.ui.settings.WeatherCityDialog
import com.vijayabaskar.nlauncher.ui.settings.WeatherSettingsSection
import com.vijayabaskar.nlauncher.weather.parseNominatimPlaces
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Settings → Home screen → Weather with online results on and off, and the city dialog with
 * search results, in each theme. Opt-in:
 * `./gradlew :app:recordRoborazziDebug --tests '*WeatherSettingsScreenshotTest*'`.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class WeatherSettingsScreenshotTest(private val theme: ThemeMode) {
    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun requireRecording() {
        assumeTrue(
            "Weather settings screenshots record only through recordRoborazziDebug",
            System.getProperty("roborazzi.test.record") == "true",
        )
    }

    private val suffix = theme.name.lowercase()
    private val city = WeatherSettings(
        locationMode = WeatherLocationMode.Manual,
        place = WeatherPlace("Springfield, United States", 39.8, -89.64),
        units = TemperatureUnitChoice.Auto,
    )

    @Composable
    private fun Page(weather: WeatherSettings, onlineResults: Boolean) {
        NLauncherTheme(ThemeSettings(mode = theme), surface = V2Surface.Page) {
            Column(Modifier.fillMaxSize().background(LauncherTheme.colors.bg)) {
                V2StatusBar()
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    SettingsSectionPage(title = "Home screen", onBack = {}) {
                        WeatherSettingsSection(home = HomeSettings(weather = weather), onlineResults = onlineResults, onHomeChange = {})
                    }
                }
            }
        }
    }

    @Test
    fun deviceOnline() = V2Screenshot.capture(composeRule, "weather-settings-device-$suffix") { Page(WeatherSettings(), onlineResults = true) }

    @Test
    fun cityOffline() = V2Screenshot.capture(composeRule, "weather-settings-city-offline-$suffix") { Page(city, onlineResults = false) }

    @Test
    fun cityDialogResults() {
        val matches = parseNominatimPlaces(javaClass.getResource("/weather/nominatim-springfield.json")!!.readText())
        composeRule.setContent {
            Page(city, onlineResults = true)
            NLauncherTheme(ThemeSettings(mode = theme), surface = V2Surface.Page) {
                WeatherCityDialog(searchReady = true, search = { matches }, onUse = {}, onDismiss = {})
            }
        }
        composeRule.onNode(hasSetTextAction()).performTextInput("Springfield")
        composeRule.onNode(hasText("Search")).performClick()
        composeRule.waitForIdle()
        captureScreenRoboImage(filePath = V2Screenshot.outputFile("weather-city-dialog-$suffix").path)
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun parameters(): List<Array<Any>> = listOf(arrayOf(ThemeMode.Dark), arrayOf(ThemeMode.Light))
    }
}
