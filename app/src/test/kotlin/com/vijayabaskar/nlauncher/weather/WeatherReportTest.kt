package com.vijayabaskar.nlauncher.weather

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class WeatherReportTest {
    private val forecast = parseMetForecast(javaClass.getResource("/weather/met-compact-london.json")!!.readText())!!
    private val london = ZoneId.of("Europe/London")
    private val morning = Instant.parse("2026-12-20T10:20:00Z")

    @Test
    fun nowIsTheStepUnderWayWithItsNextHourSymbol() {
        val report = weatherReport(forecast, morning, london)!!

        assertEquals(Instant.parse("2026-12-20T10:00:00Z"), report.now.time)
        assertEquals(6.7, report.now.temperatureC, 0.0)
        assertEquals(WeatherSymbol(WeatherCondition.Cloudy, WeatherGlyph.Cloud), report.now.symbol)
    }

    @Test
    fun todaysHighAndLowCoverTheRestOfTheLocalDay() {
        val report = weatherReport(forecast, morning, london)!!

        assertEquals(7.4, report.todayHighC, 0.0)
        assertEquals(6.1, report.todayLowC, 0.0)
    }

    @Test
    fun theNextHoursFollowNow() {
        val hours = weatherReport(forecast, morning, london, hourCount = 5)!!.hours

        assertEquals(
            listOf("11:00", "12:00", "13:00", "14:00", "15:00").map { time -> Instant.parse("2026-12-20T${time}:00Z") },
            hours.map { hour -> hour.time },
        )
        assertEquals(listOf(6.7, 6.6, 7.1, 7.4, 7.3), hours.map { hour -> hour.temperatureC })
    }

    @Test
    fun daysAfterTodayTakeTheirRangeAndTheMiddayOutlook() {
        val days = weatherReport(forecast, morning, london, dayCount = 3)!!.days

        assertEquals(listOf(LocalDate.of(2026, 12, 21), LocalDate.of(2026, 12, 22), LocalDate.of(2026, 12, 23)), days.map { day -> day.date })
        assertEquals(listOf(8.4, 7.2, 11.5), days.map { day -> day.highC })
        assertEquals(listOf(4.3, 4.3, 5.2), days.map { day -> day.lowC })
        assertEquals(
            listOf(WeatherCondition.Rain, WeatherCondition.Fair, WeatherCondition.PartlyCloudy),
            days.map { day -> day.symbol.condition },
        )
    }

    @Test
    fun daysAreLocalDaysInTheUsersZone() {
        val india = ZoneOffset.ofHoursMinutes(5, 30)

        val days = weatherReport(forecast, morning, india, dayCount = 2)!!.days

        assertEquals(LocalDate.of(2026, 12, 21), days.first().date)
        assertEquals(8.0, days.first().highC, 0.0)
    }

    @Test
    fun anOldCopyStillReadsFromTheStepUnderWayNow() {
        val dayLater = Instant.parse("2026-12-21T12:30:00Z")

        val report = weatherReport(forecast, dayLater, london)!!

        assertEquals(Instant.parse("2026-12-21T12:00:00Z"), report.now.time)
        assertEquals(5.7, report.now.temperatureC, 0.0)
    }

    @Test
    fun beforeTheFirstStepNowIsTheFirstStep() {
        val report = weatherReport(forecast, Instant.parse("2026-12-19T23:40:00Z"), london)!!

        assertEquals(Instant.parse("2026-12-20T00:00:00Z"), report.now.time)
    }

    @Test
    fun aForecastThatHasRunOutIsNoReport() {
        assertNull(weatherReport(forecast, Instant.parse("2026-12-30T12:00:00Z"), london))
    }

    @Test
    fun aSixHourStepCoversItsSixHours() {
        val report = weatherReport(forecast, Instant.parse("2026-12-24T14:00:00Z"), london)!!

        assertEquals(Instant.parse("2026-12-24T12:00:00Z"), report.now.time)
        assertEquals(WeatherCondition.Cloudy, report.now.symbol.condition)
    }
}
