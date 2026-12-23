package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import com.vijayabaskar.nlauncher.settings.GestureAction
import com.vijayabaskar.nlauncher.settings.HomeGesture
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.theme.ThemeMode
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
                // Scrolls as on its Settings page: the slots are taller than the window.
                Column(Modifier.verticalScroll(rememberScrollState())) {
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
        }

        rule.onNodeWithText("Swipe down").performClick()
        // An action no gesture starts on, so only the open dialog shows it.
        rule.onNodeWithText("Open launcher settings").assertExists()
        // The last action in the sheet, which scrolls when the rows outgrow it.
        rule.onNodeWithText("Open launcher settings").performScrollTo().performClick()
        rule.waitForIdle()

        assertEquals(GestureAction.LauncherSettings, stored.actionFor(HomeGesture.PullDown))
        rule.onNodeWithText("Open launcher settings", substring = true).assertExists()
        // Rows read "<action> · <where>"; several slots do nothing by default.
        rule.onAllNodesWithText("Do nothing", substring = true).onFirst().assertExists()
        rule.onNodeWithText("Lock the screen").assertDoesNotExist()
    }

    /** Taps outside the sheet. */
    private fun tapOutside() = rule.onNode(
        SemanticsMatcher("the scrim") { node -> node.config.getOrNull(SemanticsActions.OnClick)?.label == "Dismiss" },
    ).performSemanticsAction(SemanticsActions.OnClick)

    @Test
    fun aGestureTappedWhileAnothersSheetLeavesOpensItsOwn() {
        rule.setContent {
            NLauncherTheme(lightTheme, surface = V2Surface.Page) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    GesturesSection(home = HomeSettings(tiles = emptyList()), onHomeChange = {}, showTitle = false)
                }
            }
        }
        rule.onNodeWithText("Swipe down").performClick()
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        tapOutside()
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
        rule.onNodeWithText("Double tap").performSemanticsAction(SemanticsActions.OnClick)
        rule.mainClock.advanceTimeBy(2_000)

        rule.onNodeWithText("Open launcher settings").assertExists()
        rule.onAllNodesWithText("Double tap").assertCountEquals(2)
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
