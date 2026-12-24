package com.vijayabaskar.nlauncher.ui

import android.content.ComponentName
import android.os.UserHandle
import com.vijayabaskar.nlauncher.apps.AppShortcut
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.commands.Calculation
import com.vijayabaskar.nlauncher.search.ArticleItem
import com.vijayabaskar.nlauncher.search.ContactItem
import com.vijayabaskar.nlauncher.search.EventItem
import com.vijayabaskar.nlauncher.search.FileItem
import com.vijayabaskar.nlauncher.search.UsageHistory
import com.vijayabaskar.nlauncher.search.WebsiteItem
import com.vijayabaskar.nlauncher.search.search
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import com.vijayabaskar.nlauncher.settingsearch.LauncherSettingsSection
import com.vijayabaskar.nlauncher.settingsearch.SettingDestination
import com.vijayabaskar.nlauncher.settingsearch.SettingTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Robolectric builds the ComponentName and UserHandle that app and shortcut rows hold.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ResultNamesTest {
    private val user: UserHandle = UserHandle.getUserHandleForUid(0)
    private fun app(name: String) = InstalledApp(ComponentName("com.example.$name", ".Main"), user, userSerial = 0L, label = name)
    private fun shortcut(app: InstalledApp, label: String) =
        AppShortcut(app.component.packageName, label, user, userSerial = 0L, label = label, activity = app.component)

    private val chat = app("Chat")
    private val mail = app("Mail")
    private val newGroup = ShortcutResult(shortcut(chat, "New group"), chat)
    private val compose = ShortcutResult(shortcut(mail, "Compose"), mail)
    private val wifi = SettingResult(
        SettingDestination("setting:wifi", "Wi-Fi", keywords = listOf("network"), target = SettingTarget.Launcher(LauncherSettingsSection.Search)),
    )
    private val ada = ContactResult(ContactItem("k1", "content://c/k1", "Ada Lovelace", phones = listOf("+44 20 7946 0102")))
    private val payslip = FileResult(FileItem("content://media/external/file/7", "scan_0042.pdf"))
    private val standUp = EventResult(EventItem(42, "Stand-up", beginMs = 1, endMs = 2))
    private val renameable = listOf(newGroup, wifi, ada, payslip)

    private fun keyOf(row: LauncherResult) = row.resultKey!!.serialized

    private fun find(
        query: String,
        names: Map<String, String> = emptyMap(),
        shortcutsOff: Set<String> = emptySet(),
        hidden: Set<String> = emptySet(),
        tags: Map<String, List<String>> = emptyMap(),
        latin: Map<String, List<String>> = emptyMap(),
    ): List<LauncherResult> {
        val candidates = launcherCandidates(
            apps = listOf(chat, mail),
            shortcuts = listOf(newGroup.shortcut, compose.shortcut),
            settingPages = listOf(wifi.setting),
            marks = Marks(emptyList(), tags, hidden, emptyMap(), emptyList(), names, shortcutsOff),
            live = listOf(ada, payslip, standUp).associateBy(::keyOf),
            latinSpellings = latin,
        )
        return search(candidates, query, UsageHistory(), nowMs = 0).map { match -> match.item }
    }

    @Test
    fun shortcutsSettingsContactsAndFilesCanBeRenamedAndNothingElse() {
        renameable.forEach { row -> assertTrue(row.title, row.canBeRenamed) }
        val fixed = listOf(
            AppResult(chat),
            standUp,
            ArticleResult(ArticleItem("Kotlin", url = "https://example.com/k", source = "")),
            WebsiteResult(WebsiteItem("https://example.com", "Example")),
            CommandResult(Calculation("2 + 2", "4")),
        )
        fixed.forEach { row ->
            assertFalse(row.title, row.canBeRenamed)
            assertEquals(row, row.withName("Mine"))
        }
    }

    @Test
    fun aRenamedRowShowsTheNameKeepsItsIdAndGoesBack() {
        for (row in renameable) {
            val renamed = row.withName("Mine")
            assertEquals("Mine", renamed.title)
            assertEquals(row.id, renamed.id)
            assertEquals(row.title, renamed.ownTitle)
            assertEquals(row, renamed.withName(null))
        }
    }

    @Test
    fun aNewNameDropsMarksFoundInTheOldOne() {
        assertEquals(emptyList<IntRange>(), ada.copy(titleHighlights = listOf(4..11)).withName("Al").titleHighlights)
    }

    @Test
    fun searchFindsEachKindByItsNewNameAndItsOwn() {
        for ((row, ownWord) in listOf(newGroup to "group", wifi to "wi-fi", ada to "lovelace", payslip to "scan")) {
            val names = mapOf(keyOf(row) to "Zebra")
            assertEquals(listOf(row.withName("Zebra").id to "Zebra"), find("zeb", names).map { found -> found.id to found.title })
            assertEquals(listOf(row.id to "Zebra"), find(ownWord, names).map { found -> found.id to found.title })
        }
        assertEquals(emptyList<LauncherResult>(), find("zeb"))
    }

    @Test
    fun aRenamedSettingIsStillFoundByItsKeywords() {
        assertEquals(listOf(wifi.id), find("network", mapOf(keyOf(wifi) to "Zebra")).map(LauncherResult::id))
    }

    @Test
    fun aNameInAnotherScriptIsFoundInLatinLetters() {
        val found = find("zebra", mapOf(keyOf(newGroup) to "Зебра"), latin = mapOf("Зебра" to listOf("Zebra")))
        assertEquals(listOf(newGroup.id), found.map(LauncherResult::id))
    }

    @Test
    fun aHiddenRowStaysHiddenUnderItsNewName() {
        assertEquals(emptyList<LauncherResult>(), find("zeb", mapOf(keyOf(ada) to "Zebra"), hidden = setOf(keyOf(ada))))
    }

    @Test
    fun aTaggedAndRenamedContactIsFoundOnce() {
        val names = mapOf(keyOf(ada) to "Zebra")
        assertEquals(1, find("zebra", names, tags = mapOf(keyOf(ada) to listOf("zebras"))).size)
    }

    @Test
    fun oneAppsShortcutsCanBeKeptOutOfSearchAndTheOthersStay() {
        assertEquals(listOf<LauncherResult>(newGroup), find("new gr"))
        assertEquals(emptyList<LauncherResult>(), find("new gr", shortcutsOff = setOf(chat.id)))
        assertEquals("the app itself stays", listOf<LauncherResult>(AppResult(chat)), find("chat", shortcutsOff = setOf(chat.id)))
        assertEquals(listOf<LauncherResult>(compose), find("compose", shortcutsOff = setOf(chat.id)))
    }

    @Test
    fun aBlankNameOrItsOwnClearsIt() {
        assertNull(chosenName("Wi-Fi", "  "))
        assertNull(chosenName("Wi-Fi", " Wi-Fi "))
        assertEquals("Internet", chosenName("Wi-Fi", " Internet "))

        val named = LauncherSettings().withResultName(keyOf(wifi), "Internet")
        assertEquals(mapOf(keyOf(wifi) to "Internet"), named.resultNames)
        assertEquals(LauncherSettings(), named.withResultName(keyOf(wifi), null))
    }

    @Test
    fun aContactIsNeverNamedByANumberOrAddressButAFileMayBe() {
        assertFalse(ada.acceptsName("+44 20 7946 0999"))
        assertFalse(ada.acceptsName("ada@example.com"))
        assertTrue(ada.acceptsName("Ada 2"))
        assertTrue(ada.acceptsName(null))
        assertTrue(payslip.acceptsName("2026"))
    }
}
