package com.vijayabaskar.nlauncher.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class OnlineSettingsJsonTest {
    @Test
    fun aCustomWikiSurvivesARoundTrip() {
        val settings = LauncherSettings(onlineResults = true, wikipediaUrl = "https://wiki.example.org")

        assertEquals(settings.wikipediaUrl, SettingsJson.decode(SettingsJson.encode(settings)).wikipediaUrl)
    }

    @Test
    fun aCustomWikiIsKeptWhenAnotherFieldIsUnreadable() {
        val settings = SettingsJson.decode("""{"theme": 3, "wikipediaUrl": "https://wiki.example.org"}""")

        assertEquals("https://wiki.example.org", settings.wikipediaUrl)
    }

    @Test
    fun noCustomWikiReadsAsTheDefault() {
        assertEquals("", SettingsJson.decode("""{"theme": 3, "wikipediaUrl": 5}""").wikipediaUrl)
        assertEquals("", SettingsJson.decode("{}").wikipediaUrl)
    }
}
