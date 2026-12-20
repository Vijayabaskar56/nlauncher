package com.vijayabaskar.nlauncher.ui.tags

import com.vijayabaskar.nlauncher.backup.BackupFile
import com.vijayabaskar.nlauncher.commands.QuickAction
import com.vijayabaskar.nlauncher.search.ArticleItem
import com.vijayabaskar.nlauncher.search.ContactItem
import com.vijayabaskar.nlauncher.search.EventItem
import com.vijayabaskar.nlauncher.search.FileItem
import com.vijayabaskar.nlauncher.search.PlaceItem
import com.vijayabaskar.nlauncher.search.ResultKey
import com.vijayabaskar.nlauncher.search.ResultKind
import com.vijayabaskar.nlauncher.search.WebsiteItem
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import com.vijayabaskar.nlauncher.settings.SavedResult
import com.vijayabaskar.nlauncher.settings.SettingsJson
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
    private val ada = ContactResult(
        ContactItem(
            lookupKey = "k1",
            lookupUri = "content://com.android.contacts/contacts/lookup/k1/5",
            name = "Ada Lovelace",
            phones = listOf("+44 20 7946 0102"),
            emails = listOf("ada@example.com"),
            photoUri = "content://com.android.contacts/contacts/5/photo",
        ),
    )
    private val payslip = FileResult(FileItem("content://media/external/file/7", "Payslip.pdf", "application/pdf", "Downloads · 1.2 MB"))
    private val standUp = EventResult(EventItem(42, "Stand-up", beginMs = 1_000, endMs = 2_000, detail = "Tue 10:00 · Room 3", colorArgb = 0xFF336699.toInt()))
    private val cafe = PlaceResult(PlaceItem("node/1", "Cafe", 51.5, -0.12, "12 High Street"))

    @Test
    fun onlyTheNameIsSavedForEveryKind() {
        val rows: List<ProviderResult> = listOf(
            ada,
            standUp,
            payslip,
            ArticleResult(ArticleItem("Kotlin", "A language", "https://en.wikipedia.org/wiki/Kotlin", source = "Wikipedia")),
            WebsiteResult(WebsiteItem("https://example.com", "Example", "A site", "https://example.com/icon.png")),
            cafe,
        )

        rows.forEach { row -> assertEquals(SavedResult(title = row.title), row.toSavedResult()) }
    }

    @Test
    fun aContactNamedOnlyByANumberOrAddressSavesNoName() {
        val byNumber = ContactResult(ContactItem("k2", "content://c/k2", name = "+44 20 7946 0999", phones = listOf("+442079460999")))
        val byAddress = ContactResult(ContactItem("k3", "content://c/k3", name = "Grace@Example.com", emails = listOf("grace@example.com")))

        assertNull(byNumber.toSavedResult())
        assertNull(byAddress.toSavedResult())
    }

    @Test
    fun articlesAndSitesComeBackFromTheirKeyAndName() {
        val article = ResultKey(ResultKind.Article, "https://en.wikipedia.org/wiki/Kotlin")
        val site = ResultKey(ResultKind.Website, "https://example.com")

        assertEquals("https://en.wikipedia.org/wiki/Kotlin", (rowFromKey(article, "Kotlin") as ArticleResult).article.url)
        assertEquals(site, rowFromKey(site, "Example")?.key)
        // The rest need their provider: a contact's number, a file's type, a place without its position.
        listOf(ada, standUp, payslip, cafe).forEach { row -> assertNull(rowFromKey(row.key, row.title)) }
    }

    @Test
    fun aPlaceComesBackFromTheKeyThatHoldsItsPosition() {
        val key = ResultKey(ResultKind.Place, "osm:node/1001@51.5101,-0.1302")

        val place = (rowFromKey(key, "Caffè Nero") as PlaceResult).place

        assertEquals("Caffè Nero", place.name)
        assertEquals(51.5101, place.latitude, 0.0)
        assertEquals(-0.1302, place.longitude, 0.0)
        assertEquals(key, rowFromKey(key, "Caffè Nero")?.key)
    }

    @Test
    fun noNumberAddressOrUriBeyondTheKeyIsEverWritten() {
        val marked = listOf(ada, payslip, standUp, cafe)
        val settings = marked.fold(LauncherSettings()) { current, row ->
            current
                .withItemTags(row.key.serialized, listOf("Private"), row.toSavedResult())
                .withFavorite(row.key.serialized, isFavorite = true, saved = row.toSavedResult())
                .withHidden(row.key, isHidden = true, saved = row.toSavedResult())
        }
        val writtenSettings = SettingsJson.encode(settings)
        val writtenBackup = BackupFile.encode(settings, createdAtMs = 0L, appVersion = "test").decodeToString()

        val leaks = listOf("7946", "ada@example.com", "lookup/k1", "/photo", "application/pdf", "Downloads", "Room 3", "51.5", "High Street")
        for (written in listOf(writtenSettings, writtenBackup)) {
            leaks.forEach { leaked -> assertFalse("$leaked was written", leaked in written) }
        }
    }

    @Test
    fun aQuickActionIsNeverMarked() {
        val action = QuickActionResult(QuickAction.Call("123"), "123")

        assertFalse(action.isMarkable)
        assertNull(action.toSavedResult())
    }
}
