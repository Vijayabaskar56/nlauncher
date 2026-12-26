package com.vijayabaskar.nlauncher.v2

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.settingsearch.LauncherSettingsSection
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.settings.SettingsScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The menu a held settings row opens, and what "What is this?" shows, on real settings pages in each
 * theme. `testDebugUnitTest` verifies the baselines under `app/src/test/screenshots/v2/`; re-record with
 * `./gradlew :app:recordRoborazziDebug --tests '*SettingsRowMenuScreenshotTest*'`.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class SettingsRowMenuScreenshotTest(private val theme: ThemeMode) {
    @get:Rule
    val rule = createComposeRule()

    private val suffix = theme.name.lowercase()

    private fun holdInSettings(row: String, section: LauncherSettingsSection? = null) {
        val settings = LauncherSettings(theme = ThemeSettings(mode = theme))
        rule.setContent {
            NLauncherTheme(settings.theme, surface = V2Surface.Page) {
                SettingsScreen(settings = settings, iconPacks = emptyList(), onSettingsChange = {}, onBack = {}, initialSection = section)
            }
        }
        rule.waitForIdle()
        rule.onNodeWithText(row).performScrollTo()
        hold(row)
    }

    private fun hold(row: String) {
        rule.onNodeWithText(row).performTouchInput { longClick() }
        rule.waitForIdle()
    }

    /** A page's row on Settings' first page, where search has the page: every item shows. */
    @Test
    fun menu() {
        holdInSettings("Gestures")
        V2Screenshot.captureScreen("settings-row-menu-$suffix")
    }

    /** A slider: its menu lines up with its name, and has no star, since search does not list it. */
    @Test
    fun menuOnASlider() {
        holdInSettings("Corner radius", LauncherSettingsSection.Appearance)
        V2Screenshot.captureScreen("settings-row-menu-slider-$suffix")
    }

    /** The tag manager, a screen of its own over Search: its rows have no page to link to. */
    @Test
    fun menuOnATag() {
        rule.setContent { TagManagerFixture(theme) }
        rule.waitForIdle()
        hold("Travel")
        V2Screenshot.captureScreen("settings-row-menu-tag-$suffix")
    }

    @Test
    fun explanation() {
        holdInSettings("Learn from my usage", LauncherSettingsSection.Search)
        rule.onNodeWithContentDescription("What is this?").performClick()
        rule.waitForIdle()
        V2Screenshot.captureScreen("settings-row-about-$suffix")
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun themes() = listOf(ThemeMode.Light, ThemeMode.Dark)
    }
}
