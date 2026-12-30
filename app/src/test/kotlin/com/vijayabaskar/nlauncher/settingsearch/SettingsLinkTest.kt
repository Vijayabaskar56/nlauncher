package com.vijayabaskar.nlauncher.settingsearch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SettingsLinkTest {
    private val launcherEntries = SettingsCatalogEntries.filter { entry -> entry.target is SettingTarget.Launcher }

    @Test
    fun aLinkIsShortAndNamesItsPage() {
        val columns = SettingsLink.entryFor("launcher-home-columns")!!

        assertEquals("nlauncher://settings/home-columns", SettingsLink.linkTo(columns))
    }

    @Test
    fun everyLinkLeadsWhereItsSearchResultDoes() {
        launcherEntries.forEach { entry ->
            assertEquals(entry.id, (entry.target as SettingTarget.Launcher).section, SettingsLink.sectionOf(SettingsLink.linkTo(entry)))
        }
    }

    @Test
    fun aLinkSurvivesWhatOtherAppsAddToIt() {
        listOf("nlauncher://settings/gestures/", "nlauncher://settings/gestures?from=chat", "NLAUNCHER://settings/gestures#top").forEach { link ->
            assertEquals(link, LauncherSettingsSection.Gestures, SettingsLink.sectionOf(link))
        }
    }

    @Test
    fun anythingElseNamesNoPage() {
        listOf(null, "", "nlauncher://settings", "nlauncher://settings/", "nlauncher://settings/wifi", "nlauncher://other/gestures", "https://settings/gestures")
            .forEach { link -> assertNull(link, SettingsLink.sectionOf(link)) }
    }

    @Test
    fun aPhoneSettingHasNoLinkOfOurs() {
        assertNull(SettingsLink.entryFor("wifi"))
    }
}
