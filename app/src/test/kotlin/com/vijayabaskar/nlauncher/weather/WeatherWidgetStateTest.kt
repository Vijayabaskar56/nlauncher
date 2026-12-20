package com.vijayabaskar.nlauncher.weather

import com.vijayabaskar.nlauncher.settings.WeatherLocationMode
import com.vijayabaskar.nlauncher.settings.WeatherPlace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

class WeatherWidgetStateTest {
    private val body = javaClass.getResource("/weather/met-compact-london.json")!!.readText()
    private val fetchedAt = Instant.parse("2026-12-20T10:00:00Z")
    private val london = WeatherCell.of(51.51, -0.13)
    private val stored = StoredForecast(london, body, fetchedAt, fetchedAt + Duration.ofMinutes(45), lastModified = null)
    private val zone = ZoneId.of("Europe/London")

    private val ready = WeatherInputs(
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

    private fun state(inputs: WeatherInputs, now: Instant = fetchedAt + Duration.ofMinutes(10)) = weatherWidgetState(inputs, now, zone)

    @Test
    fun offWhileWeatherOrOnlineResultsAreOffEvenWithAStoredForecast() {
        assertEquals(WeatherWidgetState.Off, state(ready.copy(enabled = false)))
    }

    @Test
    fun deviceModeWithoutPermissionAsksForIt() {
        assertEquals(WeatherWidgetState.NeedsPermission, state(ready.copy(locationGranted = false)))
    }

    @Test
    fun manualModeWithoutACityAsksForOneWhateverThePermission() {
        assertEquals(WeatherWidgetState.NeedsCity, state(ready.copy(mode = WeatherLocationMode.Manual, locationGranted = false)))
    }

    @Test
    fun aFreshForecastForThePlaceIsReadyWithNoAge() {
        val shown = state(ready) as WeatherWidgetState.Ready

        assertEquals(6.7, shown.report.now.temperatureC, 0.0)
        assertNull(shown.age)
        assertNull(shown.placeName)
    }

    @Test
    fun aFailedRefreshShowsTheStoredForecastWithItsAge() {
        val shown = state(ready.copy(lastRefreshFailed = true), now = fetchedAt + Duration.ofMinutes(95)) as WeatherWidgetState.Ready

        assertEquals(Duration.ofMinutes(95), shown.age)
        assertEquals(Instant.parse("2026-12-20T11:00:00Z"), shown.report.now.time)
    }

    @Test
    fun aForecastHoursOldShowsItsAgeEvenBeforeARefreshFails() {
        val shown = state(ready, now = fetchedAt + Duration.ofHours(4)) as WeatherWidgetState.Ready

        assertEquals(Duration.ofHours(4), shown.age)
    }

    @Test
    fun aStoredForecastForAnotherPlaceIsNotShown() {
        val paris = WeatherCell.of(48.86, 2.35)

        assertEquals(WeatherWidgetState.Loading, state(ready.copy(deviceCell = paris, fetching = true)))
        assertEquals(WeatherWidgetState.Failed, state(ready.copy(deviceCell = paris, lastRefreshFailed = true)))
    }

    @Test
    fun whileTheDeviceIsLocatedTheLastForecastStands() {
        assertTrue(state(ready.copy(deviceCell = null, locating = true)) is WeatherWidgetState.Ready)
        assertEquals(WeatherWidgetState.Locating, state(ready.copy(deviceCell = null, locating = true, stored = null)))
        assertEquals(WeatherWidgetState.NoLocation, state(ready.copy(deviceCell = null, stored = null)))
    }

    @Test
    fun aCityIsShownByNameAndUsesItsOwnCell() {
        val chennai = WeatherPlace("Chennai", 13.08, 80.27)
        val inputs = ready.copy(mode = WeatherLocationMode.Manual, place = chennai, stored = null, fetching = true)

        assertEquals(WeatherWidgetState.Loading, state(inputs))
        val forChennai = stored.copy(cell = WeatherCell.of(13.08, 80.27))
        val shown = state(inputs.copy(stored = forChennai, fetching = false)) as WeatherWidgetState.Ready
        assertEquals("Chennai", shown.placeName)
    }

    @Test
    fun withNothingStoredAndNothingTriedYetItIsLoading() {
        assertEquals(WeatherWidgetState.Loading, state(ready.copy(stored = null)))
    }

    @Test
    fun aForecastThatRanOutIsNotShown() {
        assertEquals(WeatherWidgetState.Failed, state(ready.copy(lastRefreshFailed = true), now = Instant.parse("2027-01-05T00:00:00Z")))
    }

    @Test
    fun theCellToFetchIsTheCityOrTheDevice() {
        assertEquals(london, ready.targetCell)
        assertEquals(WeatherCell.of(13.08, 80.27), ready.copy(mode = WeatherLocationMode.Manual, place = WeatherPlace("Chennai", 13.08, 80.27)).targetCell)
        assertNull(ready.copy(enabled = false).targetCell)
        assertNull(ready.copy(locationGranted = false).targetCell)
    }
}
