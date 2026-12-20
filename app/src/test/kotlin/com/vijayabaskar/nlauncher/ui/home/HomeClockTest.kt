package com.vijayabaskar.nlauncher.ui.home

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class HomeClockTest {
    private val utc = ZoneId.of("UTC")
    private val afternoon = ZonedDateTime.of(2026, 12, 17, 15, 30, 0, 0, utc)
    private val noon = ZonedDateTime.of(2026, 12, 17, 12, 45, 0, 0, utc)

    @Test
    fun `a 12 hour locale shows the home clock without a day period`() {
        assertEquals("12:45", formatClockTime(noon, Locale.US, is24Hour = false))
        assertEquals("3:30", formatClockTime(afternoon, Locale.US, is24Hour = false))
        assertEquals("3:30", formatClockTime(afternoon, Locale.UK, is24Hour = false))
        assertEquals("3:30", formatClockTime(afternoon, Locale.forLanguageTag("ja-JP"), is24Hour = false))
    }

    @Test
    fun `a 24 hour preference shows 24 hour time`() {
        assertEquals("15:30", formatClockTime(afternoon, Locale.US, is24Hour = true))
        assertEquals("15:30", formatClockTime(afternoon, Locale.GERMANY, is24Hour = true))
    }

    @Test
    fun `the dot face draws every locale's time with its own digits`() {
        val tags = listOf("fi-FI", "da-DK", "ar-EG", "fa-IR", "hi-IN", "fr-CA", "nb-NO", "ja-JP")
        for (tag in tags) {
            val locale = Locale.forLanguageTag(tag)
            val shown = formatClockTime(afternoon, locale, is24Hour = true)
            assertEquals("dot time for $tag ($shown)", "15:30", com.vijayabaskar.nlauncher.ui.home.clock.dotTimeText(shown))
        }
    }

    @Test
    fun `the clock figure never carries a day period marker`() {
        val locales = listOf(Locale.US, Locale.UK, Locale.GERMANY, Locale.forLanguageTag("nb-NO"), Locale.JAPAN)
        for (locale in locales) {
            val time = formatClockTime(afternoon, locale, is24Hour = false)
            assertEquals("no day period in $locale: $time", false, time.any { it.isLetter() && it != 'h' && it != 'm' })
        }
    }

    @Test
    fun `stripDayPeriod drops an unquoted day period and its adjoining space`() {
        assertEquals("h:mm", stripDayPeriod("h:mm a"))
        assertEquals("h:mm", stripDayPeriod("ah:mm"))
        assertEquals("h:mm", stripDayPeriod("a h:mm"))
        assertEquals("h:mm", stripDayPeriod("h:mm a\u00A0"))
        assertEquals("HH:mm", stripDayPeriod("HH:mm"))
        assertEquals("'at' HH:mm", stripDayPeriod("'at' HH:mm"))
    }
}
