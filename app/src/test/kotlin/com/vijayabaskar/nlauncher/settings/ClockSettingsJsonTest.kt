package com.vijayabaskar.nlauncher.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Home clock's face and next-alarm switch, stored and salvaged like every Home field. */
class ClockSettingsJsonTest {
    @Test
    fun `the clock defaults to the dot digits with the next alarm shown`() {
        val home = SettingsJson.decode("{}").home
        assertEquals(ClockFace.DotDigital, home.clockFace)
        assertTrue(home.showNextAlarm)
    }

    @Test
    fun `a chosen face and switch survive a round trip`() {
        val settings = LauncherSettings(home = HomeSettings(clockFace = ClockFace.DotAnalog, showNextAlarm = false))
        val read = SettingsJson.decode(SettingsJson.encode(settings)).home
        assertEquals(ClockFace.DotAnalog, read.clockFace)
        assertFalse(read.showNextAlarm)
    }

    @Test
    fun `an unknown face falls back to the default and keeps the rest of Home`() {
        val text = """{"home":{"clockFace":"Hologram","showNextAlarm":false,"showMedia":false}}"""
        val home = SettingsJson.decode(text).home
        assertEquals(ClockFace.DotDigital, home.clockFace)
        assertFalse(home.showNextAlarm)
        assertFalse(home.showMedia)
    }
}
