package com.vijayabaskar.nlauncher.commands

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QueryClassifierTest {
    /** A Sunday. */
    private val today = LocalDate.of(2026, 12, 20)

    private fun classify(query: String) = classifyQuery(query, today)

    @Test
    fun blankQueryIsNothing() {
        assertNull(classify("   "))
    }

    @Test
    fun plainWordsAreText() {
        assertEquals(QueryKind.Text("pizza near me"), classify("  pizza near me "))
    }

    // Phone numbers.

    @Test
    fun digitsAreAPhoneNumber() {
        assertEquals(QueryKind.PhoneNumber("5550142"), classify("5550142"))
    }

    @Test
    fun formattedInternationalNumberIsAPhoneNumber() {
        assertEquals(QueryKind.PhoneNumber("+44 20 7946 0958"), classify("+44 20 7946 0958"))
        assertEquals(QueryKind.PhoneNumber("(555) 014-2000"), classify("(555) 014-2000"))
    }

    @Test
    fun aPlusWithNoNumberYetIsText() {
        assertEquals(QueryKind.Text("+"), classify("+"))
        assertEquals(QueryKind.Text("+"), classify(" + "))
    }

    @Test
    fun shortNumberIsNotAPhoneNumber() {
        assertEquals(QueryKind.Text("48"), classify("48"))
        assertEquals(QueryKind.Text("2026"), classify("2026"))
    }

    @Test
    fun decimalNumberIsNotAPhoneNumber() {
        assertEquals(QueryKind.Text("3.14159"), classify("3.14159"))
    }

    @Test
    fun sumIsNotAPhoneNumber() {
        assertEquals(QueryKind.Text("12-4"), classify("12-4"))
        assertEquals(QueryKind.Text("12345*2"), classify("12345*2"))
    }

    @Test
    fun plusInsideANumberIsNotAPhoneNumber() {
        assertEquals(QueryKind.Text("55501+42"), classify("55501+42"))
    }

    @Test
    fun overlongDigitRunIsNotAPhoneNumber() {
        assertEquals(QueryKind.Text("1234567890123456"), classify("1234567890123456"))
    }

    // Email addresses and links.

    @Test
    fun addressIsAnEmail() {
        assertEquals(QueryKind.EmailAddress("maya.r+news@example.co.uk"), classify("maya.r+news@example.co.uk"))
    }

    @Test
    fun atSignWithoutDomainIsText() {
        assertEquals(QueryKind.Text("me@home"), classify("me@home"))
    }

    @Test
    fun domainIsALink() {
        assertEquals(QueryKind.Link(OpenLink(url = "https://example.com", display = "example.com")), classify("example.com"))
    }

    @Test
    fun ipAddressIsALinkNotAPhoneNumber() {
        assertEquals(QueryKind.Link(OpenLink(url = "http://192.168.1.1", display = "192.168.1.1")), classify("192.168.1.1"))
    }

    // Times of day.

    @Test
    fun hourWithMeridiemIsATime() {
        assertEquals(QueryKind.TimeOfDay(7, 0), classify("7am"))
        assertEquals(QueryKind.TimeOfDay(19, 0), classify("7 PM"))
        assertEquals(QueryKind.TimeOfDay(19, 30), classify("7:30pm"))
        assertEquals(QueryKind.TimeOfDay(7, 30), classify("7.30 a.m."))
    }

    @Test
    fun twelveOClockFollowsTheMeridiem() {
        assertEquals(QueryKind.TimeOfDay(0, 15), classify("12:15am"))
        assertEquals(QueryKind.TimeOfDay(12, 0), classify("12pm"))
    }

    @Test
    fun twentyFourHourClockIsATime() {
        assertEquals(QueryKind.TimeOfDay(7, 30), classify("07:30"))
        assertEquals(QueryKind.TimeOfDay(16, 30), classify("16:30"))
        assertEquals(QueryKind.TimeOfDay(16, 30), classify("at 16:30"))
    }

    @Test
    fun impossibleTimeIsText() {
        assertEquals(QueryKind.Text("25:00"), classify("25:00"))
        assertEquals(QueryKind.Text("7:75"), classify("7:75"))
        assertEquals(QueryKind.Text("13pm"), classify("13pm"))
    }

    @Test
    fun bareNumberIsNotATime() {
        assertEquals(QueryKind.Text("7"), classify("7"))
        assertEquals(QueryKind.Text("7.30"), classify("7.30"))
    }

    // Durations.

    @Test
    fun amountWithAUnitIsADuration() {
        assertEquals(QueryKind.Duration(600), classify("10 min"))
        assertEquals(QueryKind.Duration(600), classify("10m"))
        assertEquals(QueryKind.Duration(30), classify("30 s"))
        assertEquals(QueryKind.Duration(90), classify("90 seconds"))
        assertEquals(QueryKind.Duration(7_200), classify("2 hours"))
    }

    @Test
    fun hoursAndMinutesAddUp() {
        assertEquals(QueryKind.Duration(5_400), classify("1h30"))
        assertEquals(QueryKind.Duration(5_400), classify("1h 30m"))
        assertEquals(QueryKind.Duration(5_430), classify("1 hr 30 min 30 sec"))
    }

    @Test
    fun timerWordAroundADurationIsKept() {
        assertEquals(QueryKind.Duration(300), classify("timer 5 min"))
        assertEquals(QueryKind.Duration(300), classify("5 min timer"))
    }

    @Test
    fun durationPastADayOrOfNothingIsText() {
        assertEquals(QueryKind.Text("25 h"), classify("25 h"))
        assertEquals(QueryKind.Text("0 min"), classify("0 min"))
    }

    @Test
    fun conversionIsNotADuration() {
        assertEquals(QueryKind.Text("10 min in s"), classify("10 min in s"))
    }

    // Dates.

    @Test
    fun relativeDaysAreDates() {
        assertEquals(QueryKind.Day(today, title = null), classify("today"))
        assertEquals(QueryKind.Day(today.plusDays(1), title = null), classify("Tomorrow"))
    }

    @Test
    fun weekdayIsTheNextOneFromToday() {
        assertEquals(QueryKind.Day(LocalDate.of(2026, 12, 25), title = null), classify("friday"))
        assertEquals(QueryKind.Day(today, title = null), classify("sunday"))
    }

    @Test
    fun dayAndMonthNameIsTheNextSuchDay() {
        assertEquals(QueryKind.Day(LocalDate.of(2026, 12, 24), title = null), classify("24 dec"))
        assertEquals(QueryKind.Day(LocalDate.of(2027, 3, 3), title = null), classify("March 3rd"))
        assertEquals(QueryKind.Day(LocalDate.of(2027, 12, 1), title = null), classify("1 December 2027"))
        assertEquals(QueryKind.Day(LocalDate.of(2027, 1, 5), title = null), classify("Jan 5, 2027"))
    }

    @Test
    fun pastDayWithoutAYearIsNextYears() {
        assertEquals(QueryKind.Day(LocalDate.of(2027, 12, 1), title = null), classify("1 dec"))
    }

    @Test
    fun numericDatesAreDates() {
        assertEquals(QueryKind.Day(LocalDate.of(2027, 1, 5), title = null), classify("2027-01-05"))
        assertEquals(QueryKind.Day(LocalDate.of(2026, 12, 24), title = null), classify("24/12"))
        assertEquals(QueryKind.Day(LocalDate.of(2027, 2, 3), title = null), classify("3/2/2027"))
        assertEquals(QueryKind.Day(LocalDate.of(2027, 2, 3), title = null), classify("3.2.2027"))
    }

    @Test
    fun monthFirstLocaleReadsSlashDatesMonthFirst() {
        assertEquals(QueryKind.Day(LocalDate.of(2027, 3, 2), title = null), classifyQuery("3/2/2027", today, dayFirst = false))
    }

    @Test
    fun impossibleDateIsText() {
        assertEquals(QueryKind.Text("31/2"), classify("31/2"))
        assertEquals(QueryKind.Text("2027-13-01"), classify("2027-13-01"))
    }

    @Test
    fun wordsAroundADateBecomeItsTitle() {
        assertEquals(QueryKind.Day(today.plusDays(1), title = "dinner with Maya"), classify("dinner with Maya tomorrow"))
        assertEquals(QueryKind.Day(LocalDate.of(2026, 12, 24), title = "party"), classify("party on 24 dec"))
        assertEquals(QueryKind.Day(LocalDate.of(2026, 12, 25), title = "dentist"), classify("friday dentist"))
    }

    @Test
    fun monthNameAloneIsText() {
        assertEquals(QueryKind.Text("may"), classify("may"))
        assertEquals(QueryKind.Text("march madness"), classify("march madness"))
    }

    // Coordinates.

    @Test
    fun latitudeAndLongitudeAreCoordinates() {
        assertEquals(QueryKind.Coordinates(48.8584, 2.2945), classify("48.8584, 2.2945"))
        assertEquals(QueryKind.Coordinates(-33.8568, 151.2153), classify("-33.8568 151.2153"))
        assertEquals(QueryKind.Coordinates(48.8584, 2.2945), classify("geo:48.8584,2.2945"))
    }

    @Test
    fun outOfRangeCoordinatesAreText() {
        assertEquals(QueryKind.Text("91.5, 2.5"), classify("91.5, 2.5"))
    }

    @Test
    fun wholeNumberPairIsNotCoordinates() {
        assertEquals(QueryKind.Text("48, 2"), classify("48, 2"))
    }
}
