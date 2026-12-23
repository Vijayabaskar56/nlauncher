package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.settings.withSearchAppMoved
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.V2Surface
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class SearchAppsSectionTest {
    @get:Rule
    val rule = createComposeRule()

    private val settings = mutableStateOf(LauncherSettings(searchInApps = listOf("com.a", "com.b")))
    private val messages = mutableListOf<Pair<String, (() -> Unit)?>>()

    private fun setSection() = rule.setContent {
        NLauncherTheme(ThemeSettings(mode = ThemeMode.Light), surface = V2Surface.Page) {
            SettingsScrollPage(title = "Page", onBack = null) {
                SearchAppsSection(
                    packages = settings.value.searchInApps,
                    choices = SearchAppChoices.None,
                    onAdd = {},
                    onRemove = { name -> settings.value = settings.value.copy(searchInApps = settings.value.searchInApps - name) },
                    onMove = { name, by -> settings.value = settings.value.withSearchAppMoved(name, by) },
                    onRestore = { name, at -> settings.value = settings.value.withSearchAppRestored(name, at) },
                    onMessage = { text, undo -> messages += text to undo },
                )
            }
        }
    }

    private fun onText(id: Int) = rule.onNodeWithText(RuntimeEnvironment.getApplication().getString(id))

    @Test
    fun removingAnAppAsksNothingAndItsUndoPutsItBackInPlace() {
        setSection()

        rule.onNodeWithContentDescription("Remove com.a").performClick()
        rule.waitForIdle()
        assertEquals(listOf("com.b"), settings.value.searchInApps)

        val (text, undo) = messages.single()
        assertEquals("Removed com.a", text)
        rule.runOnUiThread { undo!!() }
        rule.waitForIdle()
        assertEquals(listOf("com.a", "com.b"), settings.value.searchInApps)
        rule.onNodeWithContentDescription("Remove com.a").assertIsDisplayed()
    }

    @Test
    fun withNoAppsTheListSaysSoAndThePickerSaysWhenThereIsNothingToPick() {
        settings.value = LauncherSettings()
        setSection()

        onText(R.string.settings_search_apps_none).assertIsDisplayed()
        onText(R.string.settings_search_apps_add).performClick()
        rule.waitForIdle()
        onText(R.string.settings_search_apps_picker_empty).assertIsDisplayed()
    }
}
