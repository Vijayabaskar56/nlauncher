package com.vijayabaskar.nlauncher.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The weather widget's switch, location and units, stored under Home and salvaged like every Home field. */
class WeatherSettingsJsonTest {
    @Test
    fun `weather starts on, on the device location, in the locale's units`() {
        val weather = SettingsJson.decode("{}").home.weather
        assertTrue(weather.enabled)
        assertEquals(WeatherLocationMode.Device, weather.locationMode)
        assertNull(weather.place)
        assertEquals(TemperatureUnitChoice.Auto, weather.units)
    }

    @Test
    fun `a city and units survive a round trip`() {
        val weather = WeatherSettings(
            enabled = false,
            locationMode = WeatherLocationMode.Manual,
            place = WeatherPlace("Lyon, France", 45.76, 4.83),
            units = TemperatureUnitChoice.Fahrenheit,
        )
        val read = SettingsJson.decode(SettingsJson.encode(LauncherSettings(home = HomeSettings(weather = weather)))).home.weather
        assertEquals(weather, read)
    }

    @Test
    fun `a stored place is rounded to two decimals on read`() {
        val text = """{"home":{"weather":{"locationMode":"Manual","place":{"name":"Lyon","latitude":45.757813,"longitude":4.832011}}}}"""
        assertEquals(WeatherPlace("Lyon", 45.76, 4.83), SettingsJson.decode(text).home.weather.place)
    }

    @Test
    fun `a place out of range is dropped and the rest of weather kept`() {
        val text = """{"home":{"weather":{"units":"Celsius","place":{"name":"Nowhere","latitude":300,"longitude":0}}}}"""
        val weather = SettingsJson.decode(text).home.weather
        assertNull(weather.place)
        assertEquals(TemperatureUnitChoice.Celsius, weather.units)
    }

    @Test
    fun `weather survives when another Home field cannot be read`() {
        val text = """{"home":{"showClock":"yes please","weather":{"enabled":false,"units":"Fahrenheit"}}}"""
        val weather = SettingsJson.decode(text).home.weather
        assertFalse(weather.enabled)
        assertEquals(TemperatureUnitChoice.Fahrenheit, weather.units)
    }

    @Test
    fun `an unreadable place costs only the place`() {
        val text = """{"home":{"showClock":"yes please","weather":{"enabled":false,"place":{"name":"Lyon","latitude":"north"}}}}"""
        val weather = SettingsJson.decode(text).home.weather
        assertFalse(weather.enabled)
        assertNull(weather.place)
    }
}
