package com.vijayabaskar.nlauncher.v2

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.homegrid.HomeCellMetrics
import com.vijayabaskar.nlauncher.homegrid.measureHomeMetrics
import com.vijayabaskar.nlauncher.settings.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.settings.WeatherLocationMode
import com.vijayabaskar.nlauncher.settings.WeatherPlace
import com.vijayabaskar.nlauncher.theme.NLauncherHomeTheme
import com.vijayabaskar.nlauncher.theme.WallpaperTone
import com.vijayabaskar.nlauncher.ui.home.builtin.WeatherActions
import com.vijayabaskar.nlauncher.ui.home.builtin.WeatherFormat
import com.vijayabaskar.nlauncher.ui.home.builtin.WeatherWidgetContent
import com.vijayabaskar.nlauncher.weather.StoredForecast
import com.vijayabaskar.nlauncher.weather.TemperatureUnit
import com.vijayabaskar.nlauncher.weather.WeatherCell
import com.vijayabaskar.nlauncher.weather.WeatherInputs
import com.vijayabaskar.nlauncher.weather.WeatherWidgetState
import com.vijayabaskar.nlauncher.weather.weatherSymbolFor
import com.vijayabaskar.nlauncher.weather.weatherWidgetState
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

/**
 * The weather widget at 2x2, 4x2 and 4x3 and in its other states, in each app theme over a dark and
 * a light wallpaper, at the cell sizes Home gives a 412 x 915 dp phone with a 4 x 5 grid (and 4
 * and 7 rows in the `rows` sheet). Opt-in like
 * [HomeChromeScreenshotTest]: `./gradlew :app:recordRoborazziDebug --tests '*WeatherWidgetScreenshotTest*'`
 * writes `build/outputs/roborazzi/v2/weather-<sheet>-<theme>[-light-wallpaper].png`.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class WeatherWidgetScreenshotTest(private val theme: ThemeMode, private val lightWallpaper: Boolean) {
    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun requireRecording() {
        assumeTrue(
            "Weather widget screenshots record only through recordRoborazziDebug",
            System.getProperty("roborazzi.test.record") == "true",
        )
    }

    private val zone = ZoneId.of("Europe/London")
    private val fetchedAt = Instant.parse("2026-12-20T10:00:00Z")
    private val london = WeatherCell.of(51.51, -0.13)
    private val body = javaClass.getResource("/weather/met-compact-london.json")!!.readText()
    private val stored = StoredForecast(london, body, fetchedAt, fetchedAt + Duration.ofMinutes(45), lastModified = null)
    private val format = WeatherFormat(Locale.UK, zone, is24Hour = true)
    private val metrics = metricsFor(rows = 5)

    private val inputs = WeatherInputs(
        enabled = true,
        mode = WeatherLocationMode.Device,
        place = null,
        locationGranted = true,
        deviceCell = london,
        locating = false,
        stored = stored,
        fetching = false,
        lastRefreshFailed = false,
    )

    private fun state(inputs: WeatherInputs, now: Instant = fetchedAt + Duration.ofMinutes(20)) = weatherWidgetState(inputs, now, zone)

    private val ready = state(inputs)
    private val readyCity = state(inputs.copy(mode = WeatherLocationMode.Manual, place = WeatherPlace("London, United Kingdom", 51.51, -0.13)))
    private val offline = state(inputs.copy(lastRefreshFailed = true), now = fetchedAt + Duration.ofHours(26))

    private fun sheet(name: String, content: @Composable () -> Unit) {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "weather-$name-${theme.name.lowercase()}",
            wallpaper = true,
            lightWallpaper = lightWallpaper,
        ) {
            val tone = if (lightWallpaper) WallpaperTone.Light else WallpaperTone.Dark
            NLauncherHomeTheme(ThemeSettings(mode = theme), tone) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 48.dp),
                    verticalArrangement = Arrangement.spacedBy(metrics.gap.dp),
                ) { content() }
            }
        }
    }

    @Composable
    private fun Widget(
        state: WeatherWidgetState,
        spanW: Int,
        spanH: Int,
        unit: TemperatureUnit = TemperatureUnit.Celsius,
        cells: HomeCellMetrics = metrics,
    ) {
        Box(Modifier.size(cells.widgetWidth(spanW).dp, cells.widgetHeight(spanH).dp)) {
            WeatherWidgetContent(
                state = state,
                unit = unit,
                spanW = spanW,
                spanH = spanH,
                format = format,
                actions = WeatherActions(),
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

    @Test
    fun layouts() = sheet("layouts") {
        Row(horizontalArrangement = Arrangement.spacedBy(metrics.gap.dp)) {
            Widget(ready, 2, 2)
            Widget(offline, 2, 2, TemperatureUnit.Fahrenheit)
        }
        Widget(ready, 4, 2)
        Widget(readyCity, 4, 3)
    }

    @Test
    fun states() = sheet("states") {
        Row(horizontalArrangement = Arrangement.spacedBy(metrics.gap.dp)) {
            Widget(WeatherWidgetState.NeedsPermission, 2, 2)
            Widget(WeatherWidgetState.Loading, 2, 2)
        }
        Widget(WeatherWidgetState.NeedsPermission, 4, 2)
        Widget(offline, 4, 2)
        Widget(WeatherWidgetState.Off, 4, 1)
    }

    @Test
    fun moreStates() = sheet("more-states") {
        Row(horizontalArrangement = Arrangement.spacedBy(metrics.gap.dp)) {
            Widget(WeatherWidgetState.NeedsCity, 2, 2)
            Widget(WeatherWidgetState.Failed, 2, 2)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(metrics.gap.dp)) {
            Widget(WeatherWidgetState.Off, 2, 2)
            Widget(WeatherWidgetState.Locating, 2, 2)
        }
        Widget(ready, 4, 1)
        Widget(state(inputs, now = Instant.parse("2026-12-23T12:10:00Z")), 4, 2)
    }

    @Test
    fun rows() = sheet("rows") {
        val four = metricsFor(rows = 4)
        val seven = metricsFor(rows = 7)
        Widget(ready, 4, 2, cells = four)
        Row(horizontalArrangement = Arrangement.spacedBy(seven.gap.dp)) {
            Widget(ready, 2, 2, cells = seven)
            Widget(WeatherWidgetState.NeedsPermission, 2, 2, cells = seven)
        }
        Widget(readyCity, 4, 2, cells = seven)
    }

    @Test
    fun glyphs() = sheet("glyphs") {
        val base = ready as WeatherWidgetState.Ready
        val codes = listOf(
            "clearsky_day", "clearsky_night", "partlycloudy_day",
            "partlycloudy_night", "cloudy", "rain",
            "snow", "rainandthunder", "fog",
        )
        codes.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(metrics.gap.dp)) {
                row.forEach { code ->
                    val now = base.report.now.copy(symbol = weatherSymbolFor(code))
                    Box(Modifier.size(118.dp)) {
                        WeatherWidgetContent(
                            state = base.copy(report = base.report.copy(now = now)),
                            unit = TemperatureUnit.Celsius,
                            spanW = 2,
                            spanH = 2,
                            format = format,
                            actions = WeatherActions(),
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
    }

    companion object {
        /**
         * Home's page area on a 412 x 915 dp screen: the 853 dp between the system bars, less the
         * top band (10), page dots (16), dock (64 icon + 8 label gap + 15 label + 2 x 8), bottom
         * band (10) and search pill (60), as `HomeScreen` measures it.
         */
        private const val PAGE_AREA_HEIGHT_DP = 654f

        fun metricsFor(rows: Int): HomeCellMetrics = measureHomeMetrics(
            pageWidth = 412f,
            pageAreaHeight = PAGE_AREA_HEIGHT_DP,
            columns = 4,
            rows = rows,
            iconScalePercent = 100,
            showLabels = false,
            labelLineHeight = 15f,
        )

        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}-lightWallpaper={1}")
        fun parameters(): List<Array<Any>> = listOf(
            arrayOf(ThemeMode.Dark, false),
            arrayOf(ThemeMode.Dark, true),
            arrayOf(ThemeMode.Light, false),
            arrayOf(ThemeMode.Light, true),
        )
    }
}
