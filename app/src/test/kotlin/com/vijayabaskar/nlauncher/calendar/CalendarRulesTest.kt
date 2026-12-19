package com.vijayabaskar.nlauncher.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale

private val utc: ZoneId = ZoneOffset.UTC

/** Wednesday 26 February 2025, noon UTC. */
private val now: Instant = Instant.parse("2025-02-26T12:00:00Z")

private fun at(text: String, zone: ZoneId = utc): Instant = LocalDateTime.parse(text).atZone(zone).toInstant()

private fun event(
    eventId: Long,
    title: String,
    begin: Instant,
    end: Instant = begin.plus(Duration.ofHours(1)),
    location: String? = null,
    description: String? = null,
    calendarId: Long = 1,
    isAllDay: Boolean = false,
) = CalendarEvent(
    eventId = eventId,
    calendarId = calendarId,
    title = title,
    location = location,
    description = description,
    begin = begin,
    end = end,
    isAllDay = isAllDay,
    color = null,
)

/** An all-day event as the calendar provider stores it: from UTC midnight of [first] to UTC midnight after [last]. */
private fun allDay(eventId: Long, title: String, first: String, last: String = first) = event(
    eventId = eventId,
    title = title,
    begin = LocalDate.parse(first).atStartOfDay(utc).toInstant(),
    end = LocalDate.parse(last).plusDays(1).atStartOfDay(utc).toInstant(),
    isAllDay = true,
)

private fun List<CalendarEvent>.ids() = map(CalendarEvent::eventId)

class CalendarRulesTest {
    private fun rank(events: List<CalendarEvent>, query: String, zone: ZoneId = utc, excluded: Set<Long> = emptySet(), limit: Int = 10) =
        rankEvents(events, query, now, zone, limit, excluded)

    private fun label(event: CalendarEvent, zone: ZoneId = utc, is24Hour: Boolean = true, at: Instant = now) =
        eventTimeLabel(event, at, zone, Locale.UK, is24Hour)

    @Test
    fun `the window runs from a week back to ninety days ahead`() {
        val window = CalendarWindow().boundsAt(now)

        assertEquals(Instant.parse("2025-02-19T12:00:00Z"), window.start)
        assertEquals(Instant.parse("2025-05-27T12:00:00Z"), window.endExclusive)
    }

    @Test
    fun `a title match beats a match in the location or description`() {
        val events = listOf(
            event(1, "Lunch", at("2025-02-26T13:00"), location = "Dentist building"),
            event(2, "Dentist", at("2025-03-10T09:00")),
            event(3, "Checkup", at("2025-02-26T14:00"), description = "bring dentist forms"),
        )

        assertEquals(listOf(2L, 1L, 3L), rank(events, "dentist").ids())
    }

    @Test
    fun `upcoming events come nearest first, then past events most recent first`() {
        val events = listOf(
            event(1, "Gym", at("2025-03-05T07:00")),
            event(2, "Gym", at("2025-02-20T07:00")),
            event(3, "Gym", at("2025-02-27T07:00")),
            event(4, "Gym", at("2025-02-25T07:00")),
        )

        assertEquals(listOf(3L, 1L, 4L, 2L), rank(events, "gym").ids())
    }

    @Test
    fun `an event under way ranks as now, before one later today`() {
        val events = listOf(
            event(1, "Standup later", at("2025-02-26T15:00")),
            event(2, "Standup now", at("2025-02-26T11:30"), end = at("2025-02-26T12:30")),
        )

        assertEquals(listOf(2L, 1L), rank(events, "standup").ids())
    }

    @Test
    fun `a recurring event shows only its nearest instance`() {
        val events = listOf(
            event(9, "Team sync", at("2025-02-24T10:00")),
            event(9, "Team sync", at("2025-03-03T10:00")),
            event(9, "Team sync", at("2025-02-27T10:00")),
        )

        val ranked = rank(events, "sync")
        assertEquals(1, ranked.size)
        assertEquals(at("2025-02-27T10:00"), ranked.single().begin)
    }

    @Test
    fun `a recurring event with no instance ahead shows its latest one`() {
        val events = listOf(
            event(9, "Retro", at("2025-02-12T10:00")),
            event(9, "Retro", at("2025-02-19T10:00")),
        )

        assertEquals(at("2025-02-19T10:00"), rank(events, "retro").single().begin)
    }

