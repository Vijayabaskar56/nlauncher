package com.vijayabaskar.nlauncher.search

import org.junit.Assert.assertEquals
import org.junit.Test

class SearchTest {
    private fun candidate(label: String, aliases: List<String> = emptyList(), kindOrder: Int = 0) =
        SearchCandidate(item = label, id = label, label = label, aliases = aliases, kindOrder = kindOrder)

    private fun find(candidates: List<SearchCandidate<String>>, query: String): List<String> =
        search(candidates, query, UsageHistory(), nowMs = 0).map { match -> match.item }

    @Test
    fun blankQueryKeepsEveryCandidateInOrder() {
        val candidates = listOf(candidate("Camera"), candidate("Settings"))

        assertEquals(listOf("Camera", "Settings"), find(candidates, " "))
    }

    @Test
    fun anAliasFindsItsCandidate() {
        val candidates = listOf(candidate("Camera"), candidate("Team Chat", aliases = listOf("work")))

        assertEquals(listOf("Team Chat"), find(candidates, "wor"))
    }

    @Test
    fun equallyGoodMatchesAreOrderedByKind() {
        val candidates = listOf(candidate("Display", kindOrder = 2), candidate("Dictionary", kindOrder = 0))

        assertEquals(listOf("Dictionary", "Display"), find(candidates, "di"))
    }
}
