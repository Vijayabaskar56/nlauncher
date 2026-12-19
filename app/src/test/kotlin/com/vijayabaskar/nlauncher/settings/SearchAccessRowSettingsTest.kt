package com.vijayabaskar.nlauncher.settings

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The switch behind Search's one access row: on by default, and kept once the user dismisses the row. */
class SearchAccessRowSettingsTest {
    @Test
    fun theRowShowsByDefault() {
        assertTrue(SettingsJson.decode("{}").searchAccessRow)
    }

    @Test
    fun aDismissedRowStaysDismissedAfterARead() {
        val dismissed = LauncherSettings(searchAccessRow = false)
        assertFalse(SettingsJson.decode(SettingsJson.encode(dismissed)).searchAccessRow)
    }

    @Test
    fun aDismissalSurvivesABrokenFieldElsewhere() {
        // A broken field sends the read down the salvage path, which reads each key by hand.
        assertFalse(SettingsJson.decode("""{"searchAccessRow": false, "theme": 7}""").searchAccessRow)
    }

    @Test
    fun anUnreadableValueFallsBackToShowing() {
        assertTrue(SettingsJson.decode("""{"searchAccessRow": "nope", "theme": 7}""").searchAccessRow)
    }
}
