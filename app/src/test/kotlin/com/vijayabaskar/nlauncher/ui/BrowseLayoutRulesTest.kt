package com.vijayabaskar.nlauncher.ui

import android.content.ComponentName
import android.os.UserHandle
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.apps.LauncherProfile
import com.vijayabaskar.nlauncher.apps.ProfileKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The browse view as a grid and with profile tabs; Robolectric only to build app rows. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BrowseLayoutRulesTest {
    private fun app(label: String, profile: ProfileKind = ProfileKind.Personal, serial: Long = 0L) = AppResult(
        InstalledApp(
            component = ComponentName("com.example.${label.lowercase()}", ".Main"),
            user = UserHandle.getUserHandleForUid(0),
            userSerial = serial,
            label = label,
            profile = profile,
        ),
    )

    private val personal = listOf("Camera", "Clock", "Files", "Maps", "Phone", "Slack", "Trains").map { label -> app(label) }
    private val work = listOf(app("Mail", ProfileKind.Work, 10L), app("Teams", ProfileKind.Work, 10L))
    private val apps = (personal + work).sortedBy(LauncherResult::title)
    private val sections = listOf(
        ResultSection(ResultSectionKind.Favorites, listOf(personal[0])),
        ResultSection(ResultSectionKind.Applications, apps),
    )

    private val owner = LauncherProfile(serial = 0, kind = ProfileKind.Personal, isLocked = false)
    private val office = LauncherProfile(serial = 10, kind = ProfileKind.Work, isLocked = false)
    private val lockedSpace = LauncherProfile(serial = 11, kind = ProfileKind.Private, isLocked = true)

    @Test
    fun theGridPutsEachSectionsRowsInRowsOfTheColumnCount() {
        val entries = browseEntries(sections, gridColumns = 4)

        val grid = entries.filterIsInstance<BrowseEntry.GridRow>()
        assertEquals(listOf(1, 4, 4, 1), grid.map { row -> row.results.size })
        assertEquals(listOf(ResultSectionKind.Favorites) + List(3) { ResultSectionKind.Applications }, grid.map(BrowseEntry.GridRow::kind))
        assertTrue("the grid draws no single rows", entries.none { entry -> entry is BrowseEntry.Row })
    }

    @Test
    fun inTheGridSuggestionsLineUpWithTheOtherTiles() {
        val withSuggested = listOf(ResultSection(ResultSectionKind.Suggested, personal.take(3))) + sections
        val entries = browseEntries(withSuggested, gridColumns = 4)

        val chosen = browseEntries(withSuggested, shelf = ShelfChoice.Section(ResultSectionKind.Suggested), gridColumns = 4)
        assertEquals("favourites come first whatever order the sections do", ResultSectionKind.Favorites, entries.filterIsInstance<BrowseEntry.GridRow>().first().kind)
        assertEquals(personal.take(3), chosen.filterIsInstance<BrowseEntry.GridRow>().first { row -> row.kind == ResultSectionKind.Suggested }.results)
    }

    @Test
    fun gridKeysAreUniqueAndFollowTheRowsFirstItem() {
        val entries = browseEntries(sections + ResultSection(ResultSectionKind.Hidden, listOf(personal[0])), gridColumns = 5)

        assertEquals(entries.size, entries.map(BrowseEntry::key).toSet().size)
        assertEquals("grid:Applications-${apps[0].id}", entries.filterIsInstance<BrowseEntry.GridRow>()[1].key)
    }

    @Test
    fun inTheGridTheDialGoesToTheLineHoldingALettersFirstApp() {
        val entries = browseEntries(sections, gridColumns = 4)
        val lines = entries.filterIsInstance<BrowseEntry.GridRow>().filter { row -> row.kind == ResultSectionKind.Applications }.map(entries::indexOf)

        // Camera Clock Files Mail | Maps Phone Slack Teams | Trains
        assertEquals(
            listOf('C' to lines[0], 'F' to lines[0], 'M' to lines[0], 'P' to lines[1], 'S' to lines[1], 'T' to lines[1]),
            dialStops(entries).map { stop -> stop.letter to stop.entry },
        )
    }

    @Test
    fun onlyTheAppListsTilesAnswerToTheDial() {
        val lines = browseEntries(sections, gridColumns = 4).filterIsInstance<BrowseEntry.GridRow>()

        assertEquals("the shelf steps back whatever the letter", null, dialLetter(lines.first(), personal[0]))
        assertEquals('C', dialLetter(lines[1], personal[0]))
    }

    private fun shownApplications(entries: List<BrowseEntry>): List<LauncherResult> =
        entries.filterIsInstance<BrowseEntry.Row>().filter { row -> row.kind == ResultSectionKind.Applications }.map(BrowseEntry.Row::result)

    @Test
    fun oneProfileShowsNoTabs() {
        assertEquals(emptyList<ProfileTab>(), profileTabs(listOf(owner), emptySet()))
        assertEquals(emptyList<ProfileTab>(), profileTabs(null, emptySet()))
    }

    @Test
    fun twoProfilesShowATabEachInProfileOrder() {
        assertEquals(
            listOf(ProfileTab(ProfileKind.Personal, locked = false), ProfileTab(ProfileKind.Work, locked = false), ProfileTab(ProfileKind.Private, locked = true)),
            profileTabs(listOf(lockedSpace, office, owner), emptySet()),
        )
    }

    @Test
    fun aKindLeftOutOfSearchOrAHiddenLockedSpaceHasNoTab() {
        assertEquals(
            listOf(ProfileTab(ProfileKind.Personal, false), ProfileTab(ProfileKind.Private, true)),
            profileTabs(listOf(owner, office, lockedSpace), setOf(ProfileKind.Work.token)),
        )
        val hiddenSpace = lockedSpace.copy(hidesWhileLocked = true)
        assertEquals(emptyList<ProfileTab>(), profileTabs(listOf(owner, hiddenSpace), emptySet()))
    }

    @Test
    fun aTabThatWentAwayFallsBackToTheFirst() {
        val tabs = profileTabs(listOf(owner, office), emptySet())

        assertEquals(ProfileKind.Work, selectedProfileTab(tabs, ProfileKind.Work))
        assertEquals(ProfileKind.Personal, selectedProfileTab(tabs, ProfileKind.Private))
        assertEquals(ProfileKind.Personal, selectedProfileTab(tabs, null))
        assertEquals(null, selectedProfileTab(emptyList(), ProfileKind.Work))
    }

    @Test
    fun anotherProfileShowsItsNameAndItsAppsButNoPersonalShelf() {
        val tabs = profileTabs(listOf(owner, office), emptySet())
        val entries = browseEntries(sections, profileTabs = tabs, profileTab = ProfileKind.Work)

        assertEquals(BrowseEntry.Shelf(emptyList(), null, tabs, ProfileKind.Work), entries.first())
        assertTrue("no favourites", entries.none { entry -> entry is BrowseEntry.GridRow })
        assertEquals(work, shownApplications(entries))
    }

    @Test
    fun theOwnersProfileKeepsTheShelfBesideTheProfileButtons() {
        val tabs = profileTabs(listOf(owner, office), emptySet())
        val shelf = browseEntries(sections, profileTabs = tabs).first() as BrowseEntry.Shelf

        assertEquals(listOf(ShelfChoice.Section(ResultSectionKind.Favorites)), shelf.choices)
        assertEquals(tabs, shelf.tabs)
    }

    @Test
    fun aProfileButtonGoesThereAndBack() {
        val tabs = profileTabs(listOf(owner, office, lockedSpace), emptySet())

        assertEquals(ProfileKind.Private, toggledProfile(tabs, ProfileKind.Personal, ProfileKind.Private))
        assertEquals(ProfileKind.Work, toggledProfile(tabs, ProfileKind.Private, ProfileKind.Work))
        assertEquals(ProfileKind.Personal, toggledProfile(tabs, ProfileKind.Private, ProfileKind.Private))
    }

    @Test
    fun aLockedSpaceShowsItsLockStateInsteadOfApps() {
        val tabs = profileTabs(listOf(owner, lockedSpace), emptySet())
        val entries = browseEntries(sections, profileTabs = tabs, profileTab = ProfileKind.Private)

        assertTrue(entries.any { entry -> entry == BrowseEntry.ProfileLocked(ProfileKind.Private) })
        assertEquals(emptyList<LauncherResult>(), shownApplications(entries))
    }

    @Test
    fun withoutTabsEveryProfilesAppsShow() {
        assertEquals(apps, shownApplications(browseEntries(sections)))
    }
}
