package com.vijayabaskar.nlauncher.ui

import android.content.ComponentName
import android.os.UserHandle
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createComposeRule
import com.vijayabaskar.nlauncher.apps.AppShortcut
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.commands.Calculation
import com.vijayabaskar.nlauncher.commands.Conversion
import com.vijayabaskar.nlauncher.commands.CurrencyConversion
import com.vijayabaskar.nlauncher.commands.OpenLink
import com.vijayabaskar.nlauncher.commands.QuickAction
import com.vijayabaskar.nlauncher.commands.WebSearch
import com.vijayabaskar.nlauncher.search.ArticleItem
import com.vijayabaskar.nlauncher.search.ContactItem
import com.vijayabaskar.nlauncher.search.EventItem
import com.vijayabaskar.nlauncher.search.FileItem
import com.vijayabaskar.nlauncher.search.RequiredAccess
import com.vijayabaskar.nlauncher.search.WebsiteItem
import com.vijayabaskar.nlauncher.settingsearch.LauncherSettingsSection
import com.vijayabaskar.nlauncher.settingsearch.SettingCategory
import com.vijayabaskar.nlauncher.settingsearch.SettingDestination
import com.vijayabaskar.nlauncher.settingsearch.SettingTarget
import java.time.LocalDate
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Every kind of result, and every Home item kind, explains itself in one or two plain sentences. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class WhatIsThisTest {
    @get:Rule
    val rule = createComposeRule()

    private val user = UserHandle.getUserHandleForUid(0)
    private val owner = InstalledApp(
        component = ComponentName("com.example.calculator", ".Main"),
        user = user,
        userSerial = 0L,
        label = "Calculator",
    )
    private val app = AppResult(owner)
    private val phoneContact = ContactResult(ContactItem("phone", "content://contacts/phone", "Sam", phones = listOf("+44 20 7946 0958")))
    private val emailContact = ContactResult(ContactItem("email", "content://contacts/email", "Sam", emails = listOf("sam@example.com")))

    private val all = listOf(
        app,
        ShortcutResult(AppShortcut(owner.component.packageName, "home", user, 0L, "Home", owner.component), owner),
        ShortcutResult(AppShortcut(owner.component.packageName, "home", user, 0L, "Home", owner.component), app = null),
        SettingResult(
            SettingDestination("setting:wifi", "Wi-Fi", emptyList(), SettingTarget.Launcher(LauncherSettingsSection.Search), SettingCategory.Network),
        ),
        phoneContact,
        emailContact,
        ContactResult(ContactItem("alone", "content://contacts/alone", "Sam")),
        EventResult(EventItem(1, "Dinner", 0, 1, place = "12 High Street")),
        EventResult(EventItem(2, "Lunch", 0, 1)),
        FileResult(FileItem("content://media/external/file/1", "plan.pdf")),
        ArticleResult(ArticleItem("Mercury", url = "https://en.example.org/Mercury", source = "Wikipedia")),
        WebsiteResult(WebsiteItem("https://example.org", "Example")),
        NoteResult("com.example.notes", "1", "Market list", "Bread, tomatoes and coriander"),
        QuickActionResult(QuickAction.Call("+44 20 7946 0958"), "+44 20 7946 0958"),
        AccessResult(listOf(RequiredAccess.Contacts)),
        CommandResult(Calculation("6 × 7", "42")),
        CommandResult(Conversion("5 km", "3.10686 mi")),
        CommandResult(CurrencyConversion("10 USD", "9.34 EUR", "1 USD = 0.93423 EUR", LocalDate.of(2026, 12, 30))),
        CommandResult(WebSearch("Google", "ma", "https://example.com/search?q=ma")),
        CommandResult(OpenLink("https://example.org", "example.org")),
    )

    @Test
    fun everyResultKindGetsASentence() {
        val result = mutableStateOf<LauncherResult>(all.first())
        val sentence = mutableStateOf("")
        rule.setContent { sentence.value = whatIsThisText(result.value) }
        for (kind in all) {
            result.value = kind
            rule.waitForIdle()
            val text = sentence.value
            assertTrue("${kind::class.simpleName} has no explanation", text.isNotBlank())
            assertTrue("${kind::class.simpleName} does not end a sentence: $text", text.endsWith("."))
            val sentences = text.split(Regex("""[.?!](\s|$)""")).count(String::isNotBlank)
            assertTrue("${kind::class.simpleName} takes $sentences sentences: $text", sentences in 1..2)
        }
    }

    @Test
    fun aNotesSentenceNamesOnlyTheTitleTheRowShows() {
        val note = NoteResult("com.example.notes", "1", "Market list", "Bread, tomatoes and coriander")
        val result = mutableStateOf<LauncherResult>(note)
        val sentence = mutableStateOf("")
        rule.setContent { sentence.value = whatIsThisText(result.value) }
        val text = sentence.value
        assertTrue("names the note title", text.contains("Market list"))
        assertFalse("does not repeat the note's words", text.contains("Bread"))
        assertFalse("does not repeat the note's words", text.contains("coriander"))
    }
}
