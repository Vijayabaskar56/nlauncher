package com.vijayabaskar.nlauncher.weather

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.abs

data class WeatherNow(val time: Instant, val temperatureC: Double, val symbol: WeatherSymbol)

data class HourForecast(val time: Instant, val temperatureC: Double, val symbol: WeatherSymbol)

data class DayForecast(val date: LocalDate, val highC: Double, val lowC: Double, val symbol: WeatherSymbol)

/** What the widget shows, worked out from a stored forecast at one moment. */
data class WeatherReport(
    val now: WeatherNow,
    /** The rest of today, from the step under way: the hours already gone are not in the forecast. */
    val todayHighC: Double,
    val todayLowC: Double,
    val hours: List<HourForecast>,
    val days: List<DayForecast>,
)

const val DEFAULT_HOUR_COUNT = 5
const val DEFAULT_DAY_COUNT = 3

/** Steps past the first 60 hours are six hours apart; the last covers its own six. */
private val LAST_STEP_COVERS: Duration = Duration.ofHours(6)

/** A day with fewer steps is the forecast's ragged end, too thin for a high and a low. */
private const val MIN_STEPS_PER_DAY = 2

private val MIDDAY: LocalTime = LocalTime.NOON

/**
 * The forecast as seen at [now] in [zone], or null once it has run out. "Now" is the step under
 * way, so a copy fetched hours ago still reads from the right hour. Days are the user's local days
 * after today, each with its range and the outlook nearest midday.
 */
fun weatherReport(
    forecast: Forecast,
    now: Instant,
    zone: ZoneId,
    hourCount: Int = DEFAULT_HOUR_COUNT,
    dayCount: Int = DEFAULT_DAY_COUNT,
): WeatherReport? {
    val points = forecast.points
    val last = points.lastOrNull() ?: return null
    if (!now.isBefore(last.time + LAST_STEP_COVERS)) return null
    val currentIndex = points.indexOfLast { point -> !point.time.isAfter(now) }.coerceAtLeast(0)
    val current = points[currentIndex]
    val ahead = points.subList(currentIndex, points.size)

    val today = current.time.atZone(zone).toLocalDate()
    val todayTemperatures = ahead.filter { point -> point.time.atZone(zone).toLocalDate() == today }.map { point -> point.temperatureC }

    val hours = ahead.drop(1).take(hourCount).map { point -> HourForecast(point.time, point.temperatureC, point.symbol()) }

    val days = ahead
        .groupBy { point -> point.time.atZone(zone).toLocalDate() }
        .filterKeys { date -> date.isAfter(today) }
        .filterValues { steps -> steps.size >= MIN_STEPS_PER_DAY }
        .entries
        .take(dayCount)
        .map { (date, steps) -> DayForecast(date, steps.maxOf { it.temperatureC }, steps.minOf { it.temperatureC }, middayOutlook(steps, zone)) }

    return WeatherReport(
        now = WeatherNow(current.time, current.temperatureC, current.symbol()),
        todayHighC = todayTemperatures.max(),
        todayLowC = todayTemperatures.min(),
        hours = hours,
        days = days,
    )
}

private fun ForecastPoint.symbol(): WeatherSymbol = nearestSymbol?.let(::weatherSymbolFor) ?: UnknownSymbol

/** The six-hour outlook from the step nearest midday, which says what the day is like while people are out. */
private fun middayOutlook(steps: List<ForecastPoint>, zone: ZoneId): WeatherSymbol {
    fun distanceFromMidday(point: ForecastPoint): Long =
        abs(Duration.between(MIDDAY, point.time.atZone(zone).toLocalTime()).toMinutes())

    val withOutlook = steps.filter { point -> point.nextSixHoursSymbol != null }
    val nearest = withOutlook.minByOrNull(::distanceFromMidday)
    return nearest?.nextSixHoursSymbol?.let(::weatherSymbolFor)
        ?: steps.minByOrNull(::distanceFromMidday)?.symbol()
        ?: UnknownSymbol
}
