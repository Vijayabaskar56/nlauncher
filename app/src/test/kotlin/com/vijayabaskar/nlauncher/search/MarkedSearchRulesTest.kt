package com.vijayabaskar.nlauncher.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkedSearchRulesTest {
    private sealed interface Row {
        val name: String
    }

    private data class App(override val name: String) : Row

    private data class Saved(override val name: String) : Row

    private val nowMs = 1_000_000_000L

    private fun app(name: String) = SearchCandidate<Row>(App(name), id = "app:$name", label = name)

    private fun saved(name: String, tags: List<String> = emptyList()) =
        SearchCandidate<Row>(Saved(name), id = "saved:$name", label = name, tags = tags, kindOrder = 3)

    private fun ranked(candidates: List<SearchCandidate<Row>>, query: String, usage: UsageHistory = UsageHistory()): List<String> =
        savedBelowFirstNamedApp(search(candidates, query, usage, nowMs), isApp = { row -> row is App }, isSaved = { row -> row is Saved })
            .map { match -> match.item.name }

    @Test
    fun aSavedItemPickedForThisQueryStillGoesBelowAnAppTheQueryNames() {
        // The contact was picked for "chr" five times; the app matches only by its initials.
        val usage = (1..5).fold(UsageHistory()) { history, step -> history.recordingLaunch("saved:Chris", "chr", nowMs - step) }
        val candidates = listOf(app("Clock Hub Remote"), saved("Chris"))

        assertEquals(listOf("Chris", "Clock Hub Remote"), search(candidates, "chr", usage, nowMs).map { match -> match.item.name })
        assertEquals(listOf("Clock Hub Remote", "Chris"), ranked(candidates, "chr", usage))
    }

    @Test
    fun aSavedItemTaggedLikeTheQueryGoesBelowAnAppNamedByIt() {
        val candidates = listOf(saved("Ada Lovelace", tags = listOf("work")), app("Team Workday"))
        val usage = UsageHistory().recordingLaunch("saved:Ada Lovelace", "work", nowMs)

        assertEquals("Ada Lovelace", search(candidates, "work", usage, nowMs).first().item.name)
        assertEquals(listOf("Team Workday", "Ada Lovelace"), ranked(candidates, "work", usage))
    }

    @Test
    fun savedItemsKeepTheirOrderBelowTheApp() {
        val candidates = listOf(saved("Map notes"), saved("Mapping.pdf"), app("Maps"), app("Mail"))
        val usage = UsageHistory()
            .recordingLaunch("saved:Map notes", "ma", nowMs)
            .recordingLaunch("saved:Mapping.pdf", "ma", nowMs - 1)

        // The later pick leads among the saved items, and still does below the app.
        assertEquals(listOf("Mapping.pdf", "Map notes", "Mail", "Maps"), search(candidates, "ma", usage, nowMs).map { match -> match.item.name })
        assertEquals(listOf("Mail", "Mapping.pdf", "Map notes", "Maps"), ranked(candidates, "ma", usage))
    }

    @Test
    fun anAppTheQueryNamesWithATypoStillKeepsTheTopSlot() {
        val usage = (1..5).fold(UsageHistory()) { history, step -> history.recordingLaunch("saved:Spotted owl.jpg", "spotfy", nowMs - step) }
        val candidates = listOf(app("Spotify"), saved("Spotted owl.jpg", tags = listOf("spotfy")))

        assertEquals("Spotify", ranked(candidates, "spotfy", usage).first())
    }

    @Test
    fun withNoAppNamedByTheQuerySavedItemsKeepTheirPlace() {
        val candidates = listOf(saved("Ada Lovelace", tags = listOf("work")), app("Notes"))

        assertEquals(listOf("Ada Lovelace"), ranked(candidates, "work"))
    }

    @Test
    fun anAppMatchedOnlyByItsTagDoesNotPushSavedItemsDown() {
        val candidates = listOf(saved("Workshop.pdf"), SearchCandidate<Row>(App("Notes"), id = "app:Notes", label = "Notes", tags = listOf("workshop")))

        assertEquals(listOf("Workshop.pdf", "Notes"), ranked(candidates, "workshop"))
    }

    @Test
    fun eachMarkedKindBelongsToTheProviderThatFindsIt() {
        assertEquals(SearchProviderId.Contacts, providerOf(ResultKind.Contact))
        assertEquals(SearchProviderId.Calendar, providerOf(ResultKind.Event))
        assertEquals(SearchProviderId.Files, providerOf(ResultKind.File))
        assertEquals(SearchProviderId.Wikipedia, providerOf(ResultKind.Article))
        assertEquals(SearchProviderId.Websites, providerOf(ResultKind.Website))
        assertEquals(SearchProviderId.Places, providerOf(ResultKind.Place))
        listOf(ResultKind.App, ResultKind.Shortcut, ResultKind.Setting, ResultKind.QuickAction).forEach { kind -> assertNull(providerOf(kind)) }
    }

    @Test
    fun aMarkedItemIsSearchableOnlyWhileItsProviderIsReady() {
        val states = mapOf(
            SearchProviderId.Contacts to ProviderState.Ready,
            SearchProviderId.Files to ProviderState.Off,
            SearchProviderId.Calendar to ProviderState.NeedsAccess(RequiredAccess.Calendar),
        )

        assertTrue(markedKindSearchable(ResultKind.Contact, states))
        assertFalse(markedKindSearchable(ResultKind.File, states))
        assertFalse(markedKindSearchable(ResultKind.Event, states))
        // A provider this build does not run finds nothing.
        assertFalse(markedKindSearchable(ResultKind.Place, states))
        // The launcher lists its own kinds itself.
        assertFalse(markedKindSearchable(ResultKind.App, states))
    }
}