    @Test
    fun `excluded calendars are left out`() {
        val events = listOf(
            event(1, "Holiday", at("2025-03-01T00:00"), calendarId = 4),
            event(2, "Holiday party", at("2025-03-02T19:00"), calendarId = 1),
        )

        assertEquals(listOf(2L), rank(events, "holiday", excluded = setOf(4L)).ids())
    }

    @Test
    fun `results stop at the limit and a blank query finds nothing`() {
        val events = (1L..5L).map { id -> event(id, "Call $id", at("2025-03-01T10:00").plus(Duration.ofDays(id))) }

        assertEquals(listOf(1L, 2L), rank(events, "call", limit = 2).ids())
        assertTrue(rank(events, " ").isEmpty())
    }

    @Test
    fun `an all-day event keeps its date in every zone`() {
        val birthday = allDay(1, "Birthday", "2025-02-26")
        val losAngeles = ZoneId.of("America/Los_Angeles")
        val tokyo = ZoneId.of("Asia/Tokyo")

        // Late on the 26th in Los Angeles is already the 27th in UTC.
        val lateInLosAngeles = at("2025-02-26T22:00", losAngeles)
        assertFalse(isPast(birthday, lateInLosAngeles, losAngeles))
        assertEquals("Today", label(birthday, losAngeles, at = lateInLosAngeles))

        // Early on the 26th in Tokyo is still the 25th in UTC.
        val earlyInTokyo = at("2025-02-26T07:00", tokyo)
        assertFalse(isPast(birthday, earlyInTokyo, tokyo))
        assertEquals("Today", label(birthday, tokyo, at = earlyInTokyo))
    }

    @Test
    fun `an all-day event is past only once its last day is over`() {
        assertTrue(isPast(allDay(1, "Trip", "2025-02-24", "2025-02-25"), now, utc))
        assertFalse(isPast(allDay(1, "Trip", "2025-02-24", "2025-02-26"), now, utc))
    }

    @Test
    fun `an all-day event today ranks as now`() {
        val events = listOf(
            event(1, "Gym class", at("2025-02-26T18:00")),
            allDay(2, "Gym day", "2025-02-26"),
        )

        assertEquals(listOf(2L, 1L), rank(events, "gym").ids())
    }

    @Test
    fun `timed events are labelled with the day and time`() {
        assertEquals("Today 14:00", label(event(1, "A", at("2025-02-26T14:00"))))
        assertEquals("Tomorrow 09:30", label(event(1, "A", at("2025-02-27T09:30"))))
        assertEquals("Yesterday 18:00", label(event(1, "A", at("2025-02-25T18:00"))))
        assertEquals("Mon 3 Mar 10:00", label(event(1, "A", at("2025-03-03T10:00"))))
    }

    @Test
    fun `labels follow the zone`() {
        // 23:30 UTC on the 26th is 08:30 on the 27th in Tokyo.
        assertEquals("Tomorrow 08:30", label(event(1, "A", at("2025-02-26T23:30")), ZoneId.of("Asia/Tokyo")))
    }

    @Test
    fun `all-day events are labelled with the day only`() {
        assertEquals("Today", label(allDay(1, "A", "2025-02-26")))
        assertEquals("Tomorrow", label(allDay(1, "A", "2025-02-27")))
        assertEquals("Mon 3 Mar", label(allDay(1, "A", "2025-03-03")))
    }

    @Test
    fun `a running multi-day event is labelled today`() {
        assertEquals("Today", label(allDay(1, "Conference", "2025-02-24", "2025-02-28")))
    }

    @Test
    fun `a date in another year shows the year`() {
        assertEquals("Mon 5 Jan 2026", label(allDay(1, "A", "2026-01-05")))
    }

    @Test
    fun `a 12-hour clock shows the day period`() {
        assertEquals("Today 2:00 PM", eventTimeLabel(event(1, "A", at("2025-02-26T14:00")), now, utc, Locale.US, is24Hour = false))
    }

    @Test
    fun `day words can be replaced`() {
        val words = com.vijayabaskar.nlauncher.localsearch.RelativeDayWords(today = "Heute", tomorrow = "Morgen", yesterday = "Gestern")

        assertEquals("Heute 14:00", eventTimeLabel(event(1, "A", at("2025-02-26T14:00")), now, utc, Locale.GERMANY, is24Hour = true, words))
    }
}
