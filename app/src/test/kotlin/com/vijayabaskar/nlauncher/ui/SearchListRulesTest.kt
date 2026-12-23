package com.vijayabaskar.nlauncher.ui

import com.vijayabaskar.nlauncher.commands.WebSearch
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

    private fun browseOf(vararg sections: Pair<ResultSectionKind, List<LauncherResult>>) =
        sections.map { (kind, results) -> ResultSection(kind, results) }

    private fun List<BrowseEntry>.described() = map { entry -> entry.describe() }

    @Test
    fun theShelfLeadsThenACardForEachLetter() {
        val fav = setting("fav")
        val entries = browseEntries(
            browseOf(
                ResultSectionKind.Favorites to listOf(fav),
                ResultSectionKind.Recent to listOf(row),
                ResultSectionKind.Applications to listOf(setting("alpha"), setting("Axe"), row, fav),
            ),
        )

        assertEquals(
            listOf("shelf:*Favorites,Recent", "icons:fav", "A", "alpha/First", "Axe/Last", "C", "Chrome/Only", "F", "fav/Only"),
            entries.described(),
        )
        assertEquals(entries.size, entries.map(BrowseEntry::key).toSet().size)
    }

    @Test
    fun theShelfShowsOnlyWhatWasChosen() {
        val sections = browseOf(
            ResultSectionKind.Favorites to listOf(setting("fav")),
            ResultSectionKind.Recent to listOf(row),
        )
        val recent = ShelfChoice.Section(ResultSectionKind.Recent)

        assertEquals(listOf("shelf:Favorites,*Recent", "icons:Chrome"), browseEntries(sections, shelf = recent).described())
        assertEquals(
            "a choice with nothing left in it gives way to the first",
            listOf("shelf:*Favorites", "icons:fav"),
            browseEntries(sections.take(1), shelf = recent).described(),
        )
    }

    @Test
    fun theShelfKeepsItsChoiceWhileItIsThereAndElseShowsTheFirst() {
        val choices = shelfChoices(browseOf(ResultSectionKind.Recent to listOf(row)), tags = listOf("work"))

        assertEquals(ShelfChoice.Tag("work"), shownShelf(choices, "tag:work"))
        assertEquals(ShelfChoice.Section(ResultSectionKind.Recent), shownShelf(choices, "tag:gone"))
        assertEquals("a tag alone on the shelf is the one shown", ShelfChoice.Tag("work"), shownShelf(choices.drop(1), null))
    }

    @Test
    fun anEmptyShelfIsLeftOut() {
        val sections = browseOf(ResultSectionKind.Favorites to emptyList(), ResultSectionKind.Suggested to listOf(row))

        assertEquals("a suggestion is an app", emptyList<BrowseEntry>(), browseEntries(sections))
    }

    @Test
    fun aLongShelfRunsOntoAnotherLine() {
        val favourites = (1..7).map { index -> setting("f$index") }
        val entries = browseEntries(browseOf(ResultSectionKind.Favorites to favourites))

        assertEquals(listOf(5, 2), entries.filterIsInstance<BrowseEntry.GridRow>().map { line -> line.results.size })
    }

    @Test
    fun aListInNoLetterOrderHasOneCardAndItsName() {
        val apps = listOf(setting("Beta"), setting("Alpha"), setting("Bravo"))

        assertEquals(
            listOf("label:Applications", "Beta/First", "Alpha/Middle", "Bravo/Last"),
            browseEntries(browseOf(ResultSectionKind.Applications to apps)).described(),
        )
    }

    @Test
    fun hiddenItemsKeepTheirNameUnderTheShelf() {
        val sections = browseOf(
            ResultSectionKind.Hidden to listOf(setting("old")),
            ResultSectionKind.Favorites to listOf(setting("fav")),
        )

        assertEquals(listOf("shelf:*Favorites", "icons:fav", "label:Hidden", "old/Only"), browseEntries(sections).described())
    }

    @Test
    fun theDialGoesToTheLabelOverEachLettersApps() {
        assertEquals(listOf(DialStop('A', 0), DialStop('C', 3)), dialOver("alpha", "Axe", "Chrome"))
    }

    @Test
    fun theDialsLettersRunTheWayTheListDoes() {
        assertEquals("Z to A", listOf('C', 'B', 'A'), dialOver("Chrome", "Beta", "alpha").map(DialStop::letter))
        assertEquals("numbers sort first, so they are at the top", listOf('#', 'A', 'B'), dialOver("3D", "alpha", "Beta").map(DialStop::letter))
    }

    @Test
    fun aListOrderedByUseHasNoDial() {
        assertEquals(emptyList<DialStop>(), dialOver("Chrome", "alpha", "Beta"))
    }

    @Test
    fun anAccentedNameSortedLastDoesNotTakeTheDialAway() {
        val apps = listOf("alpha", "Echo", "Zed", "Éclair").map(::setting)
        val entries = browseEntries(browseOf(ResultSectionKind.Applications to apps))

        assertEquals(listOf('A', 'E', 'Z'), dialStops(entries).map(DialStop::letter))
        assertEquals("each letter once, at its first app", listOf(1, 2, 3), dialStops(entries).map(DialStop::entry))
        assertEquals("and the late one still answers to its letter", 'E', dialLetter(entries.last(), apps.last()))
    }

    @Test
    fun oneLetterNeedsNoDial() {
        assertEquals(emptyList<DialStop>(), dialOver("alpha", "Axe"))
        assertEquals(emptyList<DialStop>(), dialOver())
    }

    private fun dialOver(vararg titles: String): List<DialStop> =
        dialStops(browseEntries(browseOf(ResultSectionKind.Applications to titles.map(::setting))))

    @Test
    fun pinnedTagsFollowTheShelfsOwnChoices() {
        val tagged = setting("tagged")
        val sections = browseOf(ResultSectionKind.Favorites to listOf(setting("fav")), ResultSectionKind.Applications to listOf(row))
        val work = ShelfChoice.Tag("work")

        assertEquals(
            listOf("shelf:*Favorites,work", "icons:fav", "C", "Chrome/Only"),
            browseEntries(sections, tags = listOf("work")).described(),
        )
        assertEquals(
            listOf("shelf:Favorites,*work", "icons:tagged", "C", "Chrome/Only"),
            browseEntries(sections, tags = listOf("work"), shelf = work, tagged = listOf(tagged)).described(),
        )
        assertEquals(
            listOf("shelf:Favorites,*work", "empty:work", "C", "Chrome/Only"),
            browseEntries(sections, tags = listOf("work"), shelf = work).described(),
        )
        assertEquals(
            "an unpinned tag is no longer a choice",
            listOf("shelf:*Favorites", "icons:fav", "C", "Chrome/Only"),
            browseEntries(sections, shelf = work, tagged = listOf(tagged)).described(),
        )
    }

    private fun BrowseEntry.describe(): String = when (this) {
        is BrowseEntry.Label -> "label:$kind"
        is BrowseEntry.LetterLabel -> letter.toString()
        is BrowseEntry.Row -> "${result.title}/$place"
        is BrowseEntry.Shelf -> "shelf:" + choices.joinToString(",") { choice ->
            val name = when (choice) {
                is ShelfChoice.Section -> choice.kind.name
                is ShelfChoice.Tag -> choice.name
            }
            if (choice == chosen) "*$name" else name
        }
        is BrowseEntry.TagEmpty -> "empty:$tag"
        is BrowseEntry.GridRow -> "icons:${results.joinToString { result -> result.title }}"
        is BrowseEntry.ProfileLocked -> "locked:$kind"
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
