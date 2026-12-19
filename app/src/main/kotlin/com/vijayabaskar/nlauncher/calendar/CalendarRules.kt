package com.vijayabaskar.nlauncher.calendar

import com.vijayabaskar.nlauncher.localsearch.LocalQuery
import com.vijayabaskar.nlauncher.localsearch.RelativeDayWords
import com.vijayabaskar.nlauncher.localsearch.formatTimeOfDay
import com.vijayabaskar.nlauncher.localsearch.matchField
import com.vijayabaskar.nlauncher.localsearch.wordFor
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/** One occurrence of an event. A recurring event has one per repeat, all with the same [eventId]. */
data class CalendarEvent(
    /** Stable for the event across its repeats: the key to remember it by. */
    val eventId: Long,
    val calendarId: Long,
    val title: String,
    val location: String?,
    val description: String?,
    val begin: Instant,
    /** Exclusive. For an all-day event, the UTC midnight after its last day. */
    val end: Instant,
    /** All-day events are stored from UTC midnight to UTC midnight, whatever the user's zone. */
    val isAllDay: Boolean,
    /** ARGB, from the event or its calendar. */
    val color: Int?,
)

/** A calendar the user can exclude from search. */
data class CalendarInfo(
    val id: Long,
    val displayName: String,
    val accountName: String?,
    val color: Int?,
    /** Whether the calendar app shows it; search leaves hidden calendars out too. */
    val isVisible: Boolean,
)

class TimeRange(val start: Instant, val endExclusive: Instant)

/** Which events search reads, counted from now. */
data class CalendarWindow(val pastDays: Long = DEFAULT_PAST_DAYS, val futureDays: Long = DEFAULT_FUTURE_DAYS) {
    fun boundsAt(now: Instant): TimeRange =
        TimeRange(now.minus(Duration.ofDays(pastDays)), now.plus(Duration.ofDays(futureDays)))

    private companion object {
        const val DEFAULT_PAST_DAYS = 7L
        const val DEFAULT_FUTURE_DAYS = 90L
    }
}

private fun CalendarEvent.firstDay(zone: ZoneId): LocalDate =
    begin.atZone(if (isAllDay) ZoneOffset.UTC else zone).toLocalDate()

private fun CalendarEvent.endOrBegin(): Instant = if (end.isAfter(begin)) end else begin

private fun CalendarEvent.lastDay(): LocalDate {
    val lastDay = endOrBegin().minusMillis(1).atZone(ZoneOffset.UTC).toLocalDate()
    val firstDay = begin.atZone(ZoneOffset.UTC).toLocalDate()
    return if (lastDay.isBefore(firstDay)) firstDay else lastDay
}

/** True once the event is over: a timed event at its end, an all-day event when its last day is. */
fun isPast(event: CalendarEvent, now: Instant, zone: ZoneId): Boolean {
    if (event.isAllDay) return event.lastDay().isBefore(now.atZone(zone).toLocalDate())
    return !event.endOrBegin().isAfter(now)
}

/**
 * When an event not yet over counts as starting, for ranking: an event under way counts as now,
 * and an all-day event starts at local midnight of its first day.
 */
private fun upcomingStart(event: CalendarEvent, now: Instant, zone: ZoneId): Instant {
    val start = if (event.isAllDay) event.firstDay(zone).atStartOfDay(zone).toInstant() else event.begin
    return if (start.isBefore(now)) now else start
}

private class RankedEvent(
    val event: CalendarEvent,
    val matchedTitle: Boolean,
    val isPast: Boolean,
    /** Nearer is smaller: time until an upcoming start, or time since a past end. */
    val distance: Duration,
)

private val instanceOrder: Comparator<RankedEvent> = compareBy<RankedEvent>(
    { ranked -> ranked.isPast },
    { ranked -> ranked.distance },
)

private val rankedOrder: Comparator<RankedEvent> = compareBy<RankedEvent> { ranked -> !ranked.matchedTitle }
    .then(instanceOrder)
    .thenBy { ranked -> ranked.event.title.lowercase() }
    .thenBy { ranked -> ranked.event.eventId }

/**
 * The events [query] finds, best first, at most [limit]. An event whose title matches beats one
 * that matches only by location or description. Then upcoming events come before past ones,
 * upcoming nearest first and past most recent first. A recurring event shows once, by its
 * nearest instance. Events in [excludedCalendarIds] are left out.
 */
fun rankEvents(
    events: List<CalendarEvent>,
    query: String,
    now: Instant,
    zone: ZoneId,
    limit: Int,
    excludedCalendarIds: Set<Long> = emptySet(),
): List<CalendarEvent> {
    if (limit <= 0) return emptyList()
    val localQuery = LocalQuery.of(query) ?: return emptyList()

    val nearestPerEvent = HashMap<Long, RankedEvent>()
    for (event in events) {
        if (event.calendarId in excludedCalendarIds) continue
        val matchedTitle = matchField(event.title, localQuery) != null
        val matchedElsewhere = !matchedTitle && listOfNotNull(event.location, event.description)
            .any { text -> matchField(text, localQuery) != null }
        if (!matchedTitle && !matchedElsewhere) continue

        val past = isPast(event, now, zone)
        val distance = if (past) {
            Duration.between(event.endOrBegin(), now)
        } else {
            Duration.between(now, upcomingStart(event, now, zone))
        }
        val ranked = RankedEvent(event, matchedTitle, past, distance)
        val kept = nearestPerEvent[event.eventId]
        if (kept == null || instanceOrder.compare(ranked, kept) < 0) nearestPerEvent[event.eventId] = ranked
    }
    return nearestPerEvent.values.sortedWith(rankedOrder).take(limit).map(RankedEvent::event)
}

private const val DAY_PATTERN = "EEE d MMM"
private const val DAY_WITH_YEAR_PATTERN = "EEE d MMM yyyy"

/**
 * When the event is, short: "Today 14:00", "Tomorrow", "Mon 3 Mar 10:00", with the year added
 * outside this year. All-day events show no time, and one already under way shows as today.
 */
fun eventTimeLabel(
    event: CalendarEvent,
    now: Instant,
    zone: ZoneId,
    locale: Locale,
    is24Hour: Boolean,
    words: RelativeDayWords = RelativeDayWords(),
): String {
    val today = now.atZone(zone).toLocalDate()
    val day = if (event.isAllDay) {
        val firstDay = event.firstDay(zone)
        if (firstDay.isBefore(today) && !isPast(event, now, zone)) today else firstDay
    } else {
        event.firstDay(zone)
    }

    val dayLabel = words.wordFor(day, today) ?: run {
        val pattern = if (day.year == today.year) DAY_PATTERN else DAY_WITH_YEAR_PATTERN
        DateTimeFormatter.ofPattern(pattern, locale).format(day)
    }
    if (event.isAllDay) return dayLabel
    val time = formatTimeOfDay(event.begin.atZone(zone).toLocalTime(), locale, is24Hour)
    return "$dayLabel $time"
}
