package com.vijayabaskar.nlauncher.weather

/** The launcher's own dot-matrix weather pictures. */
enum class WeatherGlyph { Sun, Moon, PartSun, PartMoon, Cloud, Rain, Snow, Storm, Fog }

/** What the sky is doing, in the words the widget shows. */
enum class WeatherCondition {
    Clear,
    Fair,
    PartlyCloudy,
    Cloudy,
    Fog,
    LightRain,
    Rain,
    HeavyRain,
    Sleet,
    LightSnow,
    Snow,
    HeavySnow,
    Thunder,
}

data class WeatherSymbol(val condition: WeatherCondition, val glyph: WeatherGlyph)

/** What a code this build does not know reads as: a plain cloud, never a wrong sun. */
val UnknownSymbol = WeatherSymbol(WeatherCondition.Cloudy, WeatherGlyph.Cloud)

/**
 * MET Norway's `symbol_code` as one of the launcher's conditions and glyphs. Read by rule rather
 * than a table of codes, so the 41 published codes and their `_day`, `_night` and
 * `_polartwilight` forms all land somewhere sensible: thunder wins over what falls, snow and sleet
 * over rain. Polar twilight counts as day, since the sky is lit.
 */
fun weatherSymbolFor(code: String): WeatherSymbol {
    val base = code.trim().substringBefore('_')
    val night = code.trim().endsWith("_night")
    // MET's light sleet and snow showers with thunder are spelled "lightssleet…" and "lightssnow…".
    val light = base.startsWith("light")
    val heavy = base.startsWith("heavy")
    return when {
        "thunder" in base -> WeatherSymbol(WeatherCondition.Thunder, WeatherGlyph.Storm)
        "sleet" in base -> WeatherSymbol(WeatherCondition.Sleet, WeatherGlyph.Snow)
        "snow" in base -> WeatherSymbol(
            when {
                light -> WeatherCondition.LightSnow
                heavy -> WeatherCondition.HeavySnow
                else -> WeatherCondition.Snow
            },
            WeatherGlyph.Snow,
        )
        "rain" in base -> WeatherSymbol(
            when {
                light -> WeatherCondition.LightRain
                heavy -> WeatherCondition.HeavyRain
                else -> WeatherCondition.Rain
            },
            WeatherGlyph.Rain,
        )
        base == "fog" -> WeatherSymbol(WeatherCondition.Fog, WeatherGlyph.Fog)
        base == "clearsky" -> WeatherSymbol(WeatherCondition.Clear, if (night) WeatherGlyph.Moon else WeatherGlyph.Sun)
        base == "fair" -> WeatherSymbol(WeatherCondition.Fair, if (night) WeatherGlyph.Moon else WeatherGlyph.Sun)
        base == "partlycloudy" -> WeatherSymbol(WeatherCondition.PartlyCloudy, if (night) WeatherGlyph.PartMoon else WeatherGlyph.PartSun)
        else -> UnknownSymbol
    }
}
