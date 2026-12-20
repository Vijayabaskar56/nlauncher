package com.vijayabaskar.nlauncher.weather

import com.vijayabaskar.nlauncher.settings.TemperatureUnitChoice
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

enum class TemperatureUnit { Celsius, Fahrenheit }

/**
 * Regions where CLDR's weather usage prefers Fahrenheit (`supplemental/units.xml`,
 * `category="temperature" usage="weather"`).
 */
private val FAHRENHEIT_REGIONS = setOf("BS", "BZ", "KY", "PR", "PW", "US")

/** The Unicode locale extension that carries the user's own unit choice (Android 14 regional preferences). */
private const val MEASURE_UNIT_KEY = "mu"

/** The unit [locale] reads temperatures in: its own `mu` choice when it has one, else its region's. */
fun temperatureUnitFor(locale: Locale): TemperatureUnit = when (locale.getUnicodeLocaleType(MEASURE_UNIT_KEY)) {
    "celsius" -> TemperatureUnit.Celsius
    "fahrenhe" -> TemperatureUnit.Fahrenheit
    else -> if (locale.country.uppercase(Locale.ROOT) in FAHRENHEIT_REGIONS) TemperatureUnit.Fahrenheit else TemperatureUnit.Celsius
}

fun TemperatureUnitChoice.resolve(locale: Locale): TemperatureUnit = when (this) {
    TemperatureUnitChoice.Auto -> temperatureUnitFor(locale)
    TemperatureUnitChoice.Celsius -> TemperatureUnit.Celsius
    TemperatureUnitChoice.Fahrenheit -> TemperatureUnit.Fahrenheit
}

/** Whole degrees in [unit], halves away from zero, so -0.4 shows as 0 and never as "-0". */
fun displayDegrees(celsius: Double, unit: TemperatureUnit): Int {
    val value = when (unit) {
        TemperatureUnit.Celsius -> celsius
        TemperatureUnit.Fahrenheit -> celsius * FAHRENHEIT_PER_CELSIUS + FAHRENHEIT_OFFSET
    }
    return BigDecimal(value.toString()).setScale(0, RoundingMode.HALF_UP).toInt()
}

/** `7°`, `−3°`: a true minus sign, which lines up with the digits where a hyphen sits low. */
fun temperatureText(degrees: Int): String = if (degrees < 0) "$MINUS_SIGN${-degrees}°" else "$degrees°"

const val MINUS_SIGN = '\u2212'
private const val FAHRENHEIT_PER_CELSIUS = 9.0 / 5.0
private const val FAHRENHEIT_OFFSET = 32.0
