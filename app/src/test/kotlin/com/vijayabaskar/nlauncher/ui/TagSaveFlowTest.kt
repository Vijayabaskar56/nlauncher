package com.vijayabaskar.nlauncher.ui

import android.content.ComponentName
import android.os.UserHandle
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasImeAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.input.ImeAction
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.search.UsageHistory
import com.vijayabaskar.nlauncher.search.search
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.ui.tags.withItemTags
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Surface
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Tags end to end, short of the settings store: a tag typed in the action sheet's editor reaches
 * the save callback the moment Save is tapped, lands in the stored tag map, and search then
 * finds the app by it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class TagSaveFlowTest {
    @get:Rule
    val rule = createComposeRule()

    private val calculator = InstalledApp(
        component = ComponentName("com.example.calculator", ".MainActivity"),
        user = UserHandle.getUserHandleForUid(0),
        userSerial = 0L,
        label = "Calculator",
    )
    private val calendar = InstalledApp(
        component = ComponentName("com.example.calendar", ".MainActivity"),
        user = UserHandle.getUserHandleForUid(0),
        userSerial = 0L,
        label = "Calendar",
    )

    @Test
    fun aTagTypedAndSavedWithoutCommittingFindsTheAppInSearch() {
        val saved = mutableListOf<Pair<String, List<String>>>()
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                ResultActionPanel(
                    result = AppResult(calculator),
                    isFavorite = false,
                    isHidden = false,
                    isOnHome = false,
                    tags = emptyList(),
                    icons = RowIcons(cached = { _, _ -> null }, lastShown = { null }, load = { _, _ -> null }),
                    iconStyleKey = 0,
                    onOpen = {},
                    onSetFavorite = { _, _ -> },
                    onAddToHome = { AddToHomeOutcome.Added },
                    onSaveTags = { app, tags -> saved += app.id to tags },
                    onCustomize = {},
                    onSetHidden = { _, _ -> },
                    onAppInfo = { true },
                    onUninstall = { true },
                    onDismiss = {},
                )
            }
        }
        rule.onNodeWithText("Edit tags").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        // No comma and no Done: the word is still a draft in the field when Save is tapped.
        rule.onNode(hasImeAction(ImeAction.Done)).performTextInput("maths")

        rule.mainClock.autoAdvance = false
        rule.onNodeWithText("Save").performSemanticsAction(SemanticsActions.OnClick)

        // Saved on the tap, before any frame of the sheet's exit runs.
        assertEquals(listOf(calculator.id to listOf("maths")), saved)

        val stored = LauncherSettings().withItemTags(AppResult(calculator).key(), saved.single().second, saved = null).resultTags
        val candidates = listOf(calendar, calculator).map { app -> appSearchCandidate(app, stored) }
        val found = search(candidates, "maths", UsageHistory(), nowMs = 0L).map { match -> match.item.id }
        assertEquals(listOf(calculator.id), found)
    }

    @Test
    fun aTapOnEditTagsOpensTheEditorAndATapOnSaveSaves() {
        val saved = mutableListOf<List<String>>()
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                ResultActionPanel(
                    result = AppResult(calculator),
                    isFavorite = false,
                    isHidden = false,
                    isOnHome = false,
                    tags = emptyList(),
                    icons = RowIcons(cached = { _, _ -> null }, lastShown = { null }, load = { _, _ -> null }),
                    iconStyleKey = 0,
                    onOpen = {},
                    onSetFavorite = { _, _ -> },
                    onAddToHome = { AddToHomeOutcome.Added },
                    onSaveTags = { _, tags -> saved += tags },
                    onCustomize = {},
                    onSetHidden = { _, _ -> },
                    onAppInfo = { true },
                    onUninstall = { true },
                    onDismiss = {},
                )
            }
        }
        rule.waitForIdle()
        rule.onNodeWithText("Edit tags").performClick()
        rule.waitForIdle()
        rule.onNode(hasImeAction(ImeAction.Done)).performTextInput("maths")
        rule.onNodeWithText("Save").performClick()
        rule.waitForIdle()

        assertEquals(listOf(listOf("maths")), saved)
    }

    @Test
    fun savingNoTagsRemovesTheAppsEntry() {
        val stored = LauncherSettings(resultTags = mapOf(AppResult(calculator).key() to listOf("maths"), AppResult(calendar).key() to listOf("dates")))

        assertEquals(mapOf(AppResult(calendar).key() to listOf("dates")), stored.withItemTags(AppResult(calculator).key(), emptyList(), saved = null).resultTags)
    }

    private fun AppResult.key(): String = requireNotNull(resultKey).serialized
}
