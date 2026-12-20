package com.vijayabaskar.nlauncher.weather

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class MetForecastTest {
    private val london = javaClass.getResource("/weather/met-compact-london.json")!!.readText()

    @Test
    fun parsesEveryTimeStepWithItsTemperatureAndSymbols() {
        val forecast = parseMetForecast(london)!!

        assertEquals(89, forecast.points.size)
        val first = forecast.points.first()
        assertEquals(Instant.parse("2026-12-20T00:00:00Z"), first.time)
        assertEquals(7.7, first.temperatureC, 0.0)
        assertEquals("cloudy", first.nextHourSymbol)
        assertEquals("rain", first.nextSixHoursSymbol)
        assertEquals("lightrain", first.nextTwelveHoursSymbol)
        assertEquals(Instant.parse("2026-12-19T23:18:53Z"), forecast.updatedAt)
    }

    @Test
    fun laterStepsHaveNoHourlySymbolAndTheLastMayHaveNone() {
        val points = parseMetForecast(london)!!.points

        assertNull(points.last().nextHourSymbol)
        assertTrue(points.any { point -> point.nextHourSymbol == null && point.nextSixHoursSymbol != null })
    }

    @Test
    fun stepsWithoutATemperatureAreSkippedAndAnEmptySeriesIsNoForecast() {
        val json = """
            {"properties":{"timeseries":[
              {"time":"2026-12-20T10:00:00Z","data":{"instant":{"details":{}}}},
              {"time":"2026-12-20T11:00:00Z","data":{"instant":{"details":{"air_temperature":4.5}}}}
            ]}}
        """.trimIndent()

        assertEquals(listOf(4.5), parseMetForecast(json)!!.points.map { point -> point.temperatureC })
        assertNull(parseMetForecast("""{"properties":{"timeseries":[]}}"""))
    }

    @Test
    fun anythingButAForecastIsNoForecast() {
        assertNull(parseMetForecast("<html>Sign in to the Wi-Fi</html>"))
        assertNull(parseMetForecast("""{"type":"Feature"}"""))
        assertNull(parseMetForecast("[]"))
    }

    @Test
    fun coordinatesRoundToTwoDecimalsForPrivacyAndTheCacheKey() {
        val cell = WeatherCell.of(51.50735, -0.12776)

        assertEquals(51.51, cell.latitude, 0.0)
        assertEquals(-0.13, cell.longitude, 0.0)
        assertEquals("51.51,-0.13", cell.key)
        assertEquals(WeatherCell.of(51.5149, -0.1251), cell)
    }

    @Test
    fun roundingHalvesGoAwayFromZeroAndOutOfRangeIsRefused() {
        assertEquals("0.13,-0.13", WeatherCell.of(0.125, -0.125).key)
        assertNull(WeatherCell.ofOrNull(91.0, 0.0))
        assertNull(WeatherCell.ofOrNull(0.0, 180.5))
        assertNull(WeatherCell.ofOrNull(Double.NaN, 0.0))
    }

    @Test
    fun theRequestAndYrAddressesCarryOnlyTheRoundedCell() {
        val cell = WeatherCell.of(13.0827, 80.2707)

        assertEquals("https://api.met.no/weatherapi/locationforecast/2.0/compact?lat=13.08&lon=80.27", metForecastUrl(cell))
        assertEquals("https://www.yr.no/en/forecast/daily-table/13.08,80.27", yrForecastUrl(cell))
    }
}
