package com.vijayabaskar.nlauncher.ui

import com.vijayabaskar.nlauncher.commands.CustomIntentAction
import com.vijayabaskar.nlauncher.commands.ExchangeRates
import com.vijayabaskar.nlauncher.commands.SearchEngine
import com.vijayabaskar.nlauncher.commands.SearchableApp
import com.vijayabaskar.nlauncher.commands.commandsFor
import com.vijayabaskar.nlauncher.commands.defaultQuickActionOrder
import com.vijayabaskar.nlauncher.contacts.Contact
import com.vijayabaskar.nlauncher.contacts.ContactPhone
import com.vijayabaskar.nlauncher.contacts.PhoneKind
import com.vijayabaskar.nlauncher.contacts.rankContacts
import com.vijayabaskar.nlauncher.files.LocalFile
import com.vijayabaskar.nlauncher.files.MediaCollection
import com.vijayabaskar.nlauncher.files.rankFiles
import com.vijayabaskar.nlauncher.search.SearchCandidate
import com.vijayabaskar.nlauncher.search.UsageHistory
import com.vijayabaskar.nlauncher.search.search
import java.math.BigDecimal
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Search works on every keystroke, so it meets half-typed queries: a lone "+" on the way to a phone
 * number, an open bracket, a stray dot. An exception there closes the launcher.
 */
class OddQueriesTest {
    private val today = LocalDate.of(2026, 12, 20)
    private val rates = ExchangeRates(today, mapOf("USD" to BigDecimal("1.1"), "GBP" to BigDecimal("0.85")))
    private val context = QuickActionContext(
        order = defaultQuickActionOrder,
        engine = SearchEngine.Google,
        customEngines = emptyList(),
        today = today,
        zone = ZoneOffset.UTC,
        dayFirst = true,
        searchApps = listOf(SearchableApp("com.example.video", "Video")),
        customActions = listOf(CustomIntentAction(id = "d", label = "Look up", uriTemplate = "https://example.com/?q={query}")),
    )
    private val candidates = listOf("Chrome", "Notes+", "C++ (beta)").map { name -> SearchCandidate(item = name, id = name, label = name) }
    private val contacts = listOf(
        Contact(1, "maya", "Maya Patel", null, listOf(ContactPhone("+44 20 7946 0958", PhoneKind.Mobile)), listOf("maya@example.com"), emptyList()),
    )
    private val files = listOf(LocalFile(1, "plan (1).pdf", "application/pdf", 10, null, MediaCollection.Other))

    private fun runEverything(query: String) {
        commandsFor(query, rates = rates)
        quickActionSection(query, context)
        search(candidates, query, UsageHistory(), nowMs = 0)
        rankContacts(contacts, query, limit = 5)
        rankFiles(files, query, limit = 5)
    }

    @Test
    fun noShortRunOfSymbolsStopsSearch() {
        val pieces = (' '..'~').filterNot(Char::isLetterOrDigit).map(Char::toString) +
            listOf("1", "a", "\u00A0", "\u2192", "\u20AC", "\u00F7", "\u2212", "\u0301", "\u200D", "\uD83D\uDE00", "\uD83D")
        val queries = pieces.asSequence() +
            pieces.asSequence().flatMap { first -> pieces.asSequence().map { second -> first + second } } +
            pieces.asSequence().flatMap { first -> pieces.asSequence().flatMap { second -> pieces.asSequence().map { third -> first + second + third } } }

        val failures = queries.mapNotNull { query ->
            runCatching { runEverything(query) }.exceptionOrNull()?.let { error -> "\"$query\": $error" }
        }.take(20).toList()

        assertEquals(emptyList<String>(), failures)
    }

    @Test
    fun noPhoneNumberStopsSearchWhileItIsTyped() {
        for (number in listOf("+44 20 7946 0958", "(555) 014-2000", "+1 (555) 014.2000")) {
            for (end in 1..number.length) runEverything(number.take(end))
        }
    }
}
