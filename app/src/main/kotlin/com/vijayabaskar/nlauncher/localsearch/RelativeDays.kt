package com.vijayabaskar.nlauncher.localsearch

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The words for the days next to today. Plain Kotlin can't read string resources, so the caller
 * passes them in from `strings.xml`; the English defaults keep tests readable.
 */
data class RelativeDayWords(
    val today: String = "Today",
    val tomorrow: String = "Tomorrow",
    val yesterday: String = "Yesterday",
)

/** "Today", "Tomorrow" or "Yesterday" for [date], or null for any other day. */
fun RelativeDayWords.wordFor(date: LocalDate, today: LocalDate): String? = when (date) {
    today -> this.today
    today.plusDays(1) -> tomorrow
    today.minusDays(1) -> yesterday
    else -> null
}

private const val PATTERN_24_HOUR = "HH:mm"
private const val PATTERN_12_HOUR = "h:mm a"

/** "14:00", or "2:00 PM" when the user's clock is 12-hour. */
fun formatTimeOfDay(time: LocalTime, locale: Locale, is24Hour: Boolean): String =
    DateTimeFormatter.ofPattern(if (is24Hour) PATTERN_24_HOUR else PATTERN_12_HOUR, locale).format(time)
