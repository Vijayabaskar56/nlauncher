package com.vijayabaskar.nlauncher.v2

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Opt-in screenshots of Batch 4: the quick-action pills for a number, a time and plain text, the
 * single access row, and the Quick actions settings page:
 * `./gradlew :app:recordRoborazziDebug --tests '*QuickActionScreenshotTest*'`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class QuickActionScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun requireRecording() {
        assumeTrue(
            "quick-action screenshots record only through recordRoborazziDebug",
            System.getProperty("roborazzi.test.record") == "true",
        )
    }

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
    fun accessRow() {
        V2Screenshot.capture(rule = composeRule, screen = "search-access-row-single", wallpaper = true, blurredWallpaper = true) {
            AccessRowSearch()
        }
    }

    @Test
    @Config(qualifiers = TALL_SCREEN)
    fun quickActionsSettingsLight() {
        V2Screenshot.capture(rule = composeRule, screen = "settings-quick-actions", heightDp = SETTINGS_HEIGHT_DP) {
            QuickActionsSettingsPage(dark = false)
        }
    }

    @Test
    @Config(qualifiers = TALL_SCREEN)
    fun quickActionsSettingsDark() {
        V2Screenshot.capture(rule = composeRule, screen = "settings-quick-actions-dark", heightDp = SETTINGS_HEIGHT_DP) {
            QuickActionsSettingsPage(dark = true)
        }
    }

    @Test
    fun engineDialogLight() = engineDialog(dark = false, screen = "settings-web-engine-dialog")

    @Test
    fun engineDialogDark() = engineDialog(dark = true, screen = "settings-web-engine-dialog-dark")

    /** The dialog opens in its own window, so the whole screen is captured, not the page's root. */
    @OptIn(ExperimentalRoborazziApi::class)
    private fun engineDialog(dark: Boolean, screen: String) {
        composeRule.setContent { QuickActionsSettingsPage(dark = dark) }
        composeRule.onNodeWithText("Kagi").performScrollTo().performClick()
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
    }
}
