package com.vijayabaskar.nlauncher.weather

import org.junit.Assert.assertEquals
import org.junit.Test

class WeatherSymbolsTest {
    /** Every code MET publishes, with its day, night and polar twilight forms where it has them. */
    private val publishedCodes: List<String> = javaClass.getResource("/weather/met-symbols.csv")!!.readText()
        .lines()
        .filter { line -> line.isNotBlank() && !line.startsWith("#") }
        .flatMap { line ->
            val (code, variants) = line.split(',')
            if (variants.trim() == "1") listOf("${code}_day", "${code}_night", "${code}_polartwilight") else listOf(code)
        }

    @Test
    fun everyPublishedCodeGetsAKnownConditionNotTheFallback() {
        val unknown = publishedCodes.filter { code -> weatherSymbolFor(code) == UnknownSymbol && !code.startsWith("cloudy") }

        assertEquals(emptyList<String>(), unknown)
        assertEquals(41, publishedCodes.map { code -> code.substringBefore('_') }.distinct().size)
    }

    @Test
    fun thunderWinsOverWhatFalls() {
        val storms = publishedCodes.filter { code -> "thunder" in code }.map(::weatherSymbolFor).distinct()

        assertEquals(listOf(WeatherSymbol(WeatherCondition.Thunder, WeatherGlyph.Storm)), storms)
    }

    @Test
    fun rainSleetAndSnowByStrength() {
        assertEquals(WeatherSymbol(WeatherCondition.LightRain, WeatherGlyph.Rain), weatherSymbolFor("lightrainshowers_day"))
        assertEquals(WeatherSymbol(WeatherCondition.Rain, WeatherGlyph.Rain), weatherSymbolFor("rain"))
        assertEquals(WeatherSymbol(WeatherCondition.HeavyRain, WeatherGlyph.Rain), weatherSymbolFor("heavyrainshowers_night"))
        assertEquals(WeatherSymbol(WeatherCondition.Sleet, WeatherGlyph.Snow), weatherSymbolFor("lightsleet"))
        assertEquals(WeatherSymbol(WeatherCondition.LightSnow, WeatherGlyph.Snow), weatherSymbolFor("lightsnow"))
        assertEquals(WeatherSymbol(WeatherCondition.Snow, WeatherGlyph.Snow), weatherSymbolFor("snowshowers_polartwilight"))
        assertEquals(WeatherSymbol(WeatherCondition.HeavySnow, WeatherGlyph.Snow), weatherSymbolFor("heavysnow"))
    }

    @Test
    fun clearAndFairSkiesFollowDayAndNight() {
        assertEquals(WeatherSymbol(WeatherCondition.Clear, WeatherGlyph.Sun), weatherSymbolFor("clearsky_day"))
        assertEquals(WeatherSymbol(WeatherCondition.Clear, WeatherGlyph.Moon), weatherSymbolFor("clearsky_night"))
        assertEquals(WeatherSymbol(WeatherCondition.Fair, WeatherGlyph.Sun), weatherSymbolFor("fair_polartwilight"))
        assertEquals(WeatherSymbol(WeatherCondition.Fair, WeatherGlyph.Moon), weatherSymbolFor("fair_night"))
        assertEquals(WeatherSymbol(WeatherCondition.PartlyCloudy, WeatherGlyph.PartSun), weatherSymbolFor("partlycloudy_day"))
        assertEquals(WeatherSymbol(WeatherCondition.PartlyCloudy, WeatherGlyph.PartMoon), weatherSymbolFor("partlycloudy_night"))
    }

    @Test
    fun cloudFogAndAnythingNewReadAsCloud() {
        assertEquals(WeatherSymbol(WeatherCondition.Cloudy, WeatherGlyph.Cloud), weatherSymbolFor("cloudy"))
        assertEquals(WeatherSymbol(WeatherCondition.Fog, WeatherGlyph.Fog), weatherSymbolFor("fog"))
        assertEquals(UnknownSymbol, weatherSymbolFor("volcanicash_day"))
        assertEquals(UnknownSymbol, weatherSymbolFor(""))
    }
}
