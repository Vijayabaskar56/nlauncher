package com.vijayabaskar.nlauncher.ui.home.builtin

import com.vijayabaskar.nlauncher.weather.WeatherGlyph
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherDotsTest {
    @Test
    fun everyGlyphFillsTheSameGridAndHasDots() {
        WeatherGlyph.entries.forEach { glyph ->
            val art = WeatherDots.glyph(glyph)
            assertEquals("$glyph rows", WeatherDots.GLYPH_ROWS, art.rows)
            assertEquals("$glyph columns", WeatherDots.GLYPH_COLUMNS, art.columns)
            assertTrue("$glyph has dots", art.lit.count { it } > 10)
        }
    }

    @Test
    fun noTwoGlyphsLookAlike() {
        val drawings = WeatherGlyph.entries.map { glyph -> WeatherDots.glyph(glyph).lit }
        assertEquals(drawings.size, drawings.distinct().size)
    }

    @Test
    fun aTemperatureIsDigitsAMinusAndADegreeWithOneColumnBetween() {
        val seven = WeatherDots.text("7°")
        assertEquals(7, seven.rows)
        assertEquals(5 + 1 + 3, seven.columns)

        val minusTwelve = WeatherDots.text("\u221212°")
        assertEquals(3 + 1 + 5 + 1 + 5 + 1 + 3, minusTwelve.columns)
    }

    @Test
    fun aCharacterWithoutDotsTakesOneEmptyColumn() {
        val text = WeatherDots.text("7x")
        assertEquals(5 + 1 + 1, text.columns)
        assertNotEquals(0, text.lit.count { it })
    }

    @Test
    fun layoutsFollowTheSpan() {
        assertEquals(WeatherLayout.Blob, weatherLayoutFor(spanW = 2, spanH = 2))
        assertEquals(WeatherLayout.Blob, weatherLayoutFor(spanW = 1, spanH = 1))
        assertEquals(WeatherLayout.Blob, weatherLayoutFor(spanW = 2, spanH = 4))
        assertEquals(WeatherLayout.Strip, weatherLayoutFor(spanW = 4, spanH = 1))
        assertEquals(WeatherLayout.Hours, weatherLayoutFor(spanW = 4, spanH = 2))
        assertEquals(WeatherLayout.Hours, weatherLayoutFor(spanW = 3, spanH = 2))
        assertEquals(WeatherLayout.Days, weatherLayoutFor(spanW = 4, spanH = 3))
        assertEquals(WeatherLayout.Days, weatherLayoutFor(spanW = 5, spanH = 5))
    }

    @Test
    fun narrowerWidgetsShowFewerHours() {
        assertEquals(4, hourCountFor(spanW = 3))
        assertEquals(5, hourCountFor(spanW = 4))
        assertEquals(6, hourCountFor(spanW = 6))
    }

    // Inner plate sizes of a 412 dp phone, 4 columns: 344 wide; 4x2 is 222 tall at 5 rows, 289 at 4, 146 at 7.

    @Test
    fun aFiveRowFourByTwoFillsItsHeaderAndLeavesDaysOut() {
        val sizes = weatherFullSizes(width = 344f, height = 222f, temperatureColumns = 9, daysWanted = false)
        assertEquals(false, sizes.showDays)
        assertTrue(sizes.headerGlyph in 90f..120f)
        assertTrue(sizes.hourGlyph > 16f)
    }

    @Test
    fun aTallFourByTwoShowsTheDaysToo() {
        assertTrue(weatherFullSizes(width = 344f, height = 289f, temperatureColumns = 9, daysWanted = false).showDays)
    }

    @Test
    fun aShortFourByTwoShrinksItsHeaderToFit() {
        val sizes = weatherFullSizes(width = 344f, height = 146f, temperatureColumns = 9, daysWanted = false)
        assertEquals(146f * 0.12f, sizes.hourGlyph, 0.01f)
        assertEquals(146f - sizes.hourGlyph - HOUR_TEXT_DP - SECTION_GAP_DP, sizes.headerGlyph, 0.01f)
    }

    @Test
    fun aLongTemperatureNarrowsTheGlyphSoTheConditionKeepsItsRoom() {
        val short = weatherFullSizes(width = 344f, height = 343f, temperatureColumns = 9, daysWanted = true)
        val long = weatherFullSizes(width = 344f, height = 343f, temperatureColumns = 19, daysWanted = true)
        assertTrue(long.headerGlyph < short.headerGlyph)
        val used = long.headerGlyph / WeatherDots.GLYPH_ROWS * (WeatherDots.GLYPH_COLUMNS + 19) + HEADER_GAPS_DP + HEADER_TEXT_MIN_DP
        assertTrue(used <= 344.01f)
    }
}
