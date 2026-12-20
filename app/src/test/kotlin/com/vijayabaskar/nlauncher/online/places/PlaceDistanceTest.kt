package com.vijayabaskar.nlauncher.online.places

import org.junit.Assert.assertEquals
import org.junit.Test

class PlaceDistanceTest {
    @Test
    fun zeroBetweenAPlaceAndItself() {
        assertEquals(0.0, distanceMeters(51.5, -0.12, 51.5, -0.12), 1e-6)
    }

    @Test
    fun oneDegreeOfLatitudeIsAbout111Kilometres() {
        assertEquals(111_195.0, distanceMeters(0.0, 0.0, 1.0, 0.0), 50.0)
    }

    @Test
    fun aDegreeOfLongitudeShrinksTowardsThePoles() {
        val atEquator = distanceMeters(0.0, 0.0, 0.0, 1.0)
        val atLondon = distanceMeters(51.5, 0.0, 51.5, 1.0)

        assertEquals(atEquator * kotlin.math.cos(Math.toRadians(51.5)), atLondon, 50.0)
    }

    @Test
    fun londonToParis() {
        // Charing Cross to Notre-Dame, about 343 km as the crow flies.
        assertEquals(343_000.0, distanceMeters(51.5074, -0.1278, 48.8530, 2.3499), 2_000.0)
    }

    @Test
    fun crossesTheDateLineTheShortWay() {
        assertEquals(distanceMeters(0.0, 179.5, 0.0, 180.0) * 2, distanceMeters(0.0, 179.5, 0.0, -179.5), 1.0)
    }

    // Metric: the origin is a 1 km cell, so nothing finer than 100 m is shown, and every distance is approximate.

    @Test
    fun metricRoundsToAHundredMetres() {
        assertEquals("~100 m", formatDistance(12.0, DistanceSystem.Metric))
        assertEquals("~300 m", formatDistance(349.0, DistanceSystem.Metric))
        assertEquals("~400 m", formatDistance(351.0, DistanceSystem.Metric))
        assertEquals("~900 m", formatDistance(949.0, DistanceSystem.Metric))
    }

    @Test
    fun metricSwitchesToKilometresAtOne() {
        assertEquals("~1 km", formatDistance(950.0, DistanceSystem.Metric))
        assertEquals("~1.4 km", formatDistance(1_440.0, DistanceSystem.Metric))
        assertEquals("~9.9 km", formatDistance(9_940.0, DistanceSystem.Metric))
        assertEquals("~12 km", formatDistance(12_400.0, DistanceSystem.Metric))
    }

    @Test
    fun imperialUsesMiles() {
        assertEquals("~0.1 mi", formatDistance(20.0, DistanceSystem.Imperial))
        assertEquals("~0.5 mi", formatDistance(800.0, DistanceSystem.Imperial))
        assertEquals("~2.3 mi", formatDistance(3_700.0, DistanceSystem.Imperial))
        assertEquals("~12 mi", formatDistance(19_500.0, DistanceSystem.Imperial))
    }

    @Test
    fun decimalsFollowTheLocale() {
        assertEquals("~1,4 km", formatDistance(1_440.0, DistanceSystem.Metric, java.util.Locale.GERMANY))
        assertEquals("~1.4 km", formatDistance(1_440.0, DistanceSystem.Metric, java.util.Locale.UK))
    }

    @Test
    fun milesForTheCountriesThatSignpostThem() {
        assertEquals(DistanceSystem.Imperial, distanceSystemFor("US"))
        assertEquals(DistanceSystem.Imperial, distanceSystemFor("GB"))
        assertEquals(DistanceSystem.Imperial, distanceSystemFor("gb"))
        assertEquals(DistanceSystem.Metric, distanceSystemFor("DE"))
        assertEquals(DistanceSystem.Metric, distanceSystemFor("IN"))
        assertEquals(DistanceSystem.Metric, distanceSystemFor(""))
    }
}
