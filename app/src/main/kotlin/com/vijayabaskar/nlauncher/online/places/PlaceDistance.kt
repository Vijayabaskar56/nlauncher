package com.vijayabaskar.nlauncher.online.places

import java.text.NumberFormat
import java.util.Locale
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.sqrt

private const val EARTH_RADIUS_METERS = 6_371_000.0
private const val METERS_PER_KILOMETER = 1_000.0
private const val METERS_PER_MILE = 1_609.344

/** A distance under this many kilometres or miles shows a decimal. */
private const val DECIMAL_BELOW = 10.0

/** Steps in metres below a kilometre; finer would claim more than a 1 km origin cell knows. */
private const val METRE_STEP = 100.0

/** Shown before every distance: it is measured from the centre of the user's cell, not the phone. */
private const val ABOUT = "~"

enum class DistanceSystem { Metric, Imperial }

/** The great-circle distance between two points, by the haversine formula. */
fun distanceMeters(fromLatitude: Double, fromLongitude: Double, toLatitude: Double, toLongitude: Double): Double {
    val deltaLatitude = Math.toRadians(toLatitude - fromLatitude)
    val deltaLongitude = Math.toRadians(toLongitude - fromLongitude)
    val haversine = sin(deltaLatitude / 2).let { it * it } +
        cos(Math.toRadians(fromLatitude)) * cos(Math.toRadians(toLatitude)) * sin(deltaLongitude / 2).let { it * it }
    return 2 * EARTH_RADIUS_METERS * asin(sqrt(haversine.coerceIn(0.0, 1.0)))
}

/** Countries whose road signs give miles. */
private val MILE_COUNTRIES = setOf("US", "GB", "LR", "MM")

fun distanceSystemFor(country: String): DistanceSystem =
    if (country.uppercase(Locale.ROOT) in MILE_COUNTRIES) DistanceSystem.Imperial else DistanceSystem.Metric

/**
 * `~300 m`, `~1.4 km`, `~12 km`, or `~0.5 mi`. Metres come in hundreds, never under a hundred,
 * and one decimal shows below ten kilometres or miles, in [locale]'s decimal mark.
 */
fun formatDistance(meters: Double, system: DistanceSystem, locale: Locale = Locale.getDefault()): String = when (system) {
    DistanceSystem.Metric -> {
        val hundreds = max(METRE_STEP, (meters / METRE_STEP).roundToLong() * METRE_STEP)
        if (hundreds < METERS_PER_KILOMETER) {
            "$ABOUT${hundreds.roundToLong()} m"
        } else {
            "$ABOUT${large(hundreds / METERS_PER_KILOMETER, locale)} km"
        }
    }
    DistanceSystem.Imperial -> "$ABOUT${large(max(meters / METERS_PER_MILE, MIN_MILES), locale)} mi"
}

private const val MIN_MILES = 0.1

private fun large(amount: Double, locale: Locale): String {
    val format = NumberFormat.getNumberInstance(locale).apply {
        isGroupingUsed = false
        minimumFractionDigits = 0
        maximumFractionDigits = if (amount < DECIMAL_BELOW - 0.05) 1 else 0
    }
    return format.format(amount)
}
