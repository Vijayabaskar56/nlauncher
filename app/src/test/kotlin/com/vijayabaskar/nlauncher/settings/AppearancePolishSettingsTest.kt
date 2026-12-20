package com.vijayabaskar.nlauncher.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Batch 12's settings: themed icons for every app, live icons, legacy icon room and the keyboard on opening Search. */
class AppearancePolishSettingsTest {
    @Test
    fun defaultsKeepTodaysLook() {
        val settings = SettingsJson.decode("{}")

        assertFalse(settings.icons.forceThemedIcons)
        assertTrue(settings.icons.liveIcons)
        assertEquals(0, settings.icons.legacyIconInset)
        assertTrue(settings.searchOpensKeyboard)
    }

    @Test
    fun eachSurvivesARoundTrip() {
        val changed = LauncherSettings(
            icons = IconSettings(themedIcons = true, forceThemedIcons = true, liveIcons = false, legacyIconInset = 12),
            searchOpensKeyboard = false,
        )

        val read = SettingsJson.decode(SettingsJson.encode(changed))

        assertEquals(changed.icons, read.icons)
        assertFalse(read.searchOpensKeyboard)
    }

    @Test
    fun eachSurvivesTheSalvagePath() {
        val read = SettingsJson.decode(
            """{"theme": 7, "searchOpensKeyboard": false, "icons": {"forceThemedIcons": true, "liveIcons": "nope", "legacyIconInset": 20}}""",
        )

        assertTrue(read.icons.forceThemedIcons)
        assertTrue(read.icons.liveIcons)
        assertEquals(20, read.icons.legacyIconInset)
        assertFalse(read.searchOpensKeyboard)
    }
}
