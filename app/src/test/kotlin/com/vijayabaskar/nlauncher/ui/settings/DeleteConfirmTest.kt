package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.vijayabaskar.nlauncher.commands.CustomIntentAction
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.settings.WebEngine
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.V2Surface
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Deleting something the user typed in asks first, as deleting a tag or a palette does. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class DeleteConfirmTest {
    @get:Rule
    val rule = createComposeRule()

    private val deleted = mutableListOf<String>()

    private fun setEngines() = rule.setContent {
        NLauncherTheme(ThemeSettings(mode = ThemeMode.Light), surface = V2Surface.Page) {
            Column {
                QuickActionsPage(
                    enabled = true,
                    actions = emptyList(),
                    engines = listOf(WebEngine(id = "kagi", name = "Kagi", urlTemplate = "https://kagi.com/search?q={terms}")),
                    onEnabledChange = {},
                    onActionEnabledChange = { _, _ -> },
                    onActionMove = { _, _ -> },
                    onEngineSave = {},
                    onEngineDelete = { id -> deleted += id },
                    onEngineMove = { _, _ -> },
                )
            }
        }
    }

    private fun setCustomActions() = rule.setContent {
        NLauncherTheme(ThemeSettings(mode = ThemeMode.Light), surface = V2Surface.Page) {
            Column {
                CustomActionsSection(
                    actions = listOf(CustomIntentAction(id = "duck", label = "Duck", uriTemplate = "https://duckduckgo.com/?q={query}")),
                    onSave = {},
                    onDelete = { id -> deleted += id },
                    onMove = { _, _ -> },
                )
            }
        }
    }

    private fun tap(text: String) {
        rule.onNodeWithText(text).performClick()
        rule.waitForIdle()
    }

    @Test
    fun deletingAnEngineAsksFirst() {
        setEngines()
        tap("Kagi")
        tap("Delete")

        assertEquals(emptyList<String>(), deleted)
        rule.onNodeWithText("Delete Kagi?").assertExists()
        tap("Delete")
        assertEquals(listOf("kagi"), deleted)
        rule.onNodeWithText("Delete Kagi?").assertDoesNotExist()
    }

    @Test
    fun cancellingAnEnginesDeleteGoesBackToEditingIt() {
        setEngines()
        tap("Kagi")
        tap("Delete")
        tap("Cancel")

        assertEquals(emptyList<String>(), deleted)
        rule.onNodeWithText("Delete Kagi?").assertDoesNotExist()
        rule.onNodeWithText("Edit engine").assertExists()
    }

    @Test
    fun deletingACustomActionAsksFirst() {
        setCustomActions()
        tap("Duck")
        tap("Delete")

        assertEquals(emptyList<String>(), deleted)
        rule.onNodeWithText("Delete Duck?").assertExists()
        tap("Delete")
        assertEquals(listOf("duck"), deleted)
        rule.onNodeWithText("Delete Duck?").assertDoesNotExist()
    }

    @Test
    fun cancellingACustomActionsDeleteGoesBackToEditingIt() {
        setCustomActions()
        tap("Duck")
        tap("Delete")
        tap("Cancel")

        assertEquals(emptyList<String>(), deleted)
        rule.onNodeWithText("Edit custom action").assertExists()
    }

    @Test
    fun cancellingADeleteKeepsWhatWasTyped() {
        setEngines()
        tap("Kagi")
        rule.onNode(hasSetTextAction() and hasText("Kagi")).performTextReplacement("Kagi mine")
        tap("Delete")
        tap("Cancel")
        rule.onNodeWithText("Kagi mine").assertExists()

        // The draft is for this edit only.
        tap("Cancel")
        tap("Kagi")
        rule.onNodeWithText("Kagi mine").assertDoesNotExist()
    }

    @Test
    fun cancellingACustomActionsDeleteKeepsWhatWasTyped() {
        setCustomActions()
        tap("Duck")
        rule.onNode(hasSetTextAction() and hasText("Duck")).performTextReplacement("Duck mine")
        tap("Delete")
        tap("Cancel")

        rule.onNodeWithText("Duck mine").assertExists()
    }
}
