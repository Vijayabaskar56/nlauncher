package com.vijayabaskar.nlauncher.ui

import com.vijayabaskar.nlauncher.commands.QuickAction
import com.vijayabaskar.nlauncher.commands.WebSearch
import com.vijayabaskar.nlauncher.search.RequiredAccess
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
            entries.map { entry -> entry.describe() },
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

    @Test
    fun quickActionsAreDrawnAsPillsNotRows() {
        val call = QuickActionResult(QuickAction.Call("555 0100"), display = "555 0100", takesEnter = true)
        val sections = listOf(
            ResultSection(ResultSectionKind.Results, listOf(row)),
            ResultSection(ResultSectionKind.QuickActions, listOf(call)),
        )

        assertEquals(listOf("row:Chrome", "label:Results"), typedEntries(sections).map { entry -> entry.describe() })
    }

    @Test
    fun theAccessRowSitsUnderAGapNotItsSectionsLabel() {
        val access = AccessResult(listOf(RequiredAccess.Contacts, RequiredAccess.Calendar))
        val sections = listOf(
            ResultSection(ResultSectionKind.Answer, listOf(setting("answer"))),
            ResultSection(ResultSectionKind.Results, listOf(row)),
            ResultSection(ResultSectionKind.Contacts, listOf(access)),
        )

        val entries = typedEntries(sections)

        assertEquals(
            listOf("row:answer", "gap", "row:Chrome", "label:Results", "access", "gap"),
            entries.map { entry -> entry.describe() },
        )
        val keys = entries.map(TypedEntry::key)
        assertEquals(keys.toSet().size, keys.size)
    }

    @Test
    fun aSectionWithFoundRowsKeepsItsLabelBesideTheAccessRow() {
        val access = AccessResult(listOf(RequiredAccess.Calendar))
        val sections = listOf(ResultSection(ResultSectionKind.Contacts, listOf(setting("Ann"), access)))

        assertEquals(listOf("row:Ann", "access", "label:Contacts"), typedEntries(sections).map { entry -> entry.describe() })
    }

    @Test
    fun pinnedTagsPutTheirChipsAboveTheFavouritesInPlaceOfTheirLabel() {
        val favourite = setting("fav")
        val sections = listOf(
            ResultSection(ResultSectionKind.Favorites, listOf(favourite)),
            ResultSection(ResultSectionKind.Applications, listOf(row)),
        )

        val entries = browseEntries(sections, tags = listOf("work"))

        assertEquals(
            listOf("chips", "Favorites:fav", "label:Applications", "Applications:Chrome"),
            entries.map { entry -> entry.describe() },
        )
        assertEquals(
            "with no chips to name them, the favourites keep their label",
            listOf("label:Favorites", "Favorites:fav", "label:Applications", "Applications:Chrome"),
            browseEntries(sections).map { entry -> entry.describe() },
        )
    }

    @Test
    fun hiddenItemsBetweenTheChipsAndTheFavouritesGiveThemTheirLabelBack() {
        val sections = listOf(
            ResultSection(ResultSectionKind.Hidden, listOf(setting("old"))),
            ResultSection(ResultSectionKind.Favorites, listOf(setting("fav"))),
        )

        assertEquals(
            listOf("chips", "label:Hidden", "Hidden:old", "label:Favorites", "Favorites:fav"),
            browseEntries(sections, tags = listOf("work")).map { entry -> entry.describe() },
        )
    }

    @Test
    fun aChosenTagShowsItsItemsWhereTheFavouritesWere() {
        val favourite = setting("fav")
        val tagged = setting("tagged")
        val sections = listOf(
            ResultSection(ResultSectionKind.Favorites, listOf(favourite)),
            ResultSection(ResultSectionKind.Applications, listOf(row, tagged)),
        )

        val entries = browseEntries(sections, tags = listOf("work"), shownTag = "work", tagged = listOf(tagged))

        assertEquals(
            listOf("chips", "Tag:tagged", "label:Applications", "Applications:Chrome", "Applications:tagged"),
            entries.map { entry -> entry.describe() },
        )
        val keys = entries.map(BrowseEntry::key)
        assertEquals(keys.toSet().size, keys.size)
        assertEquals(4,applicationsEntryIndex(entries, rowIndex = 1))
    }

    @Test
    fun aChosenTagWithNothingTaggedSaysSo() {
        val entries = browseEntries(emptyList(), tags = listOf("work"), shownTag = "work")

        assertEquals(listOf("chips", "empty:work"),entries.map { entry -> entry.describe() })
    }

    @Test
    fun noPinnedTagsDrawNoChips() {
        assertEquals(emptyList<BrowseEntry>(), browseEntries(emptyList(), tags = emptyList(), shownTag = "gone"))
    }

    private fun BrowseEntry.describe(): String = when (this) {
        is BrowseEntry.Label -> "label:$kind"
        is BrowseEntry.Row -> "$kind:${result.title}"
        is BrowseEntry.Suggested -> "Suggested"
        BrowseEntry.TagChips -> "chips"
        is BrowseEntry.TagEmpty -> "empty:$tag"
        is BrowseEntry.TagRow -> "Tag:${result.title}"
        is BrowseEntry.GridRow -> "grid:$kind:${results.joinToString { result -> result.title }}"
        is BrowseEntry.ProfileTabs -> "tabs:$selected"
        is BrowseEntry.ProfileLocked -> "locked:$kind"
    }

    private fun TypedEntry.describe(): String = when (this) {
        is TypedEntry.Row -> if (result is AccessResult) "access" else "row:${(result as SettingResult).setting.title}"
        is TypedEntry.Label -> "label:${section.kind}"
        is TypedEntry.Gap -> "gap"
    }

    @Test
    fun theListKeepsItsAnchorOnlyWhileItSitsThere() {
        assertTrue("a list resting at its anchor follows it", shouldKeepScrollAnchor(position = 400, previousAnchor = 400))
        assertFalse("a list the user scrolled away stays put", shouldKeepScrollAnchor(position = 120, previousAnchor = 400))
        assertTrue("the top anchor is position 0", shouldKeepScrollAnchor(position = 0, previousAnchor = 0))
    }

    @Test
    fun aRowWhoseOnlyChangeIsItsHighlightsDrawsTheSame() {
        val typedFurther = row.copy(titleHighlights = listOf(0..2))
        assertTrue(
            "a row redrew on every keystroke though nothing it shows changed",
            row.drawsSameAs(typedFurther),
        )
    }

    @Test
    fun aRowWithOtherContentDoesNotDrawTheSame() {
        val renamed = row.copy(setting = row.setting.copy(title = "Chromium"))
        assertFalse(row.drawsSameAs(renamed))
        val searchC = CommandResult(WebSearch(engineName = "Google", terms = "c", url = "https://google.com/?q=c"))
        val searchCa = CommandResult(WebSearch(engineName = "Google", terms = "ca", url = "https://google.com/?q=ca"))
        assertFalse("the web row shows the typed terms", searchC.drawsSameAs(searchCa))
    }
}
