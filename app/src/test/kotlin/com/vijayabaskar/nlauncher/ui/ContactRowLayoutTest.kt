package com.vijayabaskar.nlauncher.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.search.ContactItem
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.settingsearch.LauncherSettingsSection
import com.vijayabaskar.nlauncher.settingsearch.SettingCategory
import com.vijayabaskar.nlauncher.settingsearch.SettingDestination
import com.vijayabaskar.nlauncher.settingsearch.SettingTarget
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.V2Surface
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * A contact with no number and no email has nothing to swipe for. Its row once laid out a trailing
 * slot that emitted nothing, read a child that was not there and crashed Search ("Index 3 is out of
 * bounds") on any query that listed such a contact.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class ContactRowLayoutTest {
    @get:Rule
    val rule = createComposeRule()

    private val emptyIcons = RowIcons(cached = { _, _ -> null }, lastShown = { null }, load = { _, _ -> null })

    private val wifiSetting = SettingResult(
        SettingDestination(
            id = "setting:wifi",
            title = "Wi-Fi",
            keywords = emptyList(),
            target = SettingTarget.Launcher(LauncherSettingsSection.Search),
            category = SettingCategory.Network,
        ),
    )

    private fun contact(phones: List<String> = emptyList(), emails: List<String> = emptyList()) =
        ContactResult(ContactItem(lookupKey = "gp", lookupUri = "content://contacts/gp", name = "Gopal", phones = phones, emails = emails))

    private fun showSearch(sections: () -> List<ResultSection>) {
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                LauncherScreen(
                    query = "gp",
                    sections = sections(),
                    sectionsQuery = "gp",
                    onQueryChange = {},
                    onLaunch = { _, _ -> },
                    icons = emptyIcons,
                    iconStyleKey = 0,
                    onOpenSettings = {},
                    onShowActions = {},
                    onClose = {},
                    focusReady = false,
                    statusBarInset = 0.dp,
                    navigationBarInset = 0.dp,
                    imeInset = 0.dp,
                )
            }
        }
    }

    @Test
    fun contactWithoutNumberOrEmailShowsAsTheTopHit() {
        showSearch { listOf(ResultSection(ResultSectionKind.Contacts, listOf(contact()))) }

        rule.onNodeWithText("Gopal").assertIsDisplayed()
    }

    @Test
    fun contactWithoutNumberOrEmailShowsBelowTheTopHit() {
        showSearch { listOf(ResultSection(ResultSectionKind.Results, listOf(wifiSetting, contact()))) }

        rule.onNodeWithText("Gopal").assertIsDisplayed()
    }

    @Test
    fun aRowWhoseContactLosesItsNumberKeepsLayingOut() {
        var shown by mutableStateOf(contact(phones = listOf("+44 20 7946 0958")))
        showSearch { listOf(ResultSection(ResultSectionKind.Results, listOf(wifiSetting, shown))) }
        assertEquals(listOf("Call", "Message"), spokenSwipes())

        shown = contact()
        rule.waitForIdle()

        rule.onNodeWithText("Gopal").assertIsDisplayed()
        assertEquals(emptyList<String>(), spokenSwipes())
    }

    /** What TalkBack offers on the row for its swipes. */
    private fun spokenSwipes() = rule.onNodeWithText("Gopal").fetchSemanticsNode().config
        .getOrNull(SemanticsActions.CustomActions).orEmpty()
        .map { it.label }
        .filter { it in listOf("Call", "Message", "Email") }
}
