package com.vijayabaskar.nlauncher.settings

import kotlinx.serialization.Serializable
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

/**
 * The weather widget's settings. It is online: it sends nothing while [enabled] or the
 * online-results switch is off. Stored under Home, so it goes to the cloud backup and to exported
 * backups with everything else; the device's own location is never stored here.
 */
@Serializable
data class WeatherSettings(
    /** On by default, like each online source's own switch; online results stay the gate. */
    val enabled: Boolean = true,
    val locationMode: WeatherLocationMode = WeatherLocationMode.Device,
    /** The place [WeatherLocationMode.Manual] shows, rounded to two decimals (about a kilometre). */
    val place: WeatherPlace? = null,
    val units: TemperatureUnitChoice = TemperatureUnitChoice.Auto,
) {
    fun sanitized(): WeatherSettings = copy(place = place?.sanitizedOrNull())
}

/** Where the forecast is for: the phone's coarse location, or a place the user chose. */
@Serializable
enum class WeatherLocationMode { Device, Manual }

/** [Auto] follows the locale, which can carry the user's own choice on Android 14 and later. */
@Serializable
enum class TemperatureUnitChoice { Auto, Celsius, Fahrenheit }

/** A place the user chose for the forecast. The coordinates have no default, so a broken place drops alone. */
@Serializable
data class WeatherPlace(
    val name: String,
    val latitude: Double,
    val longitude: Double,
) {
    /** Rounded to two decimals, named by its coordinates when it has no name, or null when it is off the map. */
    fun sanitizedOrNull(): WeatherPlace? {
        val inRange = latitude in -MAX_LATITUDE..MAX_LATITUDE && longitude in -MAX_LONGITUDE..MAX_LONGITUDE
        if (!inRange) return null
        val roundedLatitude = roundCoordinate(latitude)
        val roundedLongitude = roundCoordinate(longitude)
        val shownName = name.trim().take(MAX_NAME_LENGTH).ifEmpty { coordinatesName(roundedLatitude, roundedLongitude) }
        return WeatherPlace(shownName, roundedLatitude, roundedLongitude)
    }

    companion object {
        const val MAX_LATITUDE = 90.0
        const val MAX_LONGITUDE = 180.0
        private const val MAX_NAME_LENGTH = 80
    }
}

/** Places a coordinate at two decimals, halves away from zero, so it names a cell about a kilometre across. */
fun roundCoordinate(value: Double): Double =
    // Adding 0.0 turns -0.0 into 0.0, so a place just west of Greenwich is not written "-0.00".
    BigDecimal(value.toString()).setScale(COORDINATE_DECIMALS, RoundingMode.HALF_UP).toDouble() + 0.0

/** `13.08, 80.27`: how a place with no name is shown. */
fun coordinatesName(latitude: Double, longitude: Double): String =
    "${formatCoordinate(latitude)}, ${formatCoordinate(longitude)}"

/** A rounded coordinate in plain digits whatever the locale, as an address or a cache key needs. */
fun formatCoordinate(value: Double): String = String.format(Locale.ROOT, "%.${COORDINATE_DECIMALS}f", value)

private const val COORDINATE_DECIMALS = 2
