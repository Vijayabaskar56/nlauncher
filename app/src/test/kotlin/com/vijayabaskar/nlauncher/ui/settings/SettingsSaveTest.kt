package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import com.vijayabaskar.nlauncher.settings.GestureAction
import com.vijayabaskar.nlauncher.settings.HomeGesture
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Surface
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class SettingsSaveTest {
    @get:Rule
    val rule = createComposeRule()

    private val lightTheme = ThemeSettings(mode = ThemeMode.Light)

    @Test
    fun pickingAGestureActionInItsDialogSavesItAndCloses() {
        var stored = HomeSettings(tiles = emptyList())
        rule.setContent {
            NLauncherTheme(lightTheme, surface = V2Surface.Page) {
                var home by remember { mutableStateOf(stored) }
                GesturesSection(
                    home = home,
                    onHomeChange = { transform ->
                        home = transform(home)
                        stored = home
                    },
                    showTitle = false,
                )
            }
        }

        rule.onNodeWithText("Swipe down").performClick()
        // An action no gesture starts on, so only the open dialog shows it.
        rule.onNodeWithText("Open launcher settings").assertExists()
        rule.onNodeWithText("Open launcher settings").performClick()
        rule.waitForIdle()

        assertEquals(GestureAction.LauncherSettings, stored.actionFor(HomeGesture.PullDown))
        rule.onNodeWithText("Open launcher settings", substring = true).assertExists()
        rule.onNodeWithText("Do nothing").assertExists()
        rule.onNodeWithText("Lock the screen").assertDoesNotExist()
    }

    @Test
    fun unhideSavesBeforeAnyExitAnimationRuns() {
        val unhidden = mutableListOf<String>()
        rule.mainClock.autoAdvance = false
        rule.setContent {
            NLauncherTheme(lightTheme, surface = V2Surface.Page) {
                HiddenAppsList(
                    items = listOf("Camera"),
                    key = { label -> label },
                    label = { label -> label },
                    icon = {},
                    onUnhide = { label -> unhidden += label },
                )
            }
        }

        // No frame runs after the tap, so a save that waited on an exit animation would not land.
        rule.onNodeWithContentDescription("Unhide Camera").performSemanticsAction(SemanticsActions.OnClick)

        assertEquals(listOf("Camera"), unhidden)
    }
}
