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
    fun matchesBuiltForAnEarlierQueryCannotBeLaunched() {
        assertFalse("ca typed over the list for c must not arm Enter", sectionsAnswerQuery("ca", matches, builtFor = "c"))
        assertTrue(sectionsAnswerQuery("ca", matches, builtFor = "ca"))
        assertFalse(sectionsAnswerQuery("", browse, builtFor = "c"))
    }

    private fun setting(id: String) = SettingResult(
        SettingDestination(
            id = id,
            title = id,
            keywords = emptyList(),
            target = SettingTarget.Launcher(LauncherSettingsSection.Search),
            category = SettingCategory.System,
        ),
    )

    @Test
    fun typedEntriesRunBottomUpWithTheBestRowNearestTheField() {
        val first = setting("first")
        val second = setting("second")
        val web = setting("web")
        val sections = listOf(
            ResultSection(ResultSectionKind.Results, listOf(first, second)),
            ResultSection(ResultSectionKind.Web, listOf(web)),
        )

        val entries = typedEntries(sections)

        assertEquals(
            listOf("row:first", "row:second", "label:Results", "row:web", "label:Web"),
            entries.map { entry -> entry.describe() },
        )
    }

    @Test
    fun anAnswerSitsUnderAGapNotALabel() {
        val answer = setting("answer")
        val sections = listOf(
            ResultSection(ResultSectionKind.Answer, listOf(answer)),
            ResultSection(ResultSectionKind.Results, listOf(row)),
        )

        assertEquals(
            listOf("row:answer", "gap", "row:Chrome", "label:Results"),
            typedEntries(sections).map { entry -> entry.describe() },
        )
        assertEquals(listOf("row:answer"), typedEntries(sections.take(1)).map { entry -> entry.describe() })
    }

    @Test
    fun typedEntryKeysAreUniqueEvenWhenARowShowsTwice() {
        val sections = listOf(
            ResultSection(ResultSectionKind.Results, listOf(row, row)),
            ResultSection(ResultSectionKind.Web, listOf(row)),
            ResultSection(ResultSectionKind.Answer, emptyList()),
            ResultSection(ResultSectionKind.Contacts, listOf(setting("one"))),
            ResultSection(ResultSectionKind.Contacts, listOf(setting("two"))),
        )

        val keys = typedEntries(sections).map(TypedEntry::key)

        assertEquals(keys.toSet().size, keys.size)
    }

    @Test
    fun aRowKeepsItsKeyWhenTheListAroundItChanges() {
        val before = typedEntries(listOf(ResultSection(ResultSectionKind.Results, listOf(setting("a"), row))))
        val after = typedEntries(listOf(ResultSection(ResultSectionKind.Results, listOf(row))))

        assertEquals(before.single { entry -> entry.describe() == "row:Chrome" }.key, after.first().key)
    }

    @Test
    fun browseEntriesRunTopDownWithALabelOverEachSection() {
        val favourite = setting("fav")
        val app = setting("app")
        val sections = listOf(
            ResultSection(ResultSectionKind.Favorites, listOf(favourite)),
            ResultSection(ResultSectionKind.Suggested, listOf(app)),
            ResultSection(ResultSectionKind.Applications, listOf(favourite, app)),
            ResultSection(ResultSectionKind.Recent, emptyList()),
            ResultSection(ResultSectionKind.Favorites, listOf(favourite)),
        )

        val entries = browseEntries(sections)

        assertEquals(
            listOf("label:Favorites", "Favorites:fav", "label:Applications", "Applications:fav", "Applications:app", "label:Favorites", "Favorites:fav"),
            entries.map { entry ->
                when (entry) {
                    is BrowseEntry.Label -> "label:${entry.kind}"
                    is BrowseEntry.Row -> "${entry.kind}:${(entry.result as SettingResult).setting.title}"
                    is BrowseEntry.Suggested -> "Suggested"
                }
            },
        )
        val keys = entries.map(BrowseEntry::key)
        assertEquals(keys.toSet().size, keys.size)
    }

    @Test
    fun theRailJumpsToTheApplicationsRowAtItsIndex() {
        val app = setting("app")
        val sections = listOf(
            ResultSection(ResultSectionKind.Favorites, listOf(app)),
            ResultSection(ResultSectionKind.Applications, listOf(row, app)),
        )

        val entries = browseEntries(sections)

        assertEquals(4, applicationsEntryIndex(entries, rowIndex = 1))
        assertEquals(-1, applicationsEntryIndex(entries, rowIndex = 5))
    }

    @Test
    fun suggestionsWithNoAppsDrawNothing() {
        val sections = listOf(ResultSection(ResultSectionKind.Suggested, listOf(row)))

        assertEquals(emptyList<BrowseEntry>(), browseEntries(sections))
    }

    private fun TypedEntry.describe(): String = when (this) {
        is TypedEntry.Row -> "row:${(result as SettingResult).setting.title}"
        is TypedEntry.Label -> "label:${section.kind}"
        TypedEntry.AnswerGap -> "gap"
    }

    @Test
    fun theListKeepsItsAnchorOnlyWhileItSitsThere() {
        assertTrue("a list resting at its anchor follows it", shouldKeepScrollAnchor(position = 400, previousAnchor = 400))
        assertFalse("a list the user scrolled away stays put", shouldKeepScrollAnchor(position = 120, previousAnchor = 400))
        assertTrue("the top anchor is position 0", shouldKeepScrollAnchor(position = 0, previousAnchor = 0))
    }
}
