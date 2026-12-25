package com.vijayabaskar.nlauncher.ui.home.builtin

import com.vijayabaskar.nlauncher.online.http.FakeTransport
import com.vijayabaskar.nlauncher.online.http.OnlineHttpClient
import com.vijayabaskar.nlauncher.online.http.TestClock
import com.vijayabaskar.nlauncher.online.http.TransportResponse
import com.vijayabaskar.nlauncher.online.http.userAgentFor
import com.vijayabaskar.nlauncher.search.RequiredAccess
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import com.vijayabaskar.nlauncher.settings.SettingsRepository
import com.vijayabaskar.nlauncher.settings.WeatherLocationMode
import com.vijayabaskar.nlauncher.settings.WeatherPlace
import com.vijayabaskar.nlauncher.settings.WeatherSettings
import com.vijayabaskar.nlauncher.weather.MetForecastSource
import com.vijayabaskar.nlauncher.weather.PlaceSearchSource
import com.vijayabaskar.nlauncher.weather.WeatherCell
import com.vijayabaskar.nlauncher.weather.WeatherStore
import com.vijayabaskar.nlauncher.weather.metForecastUrl
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.time.Duration

@OptIn(ExperimentalCoroutinesApi::class)
class WeatherServiceTest {
    @get:Rule
    val folder = TemporaryFolder()

    private class FakeSettings(initial: LauncherSettings) : SettingsRepository {
        override val settings = MutableStateFlow(initial)
        override suspend fun storedOrNull() = settings.value
        override suspend fun update(transform: (LauncherSettings) -> LauncherSettings) = settings.update(transform)
    }

    private val io = StandardTestDispatcher()
    private val clock = TestClock()
    private val body = javaClass.getResource("/weather/met-compact-london.json")!!.readText()
    private val london = WeatherCell.of(51.51, -0.13)
    private val transport = FakeTransport { request ->
        TransportResponse(200, "application/json", body.toByteArray(), request.url, truncated = false)
    }
    private val settings = FakeSettings(LauncherSettings(onlineResults = true))
    private val granted = MutableStateFlow(setOf(RequiredAccess.Location))
    private var located: WeatherCell? = london
    private var lookups = 0

    private val service by lazy {
        val http = OnlineHttpClient(
            transport = transport,
            network = { true },
            userAgent = userAgentFor("1.0"),
            now = { clock.instant },
            log = {},
            ioDispatcher = io,
        )
        WeatherService(
            settingsRepository = settings,
            granted = granted,
            refreshGranted = {},
            currentCell = {
                lookups++
                located
            },
            forecasts = MetForecastSource(
                http = http,
                store = WeatherStore(File(folder.root, "forecast.json")),
                now = { clock.instant },
                ioDispatcher = io,
            ),
            places = PlaceSearchSource(http),
        )
    }

    private fun changeWeather(change: (WeatherSettings) -> WeatherSettings) = settings.settings.update { current ->
        current.copy(home = current.home.copy(weather = change(current.home.weather)))
    }

    private suspend fun inputs() = service.snapshot.first().inputs

    @Test
    fun whileOnlineResultsOrWeatherAreOffNothingIsLookedUpOrSent() = runTest(io) {
        settings.update { current -> current.copy(onlineResults = false) }
        service.refresh(force = true)
        settings.update { current -> current.copy(onlineResults = true) }
        changeWeather { weather -> weather.copy(enabled = false) }
        service.refresh(force = true)

        assertEquals(0, lookups)
        assertTrue(transport.requests.isEmpty())
        assertFalse(inputs().enabled)
    }

    @Test
    fun withoutThePermissionThePhoneIsNotLocated() = runTest(io) {
        granted.value = emptySet()

        service.refresh(force = false)

        assertEquals(0, lookups)
        assertTrue(transport.requests.isEmpty())
        assertFalse(inputs().locationGranted)
    }

    @Test
    fun aChosenCityIsFetchedWithoutLocatingThePhone() = runTest(io) {
        granted.value = emptySet()
        service.useCity(WeatherPlace("Paris", latitude = 48.8566, longitude = 2.3522))

        service.refresh(force = false)

        val paris = WeatherCell.of(48.86, 2.35)
        assertEquals(WeatherLocationMode.Manual, settings.settings.value.home.weather.locationMode)
        assertEquals(0, lookups)
        assertEquals(metForecastUrl(paris), transport.requests.single().url)
        assertEquals(paris, inputs().stored?.cell)
    }

    @Test
    fun aLookupThatFindsNothingKeepsThePlaceFoundBefore() = runTest(io) {
        service.refresh(force = false)
        located = null
        clock.advance(Duration.ofHours(1))

        service.refresh(force = false)

        assertEquals(london, inputs().deviceCell)
        assertEquals("the forecast is still refreshed", 2, transport.requests.size)
    }

    @Test
    fun aFailedRefreshKeepsTheForecastAndSaysSoUntilOneWorks() = runTest(io) {
        service.refresh(force = false)
        val kept = inputs().stored
        val answers = transport.respond
        clock.advance(Duration.ofHours(1))
        transport.respond = { throw IOException("offline") }

        service.refresh(force = false)
        assertTrue(inputs().lastRefreshFailed)
        assertEquals(kept, inputs().stored)
        assertFalse(inputs().fetching)

        transport.respond = answers
        service.refresh(force = true)
        assertFalse(inputs().lastRefreshFailed)
    }

    @Test
    fun keptFreshItStartsWhenThePermissionIsGrantedAndStopsWithItsCaller() = runTest(io) {
        granted.value = emptySet()
        val widget = launch { service.keepFresh() }
        runCurrent()
        assertNull(inputs().stored)

        granted.value = setOf(RequiredAccess.Location)
        runCurrent()
        assertEquals(london, inputs().stored?.cell)

        clock.advance(Duration.ofHours(1))
        advanceTimeBy(Duration.ofMinutes(5).toMillis() + 1)
        runCurrent()
        assertEquals("checked again after five minutes", 2, transport.requests.size)

        widget.cancel()
        val before = lookups
        advanceTimeBy(Duration.ofHours(1).toMillis())
        assertEquals(before, lookups)
    }
}
