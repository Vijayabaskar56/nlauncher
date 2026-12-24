package com.vijayabaskar.nlauncher.calendar

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CalendarAgendaTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val today = LocalDate.of(2026, 12, 20)
    private val now = ZonedDateTime.of(today.atTime(10, 0), zone).toInstant()

    private fun at(day: LocalDate, hour: Int, minute: Int = 0): Instant = ZonedDateTime.of(day.atTime(hour, minute), zone).toInstant()

    private fun timed(id: Long, begin: Instant, end: Instant, title: String = "e$id") = CalendarEvent(
        eventId = id,
        calendarId = 1,
        title = title,
        location = null,
        description = null,
        begin = begin,
        end = end,
        isAllDay = false,
        color = null,
    )

    /** All-day events are stored from UTC midnight to the UTC midnight after their last day. */
    private fun allDay(id: Long, first: LocalDate, days: Long = 1) = CalendarEvent(
        eventId = id,
        calendarId = 1,
        title = "all$id",
        location = null,
        description = null,
        begin = first.atStartOfDay(java.time.ZoneOffset.UTC).toInstant(),
        end = first.plusDays(days).atStartOfDay(java.time.ZoneOffset.UTC).toInstant(),
        isAllDay = true,
        color = null,
    )

    @Test
    fun `events are grouped by day in time order, past ones left out`() {
        val events = listOf(
            timed(1, at(today, 8), at(today, 9)),
            timed(2, at(today.plusDays(1), 9), at(today.plusDays(1), 10)),
            timed(3, at(today, 15), at(today, 16)),
            timed(4, at(today, 11), at(today, 12)),
        )
        val days = agendaDays(events, now, zone, maxEvents = 10)
        assertEquals(listOf(today, today.plusDays(1)), days.map(AgendaDay::date))
        assertEquals(listOf(4L, 3L), days[0].events.map(CalendarEvent::eventId))
        assertEquals(listOf(2L), days[1].events.map(CalendarEvent::eventId))
    }

    @Test
    fun `an event under way counts as today, even one that began yesterday`() {
        val overnight = timed(1, at(today.minusDays(1), 22), at(today, 11))
        val days = agendaDays(listOf(overnight), now, zone, maxEvents = 10)
        assertEquals(today, days.single().date)
    }

    @Test
    fun `an all-day event sits on its own day, before the timed events, whatever the zone`() {
        val events = listOf(
            timed(1, at(today, 11), at(today, 12)),
            allDay(2, today),
        )
        val days = agendaDays(events, now, zone, maxEvents = 10)
        assertEquals(listOf(2L, 1L), days.single().events.map(CalendarEvent::eventId))
    }

    @Test
    fun `a multi-day all-day event still running shows today`() {
        val trip = allDay(1, today.minusDays(2), days = 4)
        assertEquals(today, agendaDays(listOf(trip), now, zone, maxEvents = 10).single().date)
    }

    @Test
    fun `at most maxEvents are kept, the soonest first`() {
        val events = (0 until 6).map { index -> timed(index.toLong(), at(today.plusDays(index.toLong()), 12), at(today.plusDays(index.toLong()), 13)) }
        val days = agendaDays(events, now, zone, maxEvents = 3)
        assertEquals(3, days.sumOf { day -> day.events.size })
        assertEquals(listOf(0L, 1L, 2L), days.flatMap(AgendaDay::events).map(CalendarEvent::eventId))
    }

    @Test
    fun `with all-day events off they take no place from the timed ones`() {
        val events = listOf(
            allDay(1, today),
            allDay(2, today.plusDays(1)),
            timed(3, at(today, 11), at(today, 12)),
            timed(4, at(today.plusDays(2), 9), at(today.plusDays(2), 10)),
        )
        val days = agendaDays(events, now, zone, maxEvents = 2, showAllDay = false)
        assertEquals(listOf(today, today.plusDays(2)), days.map(AgendaDay::date))
        assertEquals(listOf(3L, 4L), days.flatMap(AgendaDay::events).map(CalendarEvent::eventId))
    }

    @Test
    fun `nothing ahead gives no days`() {
        assertTrue(agendaDays(listOf(timed(1, at(today, 7), at(today, 8))), now, zone, maxEvents = 5).isEmpty())
    }

    @Test
    fun `rows fit the height, each day costing a header row`() {
        val events = listOf(
            timed(1, at(today, 11), at(today, 12)),
            timed(2, at(today, 13), at(today, 14)),
            timed(3, at(today.plusDays(1), 9), at(today.plusDays(1), 10)),
            timed(4, at(today.plusDays(2), 9), at(today.plusDays(2), 10)),
        )
        // Today's header and two events, then tomorrow's header and one event.
        val fitted = fitAgenda(agendaDays(events, now, zone, maxEvents = 10), maxLines = 5)
        assertEquals(listOf(today, today.plusDays(1)), fitted.map(AgendaDay::date))
        assertEquals(listOf(2, 1), fitted.map { day -> day.events.size })
    }

    @Test
    fun `a day header is never left without an event under it`() {
        val events = listOf(
            timed(1, at(today, 11), at(today, 12)),
            timed(2, at(today.plusDays(1), 9), at(today.plusDays(1), 10)),
        )
        val fitted = fitAgenda(agendaDays(events, now, zone, maxEvents = 10), maxLines = 3)
        assertEquals(listOf(today), fitted.map(AgendaDay::date))
    }
}
