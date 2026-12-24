package com.vijayabaskar.nlauncher.calendar

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/** One day of the calendar widget: its date and the events it lists that day. */
data class AgendaDay(val date: LocalDate, val events: List<CalendarEvent>)

/**
 * The events still ahead from [now], soonest first, grouped by the day they show under. An event
 * already under way shows under today, whenever it began. All-day events open their day, as the
 * calendar app lists them, unless [showAllDay] is off. At most [maxEvents] are kept.
 */
fun agendaDays(
    events: List<CalendarEvent>,
    now: Instant,
    zone: ZoneId,
    maxEvents: Int,
    showAllDay: Boolean = true,
): List<AgendaDay> {
    if (maxEvents <= 0) return emptyList()
    val today = now.atZone(zone).toLocalDate()
    return events
        .filter { event -> showAllDay || !event.isAllDay }
        .filterNot { event -> isPast(event, now, zone) }
        .sortedWith(
            compareBy<CalendarEvent> { event -> agendaDate(event, today, zone) }
                .thenByDescending(CalendarEvent::isAllDay)
                .thenBy(CalendarEvent::begin)
                .thenBy(CalendarEvent::title),
        )
        .take(maxEvents)
        .groupBy { event -> agendaDate(event, today, zone) }
        .map { (date, dayEvents) -> AgendaDay(date, dayEvents) }
}

/**
 * The days that fit [maxLines] rows, where each day's header takes a row. A day is cut short
 * rather than dropped, but a header is never left with no event under it.
 */
fun fitAgenda(days: List<AgendaDay>, maxLines: Int): List<AgendaDay> {
    var left = maxLines
    val fitted = mutableListOf<AgendaDay>()
    for (day in days) {
        if (left < 2) break
        val shown = day.events.take(left - 1)
        fitted += day.copy(events = shown)
        left -= 1 + shown.size
    }
    return fitted
}

private fun agendaDate(event: CalendarEvent, today: LocalDate, zone: ZoneId): LocalDate {
    // All-day events are stored on UTC midnights, so their day is read in UTC.
    val first = event.begin.atZone(if (event.isAllDay) ZoneOffset.UTC else zone).toLocalDate()
    return if (first.isBefore(today)) today else first
}
