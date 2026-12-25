package com.vijayabaskar.nlauncher.ui.tags

import android.content.ComponentName
import android.os.UserHandle
import com.vijayabaskar.nlauncher.apps.AppShortcut
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.backup.BackupFile
import com.vijayabaskar.nlauncher.commands.Calculation
import com.vijayabaskar.nlauncher.commands.QuickAction
import com.vijayabaskar.nlauncher.files.FileKind
import com.vijayabaskar.nlauncher.search.ArticleItem
import com.vijayabaskar.nlauncher.search.ContactItem
import com.vijayabaskar.nlauncher.search.ContactNumber
import com.vijayabaskar.nlauncher.search.EventItem
import com.vijayabaskar.nlauncher.search.FileItem
import com.vijayabaskar.nlauncher.search.RequiredAccess
import com.vijayabaskar.nlauncher.search.ResultKey
import com.vijayabaskar.nlauncher.search.ResultKind
import com.vijayabaskar.nlauncher.search.WebsiteItem
import com.vijayabaskar.nlauncher.settingsearch.LauncherSettingsSection
import com.vijayabaskar.nlauncher.settingsearch.SettingDestination
import com.vijayabaskar.nlauncher.settingsearch.SettingTarget
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import com.vijayabaskar.nlauncher.settings.SavedResult
import com.vijayabaskar.nlauncher.settings.SettingsJson
import com.vijayabaskar.nlauncher.ui.AccessResult
import com.vijayabaskar.nlauncher.ui.AppResult
import com.vijayabaskar.nlauncher.ui.ArticleResult
import com.vijayabaskar.nlauncher.ui.CommandResult
import com.vijayabaskar.nlauncher.ui.ContactResult
import com.vijayabaskar.nlauncher.ui.EventResult
import com.vijayabaskar.nlauncher.ui.FileResult
import com.vijayabaskar.nlauncher.ui.NoteResult
import com.vijayabaskar.nlauncher.ui.ProviderResult
import com.vijayabaskar.nlauncher.ui.QuickActionResult
import com.vijayabaskar.nlauncher.ui.SettingResult
import com.vijayabaskar.nlauncher.ui.ShortcutResult
import com.vijayabaskar.nlauncher.ui.WebsiteResult
import com.vijayabaskar.nlauncher.ui.withName
import com.vijayabaskar.nlauncher.ui.withResultName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Robolectric builds the ComponentName and UserHandle that app and shortcut rows hold.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SavedResultsTest {
    private val ada = ContactResult(
        ContactItem(
            lookupKey = "k1",
            lookupUri = "content://com.android.contacts/contacts/lookup/k1/5",
            name = "Ada Lovelace",
            phones = listOf("+44 20 7946 0102"),
            emails = listOf("ada@example.com"),
            photoUri = "content://com.android.contacts/contacts/5/photo",
            numbers = listOf(ContactNumber("+44 20 7946 0102", "Mobile")),
            hasDefaultNumber = true,
        ),
    )
    private val payslip = FileResult(
        FileItem(
            contentUri = "content://media/external/file/7",
            name = "Payslip.pdf",
            mimeType = "application/pdf",
            detail = "Downloads · 1.2 MB",
            kind = FileKind.Pdf,
            sizeLabel = "1.2 MB",
            dateLabel = "Yesterday 18:00",
            durationMs = 184_321,
        ),
    )
    private val standUp = EventResult(
        EventItem(42, "Stand-up", beginMs = 1_000, endMs = 2_000, detail = "Tue 10:00 · Room 3", colorArgb = 0xFF336699.toInt(), place = "Room 3"),
    )

    @Test
    fun onlyTheNameIsSavedForEveryKind() {
        val rows: List<ProviderResult> = listOf(
            ada,
            standUp,
            payslip,
            ArticleResult(ArticleItem("Kotlin", "A language", "https://en.wikipedia.org/wiki/Kotlin", source = "Wikipedia")),
            WebsiteResult(WebsiteItem("https://example.com", "Example", "A site", "https://example.com/icon.png")),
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
        // The rest need their provider: a contact's number, a file's type.
        listOf(ada, standUp, payslip).forEach { row -> assertNull(rowFromKey(row.key, row.title)) }
    }

    @Test
    fun noNumberAddressOrUriBeyondTheKeyIsEverWritten() {
        val marked = listOf(ada, payslip, standUp)
        val settings = marked.fold(LauncherSettings()) { current, row ->
            current
                .withItemTags(row.key.serialized, listOf("Private"), row.toSavedResult())
                .withFavorite(row.key.serialized, isFavorite = true, saved = row.toSavedResult())
                .withHidden(row.key, isHidden = true, saved = row.toSavedResult())
                .withResultName(row.key.serialized, "Mine")
        }
        val writtenSettings = SettingsJson.encode(settings)
        val writtenBackup = BackupFile.encode(settings, createdAtMs = 0L, appVersion = "test").decodeToString()

        val leaks = listOf("7946", "ada@example.com", "lookup/k1", "/photo", "application/pdf", "Downloads", "Room 3", "1.2 MB", "Yesterday", "184321")
        for (written in listOf(writtenSettings, writtenBackup)) {
            leaks.forEach { leaked -> assertFalse("$leaked was written", leaked in written) }
        }
    }

    /** The user's name is kept once, under the key, so clearing it brings the own name back everywhere. */
    @Test
    fun aRenamedRowSavesItsOwnNameNotTheUsers() {
        assertEquals(SavedResult("Ada Lovelace"), ada.withName("Mum").toSavedResult())
        assertEquals(SavedResult("Payslip.pdf"), payslip.withName("Pay").toSavedResult())
        val byNumber = ContactResult(ContactItem("k2", "content://c/k2", name = "+44 20 7946 0999"))
        assertNull(byNumber.withName("Mum").toSavedResult())
    }

    @Test
    fun aNumberOrAddressTypedAsAContactsNameIsNeverWritten() {
        val written = listOf("+44 20 7946 0102", "ada@example.com").map { typed ->
            SettingsJson.encode(SettingsJson.decode(SettingsJson.encode(LauncherSettings().withResultName(ada.key.serialized, typed))))
        }

        written.forEach { text -> assertFalse("7946" in text || "ada@" in text) }
    }

    @Test
    fun aQuickActionIsNeverMarked() {
        val action = QuickActionResult(QuickAction.Call("123"), "123")

        assertFalse(action.isMarkable)
        assertNull(action.toSavedResult())
    }

    /** Its title is private, so nothing may store it: no mark, no saved row and no remembered pick. */
    @Test
    fun aNoteIsNeverMarkedSavedOrRemembered() {
        val note = NoteResult("com.example.notes", "n1", title = "Private", subtitle = "Words")

        assertFalse(note.isMarkable)
        assertNull(note.toSavedResult())
        assertFalse(note.remembersPick)
    }

    @Test
    fun everyResultKindPinsItsSavedDecision() {
        val setting = SettingDestination(
            id = "setting:wifi",
            title = "Wi-Fi",
            keywords = emptyList(),
            target = SettingTarget.Launcher(LauncherSettingsSection.Search),
        )
        val article = ArticleResult(ArticleItem("Kotlin", "A language", "https://en.wikipedia.org/wiki/Kotlin", source = "Wikipedia"))
        val site = WebsiteResult(WebsiteItem("https://example.com", "Example", "A site", "https://example.com/icon.png"))

        // Read live or worked out from the query: nothing lasting to save.
        assertNull(AppResult(calculator).toSavedResult())
        assertNull(CommandResult(Calculation("2 + 2", "4")).toSavedResult())
        assertNull(AccessResult(listOf(RequiredAccess.Contacts)).toSavedResult())
        assertNull(QuickActionResult(QuickAction.Call("123"), "123").toSavedResult())
        // A contact saves a name, never a number or address.
        assertEquals(SavedResult("Ada Lovelace"), ada.toSavedResult())
        assertNull(ContactResult(ContactItem("k2", "content://c/k2", name = "+44 20 7946 0999", phones = listOf("+442079460999"))).toSavedResult())
        // Re-openable rows and provider rows keep their name for the placeholder.
        val shortcut = AppShortcut("com.example.calculator", "new-sum", user, userSerial = 0L, label = "New sum", activity = calculator.component)
        assertEquals(SavedResult("New sum"), ShortcutResult(shortcut, calculator).toSavedResult())
        assertEquals(SavedResult("Wi-Fi"), SettingResult(setting).toSavedResult())
        assertEquals(SavedResult("Stand-up"), standUp.toSavedResult())
        assertEquals(SavedResult("Payslip.pdf"), payslip.toSavedResult())
        assertEquals(SavedResult("Kotlin"), article.toSavedResult())
        assertEquals(SavedResult("Example"), site.toSavedResult())
    }

    @Test
    fun onlyArticleAndWebsiteRebuildARowFromTheKey() {
        val rebuildable = setOf(ResultKind.Article, ResultKind.Website)

        ResultKind.entries.filterNot { kind -> kind in rebuildable }.forEach { kind ->
            assertNull("$kind must not rebuild a row from its key", rowFromKey(ResultKey(kind, "value"), "Title"))
        }
    }

    private val user: UserHandle = UserHandle.getUserHandleForUid(0)
    private val calculator = InstalledApp(
        component = ComponentName("com.example.calculator", ".MainActivity"),
        user = user,
        userSerial = 0L,
        label = "Calculator",
    )
}
