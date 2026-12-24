package com.vijayabaskar.nlauncher.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Home's battery, status bar, music player and all-day event settings, stored and salvaged like every Home field. */
class HomeSwitchesJsonTest {
    @Test
    fun `a file from before these settings keeps Home as it was`() {
        val home = SettingsJson.decode("""{"home":{"showClock":true}}""").home
        assertFalse(home.showBattery)
        assertFalse(home.hideStatusBar)
        assertEquals(emptySet<String>(), home.ignoredPlayers)
        assertTrue(home.showAllDayEvents)
    }

    @Test
    fun `changed settings survive a round trip`() {
        val saved = HomeSettings(
            showBattery = true,
            hideStatusBar = true,
            ignoredPlayers = setOf("com.example.video"),
            showAllDayEvents = false,
        )
        val home = SettingsJson.decode(SettingsJson.encode(LauncherSettings(home = saved))).home
        assertTrue(home.showBattery)
        assertTrue(home.hideStatusBar)
        assertEquals(setOf("com.example.video"), home.ignoredPlayers)
        assertFalse(home.showAllDayEvents)
    }

    @Test
    fun `a bad value costs only itself`() {
        val text = """{"home":{"showBattery":"often","hideStatusBar":true,
            "ignoredPlayers":["com.example.video",7,"not a package"],"showAllDayEvents":false}}"""
        val home = SettingsJson.decode(text).home
        assertFalse(home.showBattery)
        assertTrue(home.hideStatusBar)
        assertEquals(setOf("com.example.video"), home.ignoredPlayers)
        assertFalse(home.showAllDayEvents)
    }

    @Test
    fun `players that are not a list read as none ignored`() {
        val home = SettingsJson.decode("""{"home":{"ignoredPlayers":"com.example.video","hideStatusBar":true}}""").home
        assertEquals(emptySet<String>(), home.ignoredPlayers)
        assertTrue(home.hideStatusBar)
    }
}
