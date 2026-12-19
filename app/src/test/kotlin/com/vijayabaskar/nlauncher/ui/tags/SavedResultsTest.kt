package com.vijayabaskar.nlauncher.ui.tags

import com.vijayabaskar.nlauncher.commands.QuickAction
import com.vijayabaskar.nlauncher.search.ArticleItem
import com.vijayabaskar.nlauncher.search.ContactItem
import com.vijayabaskar.nlauncher.search.EventItem
import com.vijayabaskar.nlauncher.search.FileItem
import com.vijayabaskar.nlauncher.search.PlaceItem
import com.vijayabaskar.nlauncher.search.WebsiteItem
import com.vijayabaskar.nlauncher.ui.ArticleResult
import com.vijayabaskar.nlauncher.ui.ContactResult
import com.vijayabaskar.nlauncher.ui.EventResult
import com.vijayabaskar.nlauncher.ui.FileResult
import com.vijayabaskar.nlauncher.ui.PlaceResult
import com.vijayabaskar.nlauncher.ui.ProviderResult
import com.vijayabaskar.nlauncher.ui.QuickActionResult
import com.vijayabaskar.nlauncher.ui.WebsiteResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class SavedResultsTest {
    private fun roundTrip(result: ProviderResult): ProviderResult? =
        savedProviderResult(result.key, requireNotNull(result.toSavedResult()))

    @Test
    fun everySavedKindComesBackAsTheRowItWas() {
        val rows = listOf(
            ContactResult(ContactItem("k1", "content://contacts/lookup/k1", "Ada Lovelace", phones = listOf("+44 20 0000"), photoUri = "content://p/1")),
            ContactResult(ContactItem("k2", "content://contacts/lookup/k2", "Grace Hopper", emails = listOf("grace@example.com"))),
            EventResult(EventItem(42, "Stand-up", beginMs = 1_000, endMs = 2_000, detail = "Tue 10:00", colorArgb = 0xFF336699.toInt())),
            EventResult(EventItem(43, "Holiday", beginMs = 5_000, endMs = 9_000, allDay = true)),
            FileResult(FileItem("content://media/external/file/7", "Report.pdf", "application/pdf", "Downloads · 1.2 MB")),
            ArticleResult(ArticleItem("Kotlin", "A language", "https://en.wikipedia.org/wiki/Kotlin", source = "Wikipedia")),
            WebsiteResult(WebsiteItem("https://example.com", "Example", "A site", "https://example.com/icon.png")),
            PlaceResult(PlaceItem("node/1", "Cafe", 51.5, -0.12, "200 m")),
        )

        rows.forEach { row -> assertEquals(row, roundTrip(row)) }
    }

    @Test
    fun aQuickActionIsNeverMarked() {
        val action = QuickActionResult(QuickAction.Call("123"), "123")

        assertFalse(action.isMarkable)
        assertNull(action.toSavedResult())
    }
}
