package com.vijayabaskar.nlauncher.ui

import com.vijayabaskar.nlauncher.settingsearch.LauncherSettingsSection
import com.vijayabaskar.nlauncher.settingsearch.SettingCategory
import com.vijayabaskar.nlauncher.settingsearch.SettingDestination
import com.vijayabaskar.nlauncher.settingsearch.SettingTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchListRulesTest {
    private val row = SettingResult(
        SettingDestination(
            id = "setting:chrome",
            title = "Chrome",
            keywords = emptyList(),
            target = SettingTarget.Launcher(LauncherSettingsSection.Search),
            category = SettingCategory.System,
        ),
    )
    private val browse = listOf(
        ResultSection(ResultSectionKind.Favorites, listOf(row)),
        ResultSection(ResultSectionKind.Applications, listOf(row)),
    )
    private val matches = listOf(ResultSection(ResultSectionKind.Results, listOf(row)))

    @Test
    fun theSectionsDecideTheViewNotTheQuery() {
        assertEquals(SearchListMode.Browse, searchListMode("", browse))
        assertEquals(SearchListMode.Matches, searchListMode("ch", matches))
    }

    @Test
    fun aFirstKeystrokeKeepsTheBrowseListUntilItsMatchesArrive() {
        assertEquals(
            "drawing match rows from browse sections showed a no-results line for a frame",
            SearchListMode.Browse,
            searchListMode("c", browse),
        )
    }

    @Test
    fun clearingTheQueryKeepsTheMatchesUntilTheBrowseListArrives() {
        assertEquals(
            "drawing the browse view from match sections showed an empty list for a frame",
            SearchListMode.Matches,
            searchListMode("", matches),
        )
    }

    @Test
    fun noSectionsFollowTheQuery() {
        assertEquals(SearchListMode.Browse, searchListMode("", emptyList()))
        assertEquals("a query with nothing found shows no results", SearchListMode.Matches, searchListMode("zz", emptyList()))
    }

    @Test
    fun onlySectionsThatAnswerTheCurrentQueryCanBeLaunched() {
        assertTrue(sectionsAnswerQuery("", browse))
        assertTrue(sectionsAnswerQuery("ch", matches))
        assertFalse("Enter during a keystroke must not launch a favourite", sectionsAnswerQuery("c", browse))
        assertFalse(sectionsAnswerQuery("", matches))
    }

    @Test
    fun theListKeepsItsAnchorOnlyWhileItSitsThere() {
        assertTrue("a list resting at its anchor follows it", shouldKeepScrollAnchor(position = 400, previousAnchor = 400))
        assertFalse("a list the user scrolled away stays put", shouldKeepScrollAnchor(position = 120, previousAnchor = 400))
        assertTrue("the top anchor is position 0", shouldKeepScrollAnchor(position = 0, previousAnchor = 0))
    }
}
