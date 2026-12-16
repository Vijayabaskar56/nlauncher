package com.vijayabaskar.nlauncher.commands

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CommandsTest {
    @Test
    fun commandsFor_answersASum() {
        assertEquals(Calculation(expression = "12 × 4", answer = "48"), commandsFor("12*4").answer)
    }

    @Test
    fun commandsFor_answersAConversion() {
        assertEquals(Conversion(amount = "12 in", answer = "30.48 cm"), commandsFor("12 in in cm").answer)
    }

    @Test
    fun commandsFor_hasNoAnswerForAName() {
        assertNull(commandsFor("chrome").answer)
    }

    @Test
    fun commandsFor_offersAWebSearchForAnyQuery() {
        assertEquals(listOf("Google"), commandsFor("chrome").web.map { command -> (command as WebSearch).engineName })
    }

    @Test
    fun commandsFor_usesTheChosenDefaultEngineForAnUnprefixedQuery() {
        val web = commandsFor("chrome", SearchEngine.DuckDuckGo).web

        assertEquals(listOf("DuckDuckGo"), web.map { command -> (command as WebSearch).engineName })
        assertEquals("https://duckduckgo.com/?q=chrome", (web.single() as WebSearch).url)
    }

    @Test
    fun commandsFor_letsAPrefixOverrideTheChosenDefaultEngine() {
        val web = commandsFor("g chrome", SearchEngine.DuckDuckGo).web

        assertEquals(listOf("Google"), web.map { command -> (command as WebSearch).engineName })
    }

    @Test
    fun commandsFor_listsATypedAddressAboveTheWebSearch() {
        val web = commandsFor("example.com").web

        assertEquals(OpenLink(url = "https://example.com", display = "example.com"), web.first())
        assertEquals(true, web.last() is WebSearch)
        assertEquals(2, web.size)
    }

    @Test
    fun commandsFor_asksNothingOfABlankQuery() {
        assertEquals(QueryCommands(answer = null, web = emptyList()), commandsFor("   "))
    }
}
