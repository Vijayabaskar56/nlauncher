package com.vijayabaskar.nlauncher.localsearch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FieldMatchTest {
    private fun match(text: String, query: String, allowContains: Boolean = true): FieldMatch? =
        LocalQuery.of(query)?.let { localQuery -> matchField(text, localQuery, allowContains) }

    @Test
    fun `a query at the start of the text is a prefix match`() {
        assertEquals(FieldMatch.Prefix, match("Anna Lee", "an"))
        assertEquals(FieldMatch.Prefix, match("Anna Lee", "anna l"))
    }

    @Test
    fun `a query at the start of a later word is a word-start match`() {
        assertEquals(FieldMatch.WordStart, match("Anna Lee", "lee"))
        assertEquals(FieldMatch.WordStart, match("Anna Lee", "lee an"))
        assertEquals(FieldMatch.WordStart, match("IMG_2024_trip.jpg", "trip"))
        assertEquals(FieldMatch.WordStart, match("TaxReturn.pdf", "return"))
    }

    @Test
    fun `a query inside a word is a contains match`() {
        assertEquals(FieldMatch.Contains, match("Joanna", "ann"))
    }

    @Test
    fun `contains matches can be turned off`() {
        assertNull(match("Joanna", "ann", allowContains = false))
        assertEquals(FieldMatch.WordStart, match("Anna Joanna", "jo", allowContains = false))
    }

    @Test
    fun `every query word must match`() {
        assertNull(match("Anna Lee", "anna smith"))
    }

    @Test
    fun `case and accents are ignored`() {
        assertEquals(FieldMatch.Prefix, match("José Álvarez", "jose"))
        assertEquals(FieldMatch.WordStart, match("José Álvarez", "ALV"))
    }

    @Test
    fun `a blank query is no query`() {
        assertNull(LocalQuery.of("   "))
    }

    @Test
    fun `the longest raw word is what the store prefilters on`() {
        assertEquals("smith", LocalQuery.of("jo smith")?.longestRawWord)
    }

    @Test
    fun `like patterns escape the wildcards`() {
        assertEquals("%50\\%\\_off%", likeContains("50%_off"))
        assertEquals("%a\\\\b%", likeContains("a\\b"))
    }
}
