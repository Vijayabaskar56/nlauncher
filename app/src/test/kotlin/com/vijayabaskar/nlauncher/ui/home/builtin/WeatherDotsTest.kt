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
}
