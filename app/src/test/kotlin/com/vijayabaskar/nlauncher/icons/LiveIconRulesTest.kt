package com.vijayabaskar.nlauncher.icons

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

class LiveIconRulesTest {
    private val london = ZoneId.of("Europe/London")

    @Test
    fun handsAtNoon() {
        assertEquals(ClockHands(hourDegrees = 0f, minuteDegrees = 0f), clockHands(LocalTime.of(12, 0)))
    }

    @Test
    fun theHourHandMovesWithTheMinutes() {
        val hands = clockHands(LocalTime.of(3, 30))

        assertEquals(105f, hands.hourDegrees, 0.001f)
        assertEquals(180f, hands.minuteDegrees, 0.001f)
    }

    @Test
    fun secondsDoNotMoveTheHands() {
        assertEquals(clockHands(LocalTime.of(9, 41)), clockHands(LocalTime.of(9, 41, 59)))
    }

    @Test
    fun aClockIconIsGoodUntilTheNextMinute() {
        val now = ZonedDateTime.of(LocalDateTime.of(2026, 12, 20, 9, 41, 17, 500_000_000), london)

        assertEquals(ZonedDateTime.of(LocalDateTime.of(2026, 12, 20, 9, 42), london).toInstant().toEpochMilli(), liveIconExpiry(LiveIconKind.Clock, now))
    }

    @Test
    fun aCalendarIconIsGoodUntilMidnight() {
        val now = ZonedDateTime.of(LocalDateTime.of(2026, 12, 20, 23, 59), london)

        assertEquals(ZonedDateTime.of(LocalDateTime.of(2026, 12, 21, 0, 0), london).toInstant().toEpochMilli(), liveIconExpiry(LiveIconKind.Calendar, now))
    }

    @Test
    fun midnightFollowsTheClockChange() {
        // The clocks go forward at 01:00 on 29 March 2026 in London; the next day still starts at local midnight.
        val now = ZonedDateTime.of(LocalDateTime.of(2026, 3, 28, 22, 0), london)

        assertEquals(ZonedDateTime.of(LocalDateTime.of(2026, 3, 29, 0, 0), london).toInstant().toEpochMilli(), liveIconExpiry(LiveIconKind.Calendar, now))
    }

    @Test
    fun calendarTextIsTheWeekdayAndTheDay() {
        assertEquals(CalendarFace("SUN", "20"), calendarFace(LocalDate.of(2026, 12, 20), Locale.UK))
        assertEquals(CalendarFace("MON", "1"), calendarFace(LocalDate.of(2027, 2, 1), Locale.UK))
    }

    @Test
    fun calendarTextFollowsTheLanguage() {
        assertEquals("DIM.", calendarFace(LocalDate.of(2026, 12, 20), Locale.FRANCE).weekday)
    }

    @Test
    fun liveKindsByPackage() {
        val apps = LiveIconApps(clockPackages = setOf("com.google.android.deskclock"), calendarPackages = setOf("com.google.android.calendar"))

        assertEquals(LiveIconKind.Clock, apps.kindOf("com.google.android.deskclock"))
        assertEquals(LiveIconKind.Calendar, apps.kindOf("com.google.android.calendar"))
        assertNull(apps.kindOf("com.example.maps"))
    }

    @Test
    fun knownPackagesCountWithoutAHandler() {
        val apps = liveIconApps(defaultClockPackage = null, defaultCalendarPackage = null)

        assertEquals(LiveIconKind.Clock, apps.kindOf("com.android.deskclock"))
        assertEquals(LiveIconKind.Calendar, apps.kindOf("com.android.calendar"))
    }

    @Test
    fun theSystemsHandlersCountToo() {
        val apps = liveIconApps(defaultClockPackage = "com.nothing.clock", defaultCalendarPackage = "com.example.agenda")

        assertEquals(LiveIconKind.Clock, apps.kindOf("com.nothing.clock"))
        assertEquals(LiveIconKind.Calendar, apps.kindOf("com.example.agenda"))
    }

    @Test
    fun theChooserIsNoHandler() {
        val apps = liveIconApps(defaultClockPackage = "android", defaultCalendarPackage = "android")

        assertNull(apps.kindOf("android"))
    }
}
