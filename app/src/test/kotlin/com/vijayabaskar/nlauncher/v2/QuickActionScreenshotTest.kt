package com.vijayabaskar.nlauncher.v2

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.vijayabaskar.nlauncher.theme.ThemeMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Screenshots of Batch 4: the quick-action pills for a number, a time and plain text, the
 * single access row, and the Quick actions settings page. `testDebugUnitTest` verifies the
 * baselines under `app/src/test/screenshots/v2/`; re-record with
 * `./gradlew :app:recordRoborazziDebug --tests '*QuickActionScreenshotTest*'`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class QuickActionScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun pillsForANumber() {
        V2Screenshot.capture(rule = composeRule, screen = "search-quick-actions-number", wallpaper = true, blurredWallpaper = true) {
            QuickActionSearch(query = "+44 20 7946 0958")
        }
    }

    @Test
    fun pillsForATime() {
        V2Screenshot.capture(rule = composeRule, screen = "search-quick-actions-time", wallpaper = true, blurredWallpaper = true) {
            QuickActionSearch(query = "7:30am")
        }
    }

    @Test
    fun pillsForText() {
        V2Screenshot.capture(rule = composeRule, screen = "search-quick-actions-text", wallpaper = true, blurredWallpaper = true) {
            QuickActionSearch(query = "pizza near me")
        }
    }

    @Test
    fun pillsForAnAppSearchAndACustomAction() {
        V2Screenshot.capture(rule = composeRule, screen = "search-quick-actions-app-custom", wallpaper = true, blurredWallpaper = true) {
            AppAndCustomActionSearch(mode = ThemeMode.Dark)
        }
    }

    @Test
    fun pillsForAnAppSearchAndACustomActionLight() {
        V2Screenshot.capture(rule = composeRule, screen = "search-quick-actions-app-custom-light", wallpaper = true, blurredWallpaper = true) {
            AppAndCustomActionSearch(mode = ThemeMode.Light)
        }
    }

    @Test
    fun accessRow() {
        V2Screenshot.capture(rule = composeRule, screen = "search-access-row-single", wallpaper = true, blurredWallpaper = true) {
            AccessRowSearch()
        }
    }

    @Test
    @Config(qualifiers = QUICK_ACTIONS_SCREEN)
    fun quickActionsSettingsLight() {
        V2Screenshot.capture(rule = composeRule, screen = "settings-quick-actions", heightDp = QUICK_ACTIONS_HEIGHT_DP) {
            QuickActionsSettingsPage(dark = false)
        }
    }

    @Test
    @Config(qualifiers = QUICK_ACTIONS_SCREEN)
    fun quickActionsSettingsDark() {
        V2Screenshot.capture(rule = composeRule, screen = "settings-quick-actions-dark", heightDp = QUICK_ACTIONS_HEIGHT_DP) {
            QuickActionsSettingsPage(dark = true)
        }
    }

    @Test
    fun engineDialogLight() = engineDialog(dark = false, screen = "settings-web-engine-dialog")

    @Test
    fun engineDialogDark() = engineDialog(dark = true, screen = "settings-web-engine-dialog-dark")

    /** The dialog opens in its own window, so the whole screen is captured, not the page's root. */
    @OptIn(ExperimentalRoborazziApi::class)
    private fun engineDialog(dark: Boolean, screen: String) = dialogAfterTapping("Kagi", dark, screen)

    @Test
    fun customActionDialogLight() = dialogAfterTapping("DuckDuckGo", dark = false, screen = "settings-custom-action-dialog")

    @Test
    fun customActionDialogDark() = dialogAfterTapping("DuckDuckGo", dark = true, screen = "settings-custom-action-dialog-dark")

    @Test
    fun searchAppPickerLight() = dialogAfterTapping("Add app", dark = false, screen = "settings-search-app-picker")

    @Test
    fun searchAppPickerDark() = dialogAfterTapping("Add app", dark = true, screen = "settings-search-app-picker-dark")

    @OptIn(ExperimentalRoborazziApi::class)
    private fun dialogAfterTapping(text: String, dark: Boolean, screen: String) {
        composeRule.setContent { QuickActionsSettingsPage(dark = dark) }
        composeRule.onNodeWithText(text).performScrollTo().performClick()
        composeRule.waitForIdle()
        captureScreenRoboImage(V2Screenshot.outputFile(screen).path)
    }

    @Test
    @Config(qualifiers = TALL_SCREEN)
    fun searchSettingsWithQuickActions() {
        V2Screenshot.capture(rule = composeRule, screen = "settings-search-quick-actions-dark", heightDp = SETTINGS_HEIGHT_DP) {
            SearchSettingsWithQuickActions(dark = true)
        }
    }

    private companion object {
        /** Tall enough for every action and engine row without scrolling. */
        const val SETTINGS_HEIGHT_DP = 1560
        const val TALL_SCREEN = "w412dp-h1560dp-mdpi"

        /** The Quick actions page, with its apps to search in and custom actions below the engines. */
        const val QUICK_ACTIONS_HEIGHT_DP = 2440
        const val QUICK_ACTIONS_SCREEN = "w412dp-h2440dp-mdpi"
    }
}
