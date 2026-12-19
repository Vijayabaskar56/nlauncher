package com.vijayabaskar.nlauncher.commands

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CustomEngineTest {
    private val mdn = CustomEngine(name = "MDN", urlTemplate = "https://developer.mozilla.org/search?q={terms}", prefix = "mdn")

    @Test
    fun prefixPicksTheUsersEngine() {
        val search = webSearch("mdn flexbox gap", customEngines = listOf(mdn))

        assertEquals(WebSearch(engineName = "MDN", terms = "flexbox gap", url = "https://developer.mozilla.org/search?q=flexbox%20gap"), search)
    }

    @Test
    fun prefixIsMatchedIgnoringCase() {
        assertEquals("MDN", webSearch("MDN grid", customEngines = listOf(mdn))?.engineName)
    }

    @Test
    fun usersPrefixWinsOverABuiltInOne() {
        val mine = CustomEngine(name = "Kagi", urlTemplate = "https://kagi.com/search?q={terms}", prefix = "g")

        assertEquals("Kagi", webSearch("g cats", customEngines = listOf(mine))?.engineName)
    }

    @Test
    fun engineWithoutAPrefixIsNotPickedByAWord() {
        val unprefixed = mdn.copy(prefix = "")

        assertEquals("Google", webSearch("mdn grid", customEngines = listOf(unprefixed))?.engineName)
    }

    @Test
    fun prefixAloneSearchesForTheWordWithTheDefault() {
        assertEquals(WebSearch(engineName = "Google", terms = "mdn", url = "https://www.google.com/search?q=mdn"), webSearch("mdn", customEngines = listOf(mdn)))
    }

    @Test
    fun commandsForPassesTheUsersEnginesOn() {
        val web = commandsFor("mdn grid", SearchEngine.DuckDuckGo, customEngines = listOf(mdn)).web

        assertEquals(listOf("MDN"), web.map { command -> (command as WebSearch).engineName })
    }

    // What the editor stores.

    @Test
    fun percentSIsStoredAsTheTermsPlaceholder() {
        assertEquals("https://kagi.com/search?q={terms}", engineTemplateFrom("  https://kagi.com/search?q=%s "))
    }

    @Test
    fun termsPlaceholderIsKept() {
        assertEquals("https://kagi.com/search?q={terms}", engineTemplateFrom("https://kagi.com/search?q={terms}"))
    }

    @Test
    fun templateWithoutAPlaceholderIsRefused() {
        assertNull(engineTemplateFrom("https://kagi.com/search"))
    }

    @Test
    fun templateWithTwoPlaceholdersIsRefused() {
        assertNull(engineTemplateFrom("https://kagi.com/search?q=%s&r=%s"))
    }

    @Test
    fun templateMustBeAWebAddress() {
        assertNull(engineTemplateFrom("javascript:alert(%s)"))
        assertNull(engineTemplateFrom("intent://search?q=%s"))
        assertNull(engineTemplateFrom("kagi.com/search?q=%s"))
        assertNull(engineTemplateFrom("https://not a host/?q=%s"))
    }

    @Test
    fun editorShowsTheStoredTemplateWithPercentS() {
        assertEquals("https://kagi.com/search?q=%s", engineTemplateForEditing("https://kagi.com/search?q={terms}"))
    }

    @Test
    fun prefixIsOneLowercaseWord() {
        assertEquals("kg", enginePrefixFrom(" KG "))
        assertEquals("", enginePrefixFrom("  "))
        assertNull(enginePrefixFrom("k g"))
    }
}
