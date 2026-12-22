package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.weather.PlaceMatch
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class WeatherCityDialogTest {
    @get:Rule
    val rule = createComposeRule()

    private val answer = CompletableDeferred<List<PlaceMatch>?>()
    private val searched = mutableListOf<String>()

    private fun setDialog() = rule.setContent {
        NLauncherTheme(ThemeSettings(mode = ThemeMode.Light), surface = V2Surface.Page) {
            WeatherCityDialog(
                searchReady = true,
                search = { query ->
                    searched += query
                    answer.await()
                },
                onUse = {},
                onDismiss = {},
            )
        }
    }

    private fun search() {
        rule.onNodeWithText("Search").performClick()
        rule.waitForIdle()
    }

    @Test
    fun aRunningSearchSaysSoUntilItAnswers() {
        setDialog()
        rule.onNode(hasSetTextAction()).performTextInput("Springfield")
        search()

        rule.onNodeWithText("Searching…").assertExists()
        // The search for the first text is still running, so the note stays while more is typed.
        rule.onNode(hasSetTextAction()).performTextInput(" ")
        rule.onNodeWithText("Searching…").assertExists()

        answer.complete(emptyList())
        rule.waitForIdle()
        rule.onNodeWithText("Searching…").assertDoesNotExist()
        rule.onNodeWithText("No towns found").assertExists()
        assertEquals(listOf("Springfield"), searched)
    }

    @Test
    fun aBlankSearchAsksForACityUntilOneIsTyped() {
        setDialog()
        search()

        rule.onNodeWithText("Enter a city or coordinates").assertExists()
        assertEquals(emptyList<String>(), searched)

        rule.onNode(hasSetTextAction()).performTextInput("L")
        rule.waitForIdle()
        rule.onNodeWithText("Enter a city or coordinates").assertDoesNotExist()
    }
}
