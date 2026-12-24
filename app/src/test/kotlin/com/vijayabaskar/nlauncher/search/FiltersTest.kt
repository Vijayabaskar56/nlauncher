package com.vijayabaskar.nlauncher.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FiltersTest {
    private val all = ResultFilter.entries.toSet() - ResultFilter.Notes

    @Test
    fun notesAreAKindOnlyWhileTheirAppIsInstalled() {
        val without = SearchFilters.fromDefaults(emptySet())
        val with = SearchFilters.fromDefaults(emptySet(), hasNotes = true)

        assertFalse(ResultFilter.Notes in without.kinds)
        assertFalse(without.runs(SearchProviderId.Notes))
        assertTrue(ResultFilter.Notes in with.kinds)
        assertTrue(with.runs(SearchProviderId.Notes))
        assertFalse(with.isNarrowed)
        assertEquals(with, with.toggled(ResultFilter.Notes).reset())
    }

    @Test
    fun removingNotesNeverLeavesSearchWithoutAKind() {
        val onlyNotes = all.map(ResultFilter::token).toSet()

        assertEquals(setOf(ResultFilter.Notes), SearchFilters.fromDefaults(onlyNotes, hasNotes = true).shown)
        assertEquals(all, SearchFilters.fromDefaults(onlyNotes, hasNotes = false).shown)
    }

    @Test
    fun withNothingStoredEveryKindShows() {
        val filters = SearchFilters.fromDefaults(emptySet())

        assertEquals(all, filters.shown)
        assertFalse(filters.isNarrowed)
        assertFalse(filters.showHidden)
    }

    @Test
    fun defaultsAreStoredAsTheKindsTurnedOffSoANewKindShows() {
        val filters = SearchFilters.fromDefaults(setOf("files", "articles"))

        assertEquals(all - ResultFilter.Files - ResultFilter.Articles, filters.shown)
        assertFalse("the session starts at the defaults, which is not narrowed", filters.isNarrowed)
    }

    @Test
    fun anUnknownStoredTokenIsIgnored() {
        assertEquals(all - ResultFilter.Files, SearchFilters.fromDefaults(setOf("files", "holograms")).shown)
    }

    @Test
    fun defaultsThatTurnEverythingOffShowEverything() {
        assertEquals(all, SearchFilters.fromDefaults(ResultFilter.entries.map(ResultFilter::token).toSet()).shown)
    }

    @Test
    fun theFirstTapOnAKindShowsOnlyThatKind() {
        val appsOnly = SearchFilters.fromDefaults(emptySet()).toggled(ResultFilter.Apps)

        assertEquals(setOf(ResultFilter.Apps), appsOnly.shown)
        assertTrue(appsOnly.isNarrowed)
    }

    @Test
    fun laterTapsAddAndRemoveKinds() {
        val appsAndPeople = SearchFilters.fromDefaults(emptySet())
            .toggled(ResultFilter.Apps)
            .toggled(ResultFilter.Contacts)

        assertEquals(setOf(ResultFilter.Apps, ResultFilter.Contacts), appsAndPeople.shown)
        assertEquals(setOf(ResultFilter.Contacts), appsAndPeople.toggled(ResultFilter.Apps).shown)
    }

    @Test
    fun turningTheLastKindOffGoesBackToTheDefaults() {
        val defaults = SearchFilters.fromDefaults(setOf("files"))
        val back = defaults.toggled(ResultFilter.Apps).toggled(ResultFilter.Apps)

        assertEquals(defaults.shown, back.shown)
        assertFalse(back.isNarrowed)
    }

    @Test
    fun theOnlineChipFromTheDefaultsShowsOnlyOnlineKinds() {
        val onlineOnly = SearchFilters.fromDefaults(emptySet()).toggledOnline()

        assertEquals(all.filter(ResultFilter::online).toSet(), onlineOnly.shown)
        assertTrue(onlineOnly.picksOnline)
    }

    @Test
    fun theOnlineChipAfterThatAddsAndRemovesTheOnlineKinds() {
        val appsOnly = SearchFilters.fromDefaults(emptySet()).toggled(ResultFilter.Apps)
        val appsAndOnline = appsOnly.toggledOnline()

        assertEquals(setOf(ResultFilter.Apps) + all.filter(ResultFilter::online), appsAndOnline.shown)
        assertEquals(appsOnly.shown, appsAndOnline.toggledOnline().shown)
    }

    @Test
    fun theOnlineChipIsNotPickedAtTheDefaults() {
        val defaults = SearchFilters.fromDefaults(emptySet())

        assertFalse(defaults.picksOnline)
        assertFalse(defaults.picks(ResultFilter.Apps))
        assertTrue(defaults.toggled(ResultFilter.Apps).picks(ResultFilter.Apps))
    }

    @Test
    fun onlineKindsTheDefaultsLeaveOutStayOut() {
        val noWikipedia = SearchFilters.fromDefaults(setOf("articles")).toggledOnline()

        assertEquals(setOf(ResultFilter.Websites), noWikipedia.shown)
    }

    @Test
    fun resetReturnsToTheDefaultsAndHidesHiddenItemsAgain() {
        val defaults = SearchFilters.fromDefaults(setOf("events"))
        val changed = defaults.toggled(ResultFilter.Apps).withHiddenShown(true)

        assertTrue(changed.showHidden)
        assertEquals(defaults, changed.reset())
    }

    @Test
    fun everyResultKindHasAFilter() {
        assertEquals(ResultFilter.Apps, ResultKind.App.filter)
        assertEquals(ResultFilter.Shortcuts, ResultKind.Shortcut.filter)
        assertEquals(ResultFilter.Settings, ResultKind.Setting.filter)
        assertEquals(ResultFilter.Contacts, ResultKind.Contact.filter)
        assertEquals(ResultFilter.Events, ResultKind.Event.filter)
        assertEquals(ResultFilter.Files, ResultKind.File.filter)
        assertEquals(ResultFilter.Articles, ResultKind.Article.filter)
        assertEquals(ResultFilter.Websites, ResultKind.Website.filter)
        assertEquals(ResultFilter.Actions, ResultKind.QuickAction.filter)
        assertEquals(ResultFilter.Notes, ResultKind.Note.filter)
    }

    @Test
    fun aProviderRunsOnlyWhileItsKindShows() {
        val appsOnly = SearchFilters.fromDefaults(emptySet()).toggled(ResultFilter.Apps)

        assertFalse(appsOnly.runs(SearchProviderId.Wikipedia))
        assertFalse(appsOnly.runs(SearchProviderId.Contacts))
        assertFalse(appsOnly.runs(SearchProviderId.QuickActions))
        assertTrue(SearchFilters.fromDefaults(emptySet()).runs(SearchProviderId.Calendar))
        assertEquals(ResultFilter.Events, SearchProviderId.Calendar.filter)
        assertEquals(ResultFilter.Actions, SearchProviderId.Currency.filter)
    }

    @Test
    fun aKindMayHaveMoreRowsOnlyWhileItIsTheOnlyOne() {
        val everything = SearchFilters.fromDefaults(emptySet())
        val filesOnly = everything.toggled(ResultFilter.Files)

        assertEquals(ResultCaps(contacts = 3, events = 2, photos = 4, files = 2, notes = 3), everything.caps)
        assertEquals(ResultCaps(contacts = 20, events = 20, photos = 30, files = 20, notes = 20), filesOnly.caps)
        assertEquals(ResultCaps.Mixed, filesOnly.toggled(ResultFilter.Apps).caps)
        assertTrue(filesOnly.showsOnly(ResultFilter.Files))
        assertFalse(filesOnly.showsOnly(ResultFilter.Apps))
        assertFalse(everything.showsOnly(ResultFilter.Files))
    }

    @Test
    fun tokensAreStable() {
        assertEquals(
            listOf("apps", "shortcuts", "contacts", "events", "files", "settings", "articles", "websites", "actions", "notes"),
            ResultFilter.entries.map(ResultFilter::token),
        )
    }
}
