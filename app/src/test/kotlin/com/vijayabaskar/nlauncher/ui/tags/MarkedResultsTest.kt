package com.vijayabaskar.nlauncher.ui.tags

import com.vijayabaskar.nlauncher.search.ContactItem
import com.vijayabaskar.nlauncher.search.ResultKey
import com.vijayabaskar.nlauncher.search.ResultKind
import com.vijayabaskar.nlauncher.settings.SavedResult
import com.vijayabaskar.nlauncher.ui.ContactResult
import com.vijayabaskar.nlauncher.ui.WebsiteResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MarkedResultsTest {
    private val ada = ContactResult(ContactItem("k1", "content://c/k1", "Ada Lovelace", phones = listOf("+44 20 7946 0102")))
    private val adaKey = ada.key.serialized
    private val fileKey = ResultKey(ResultKind.File, "content://media/external/file/7").serialized
    private val siteKey = ResultKey(ResultKind.Website, "https://example.com").serialized
    private val goneAppKey = ResultKey(ResultKind.App, "com.example/.Main#0").serialized

    private fun marked(live: Boolean) = MarkedResults(
        apps = emptyList(),
        shortcuts = emptyList(),
        settingPages = emptyList(),
        saved = mapOf(adaKey to SavedResult("Ada"), fileKey to SavedResult("Payslip.pdf"), siteKey to SavedResult("Example")),
        live = if (live) mapOf(adaKey to ada) else emptyMap(),
    )

    @Test
    fun aContactItsProviderReadsShowsLiveWithItsNumber() {
        assertEquals(ada, marked(live = true).resolve(adaKey))
    }

    @Test
    fun aContactItsProviderCannotReadIsAPlaceholderInTheManagerAndAbsentElsewhere() {
        val lookup = marked(live = false)

        assertNull(lookup.resolve(adaKey))
        assertEquals(listOf(MarkedEntry(ada.key, title = "Ada", result = null)), lookup.entries(listOf(adaKey)))
    }

    @Test
    fun aSiteIsRebuiltFromItsKeyAndAFileWithoutItsProviderIsAPlaceholder() {
        val entries = marked(live = false).entries(listOf(siteKey, fileKey))

        assertEquals("https://example.com", (entries[0].result as WebsiteResult).website.url)
        assertEquals(MarkedEntry(ResultKey.parse(fileKey)!!, "Payslip.pdf", null), entries[1])
    }

    @Test
    fun aKeySpelledTwoWaysIsListedOnce() {
        val otherSpelling = siteKey.replaceFirst("1:", "01:")

        assertEquals(1, marked(live = false).entries(listOf(siteKey, otherSpelling)).size)
        assertEquals(ResultKey.parse(siteKey), ResultKey.parse(otherSpelling))
    }

    @Test
    fun anUninstalledAppIsLeftOutOfTheManager() {
        assertEquals(emptyList<MarkedEntry>(), marked(live = true).entries(listOf(goneAppKey)))
    }

    @Test
    fun theUsersNameShowsOnTheRowAndOnItsPlaceholder() {
        fun named(live: Map<String, ContactResult>) =
            MarkedResults(emptyList(), emptyList(), emptyList(), mapOf(adaKey to SavedResult("Ada")), live, names = mapOf(adaKey to "Mum"))

        assertEquals("Mum", named(mapOf(adaKey to ada)).resolve(adaKey)?.title)
        assertEquals("Mum", named(emptyMap()).entries(listOf(adaKey)).single().title)
        assertEquals("Mum", named(emptyMap()).savedTitle(adaKey))
    }
}
