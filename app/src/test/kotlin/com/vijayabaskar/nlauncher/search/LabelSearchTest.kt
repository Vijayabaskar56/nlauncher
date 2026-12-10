package com.vijayabaskar.nlauncher.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LabelSearchTest {
    private fun search(labels: List<String>, query: String): List<String> =
        searchByLabel(labels, query) { label -> label }

    @Test
    fun blankQueryKeepsEveryItemInOrder() {
        val labels = listOf("Camera", "Settings", "Calendar")

        assertEquals(labels, search(labels, "  "))
    }

    @Test
    fun labelsThatDoNotMatchAreDropped() {
        assertEquals(listOf("Settings"), search(listOf("Camera", "Settings"), "set"))
    }

    @Test
    fun matchingIgnoresCaseAndSurroundingSpaces() {
        assertEquals(MatchRank.LabelPrefix, matchRank("Settings", " SET "))
    }

    @Test
    fun ranksEachKindOfMatch() {
        assertEquals(MatchRank.LabelPrefix, matchRank("Maps", "ma"))
        assertEquals(MatchRank.WordPrefix, matchRank("Google Maps", "ma"))
        assertEquals(MatchRank.Substring, matchRank("Camera", "me"))
        assertEquals(MatchRank.Subsequence, matchRank("Google Maps", "gm"))
        assertNull(matchRank("Clock", "ma"))
    }

    @Test
    fun betterMatchesComeFirst() {
        val labels = listOf("Gmail", "Google Maps", "Maps Go", "Camera")

        assertEquals(listOf("Maps Go", "Google Maps", "Gmail", "Camera"), search(labels, "ma"))
    }

    @Test
    fun equalMatchesKeepTheirInputOrder() {
        assertEquals(listOf("Calendar", "Camera"), search(listOf("Calendar", "Camera"), "ca"))
    }
}
