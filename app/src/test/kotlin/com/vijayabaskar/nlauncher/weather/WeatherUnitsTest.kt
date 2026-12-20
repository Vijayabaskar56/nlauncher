package com.vijayabaskar.nlauncher.weather

import com.vijayabaskar.nlauncher.settings.TemperatureUnitChoice
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class WeatherUnitsTest {
    @Test
    fun fahrenheitWhereCldrPrefersItForWeather() {
        listOf("en-US", "es-US", "en-BS", "en-BZ", "en-KY", "es-PR", "en-PW").forEach { tag ->
            assertEquals(tag, TemperatureUnit.Fahrenheit, temperatureUnitFor(Locale.forLanguageTag(tag)))
        }
    }

    @Test
    fun celsiusEverywhereElseAndWithNoRegion() {
        listOf("en-GB", "en-IN", "fr-CA", "en-LR", "my-MM", "de", "").forEach { tag ->
            assertEquals(tag, TemperatureUnit.Celsius, temperatureUnitFor(Locale.forLanguageTag(tag)))
        }
    }

    @Test
    fun theLocalesOwnTemperatureChoiceWins() {
        assertEquals(TemperatureUnit.Celsius, temperatureUnitFor(Locale.forLanguageTag("en-US-u-mu-celsius")))
        assertEquals(TemperatureUnit.Fahrenheit, temperatureUnitFor(Locale.forLanguageTag("en-GB-u-mu-fahrenhe")))
        // Kelvin is a valid choice no weather display uses; the region decides instead.
        assertEquals(TemperatureUnit.Fahrenheit, temperatureUnitFor(Locale.forLanguageTag("en-US-u-mu-kelvin")))
        assertEquals(TemperatureUnit.Celsius, temperatureUnitFor(Locale.forLanguageTag("en-GB-u-mu-kelvin")))
    }

    @Test
    fun theSettingOverridesTheLocale() {
        val us = Locale.US
        assertEquals(TemperatureUnit.Fahrenheit, TemperatureUnitChoice.Auto.resolve(us))
        assertEquals(TemperatureUnit.Celsius, TemperatureUnitChoice.Celsius.resolve(us))
        assertEquals(TemperatureUnit.Fahrenheit, TemperatureUnitChoice.Fahrenheit.resolve(Locale.UK))
    }

    @Test
    fun degreesRoundToWholeNumbersWithoutMinusZero() {
        assertEquals(7, displayDegrees(6.7, TemperatureUnit.Celsius))
        assertEquals(44, displayDegrees(6.7, TemperatureUnit.Fahrenheit))
        assertEquals(0, displayDegrees(-0.4, TemperatureUnit.Celsius))
        assertEquals(-1, displayDegrees(-0.5, TemperatureUnit.Celsius))
        assertEquals(-40, displayDegrees(-40.0, TemperatureUnit.Fahrenheit))
        assertEquals(32, displayDegrees(0.0, TemperatureUnit.Fahrenheit))
    }

    @Test
    fun theTemperatureTextUsesATrueMinusAndADegreeSign() {
        assertEquals("7°", temperatureText(7))
        assertEquals("\u22123°", temperatureText(-3))
        assertEquals("0°", temperatureText(0))
    }
}
