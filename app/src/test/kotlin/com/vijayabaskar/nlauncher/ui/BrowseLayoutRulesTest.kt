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

        assertTrue(entries.none { entry -> entry is BrowseEntry.Suggested })
        assertEquals(personal.take(3), entries.filterIsInstance<BrowseEntry.GridRow>().first { row -> row.kind == ResultSectionKind.Suggested }.results)
    }

    @Test
    fun gridKeysAreUniqueAndFollowTheRowsFirstItem() {
        val entries = browseEntries(sections + ResultSection(ResultSectionKind.Hidden, listOf(personal[0])), gridColumns = 5)

        assertEquals(entries.size, entries.map(BrowseEntry::key).toSet().size)
        assertEquals("grid:Applications-${apps[0].id}", entries.filterIsInstance<BrowseEntry.GridRow>()[1].key)
    }

    @Test
    fun theRailJumpsToTheGridRowHoldingTheApp() {
        val entries = browseEntries(sections, gridColumns = 4)
        val gridRows = entries.filterIsInstance<BrowseEntry.GridRow>().filter { row -> row.kind == ResultSectionKind.Applications }

        assertEquals(entries.indexOf(gridRows[0]), applicationsEntryIndex(entries, 3))
        assertEquals(entries.indexOf(gridRows[1]), applicationsEntryIndex(entries, 4))
        assertEquals(entries.indexOf(gridRows[2]), applicationsEntryIndex(entries, 8))
        assertEquals(-1, applicationsEntryIndex(entries, 9))
    }

    @Test
    fun theAppsShownAreWhatTheRailIsBuiltFrom() {
        assertEquals(apps, shownApplications(browseEntries(sections, gridColumns = 4)))
        assertEquals(apps, shownApplications(browseEntries(sections)))
    }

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
    fun theTabsLeadTheAppListAndShowOnlyThatProfilesApps() {
        val tabs = profileTabs(listOf(owner, office), emptySet())
        val entries = browseEntries(sections, profileTabs = tabs, profileTab = ProfileKind.Work)

        val tabsIndex = entries.indexOfFirst { entry -> entry is BrowseEntry.ProfileTabs }
        assertEquals(BrowseEntry.ProfileTabs(tabs, ProfileKind.Work), entries[tabsIndex])
        assertTrue("the tabs name the list, so no Applications label", entries.none { entry -> entry is BrowseEntry.Label && entry.kind == ResultSectionKind.Applications })
        assertEquals(work, shownApplications(entries))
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
