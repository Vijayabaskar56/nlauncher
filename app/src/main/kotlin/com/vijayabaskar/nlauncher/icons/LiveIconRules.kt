package com.vijayabaskar.nlauncher.icons

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

// Plain Kotlin: which apps get a live icon, what it shows, and how long a drawn one stays right.

/** The two icons that show the time: the clock app's and the calendar app's. */
enum class LiveIconKind { Clock, Calendar }

/** Angles of a clock's hands, clockwise from twelve. */
data class ClockHands(val hourDegrees: Float, val minuteDegrees: Float)

private const val DEGREES_PER_HOUR = 30f
private const val DEGREES_PER_MINUTE = 6f
private const val MINUTES_PER_HOUR = 60f
private const val HOURS_ON_A_FACE = 12

/** The hands at [time]; the hour hand creeps with the minutes, and seconds are not shown. */
fun clockHands(time: LocalTime): ClockHands = ClockHands(
    hourDegrees = (time.hour % HOURS_ON_A_FACE) * DEGREES_PER_HOUR + time.minute / MINUTES_PER_HOUR * DEGREES_PER_HOUR,
    minuteDegrees = time.minute * DEGREES_PER_MINUTE,
)

/** What a calendar icon shows: the short weekday, upper case, and the day of the month. */
data class CalendarFace(val weekday: String, val day: String)

fun calendarFace(date: LocalDate, locale: Locale): CalendarFace = CalendarFace(
    weekday = date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale).uppercase(locale),
    day = date.dayOfMonth.toString(),
)

/** When an icon drawn at [now] goes stale, in epoch milliseconds: the next minute, or the next local midnight. */
fun liveIconExpiry(kind: LiveIconKind, now: ZonedDateTime): Long = when (kind) {
    LiveIconKind.Clock -> now.truncatedTo(ChronoUnit.MINUTES).plusMinutes(1)
    LiveIconKind.Calendar -> now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
}.toInstant().toEpochMilli()

/** Which installed packages draw a live clock or calendar. */
data class LiveIconApps(val clockPackages: Set<String>, val calendarPackages: Set<String>) {
    fun kindOf(packageName: String): LiveIconKind? = when (packageName) {
        in clockPackages -> LiveIconKind.Clock
        in calendarPackages -> LiveIconKind.Calendar
        else -> null
    }
}

/** Stock clock and calendar apps, for phones whose handler cannot be read. */
private val KNOWN_CLOCKS = setOf("com.google.android.deskclock", "com.android.deskclock", "com.sec.android.app.clockpackage")
private val KNOWN_CALENDARS = setOf("com.google.android.calendar", "com.android.calendar", "com.samsung.android.calendar")

/** The system's chooser answers an intent with several handlers; it is nobody's clock. */
private const val CHOOSER_PACKAGE = "android"

/**
 * The known stock apps, plus the system's default handler for showing alarms ([defaultClockPackage])
 * and for the calendar category ([defaultCalendarPackage]), so a phone maker's own clock counts.
 */
fun liveIconApps(defaultClockPackage: String?, defaultCalendarPackage: String?): LiveIconApps = LiveIconApps(
    clockPackages = KNOWN_CLOCKS + listOfNotNull(defaultClockPackage?.takeIf { it != CHOOSER_PACKAGE }),
    calendarPackages = KNOWN_CALENDARS + listOfNotNull(defaultCalendarPackage?.takeIf { it != CHOOSER_PACKAGE }),
)
