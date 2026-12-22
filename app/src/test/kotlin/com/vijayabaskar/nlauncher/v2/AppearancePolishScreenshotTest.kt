package com.vijayabaskar.nlauncher.v2

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import com.vijayabaskar.nlauncher.settings.IconSettings
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.settingsearch.LauncherSettingsSection
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.components.V2StatusBar
import com.vijayabaskar.nlauncher.ui.settings.SearchSection
import com.vijayabaskar.nlauncher.ui.settings.SettingsAppearancePage
import com.vijayabaskar.nlauncher.ui.settings.SettingsSectionPage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Batch 12's settings rows in each theme: "Themed icons for every app" under the monochrome switch
 * (on, and waiting while monochrome is off), the live icons switch and legacy padding slider in
 * Icons, and "Keyboard opens with Search". `testDebugUnitTest` verifies the baselines under
 * `app/src/test/screenshots/v2/`; re-record with
 * `./gradlew :app:recordRoborazziDebug --tests '*AppearancePolishScreenshotTest*'`.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class AppearancePolishScreenshotTest(private val theme: ThemeMode) {
    @get:Rule
    val composeRule = createComposeRule()

    private val suffix = theme.name.lowercase()

    @Test
    fun themedRows() {
        V2Screenshot.capture(rule = composeRule, screen = "settings-appearance-themed-$suffix") {
            Appearance(IconSettings(themedIcons = true, forceThemedIcons = true))
        }
    }

    @Test
    fun themedRowsWaiting() {
        V2Screenshot.capture(rule = composeRule, screen = "settings-appearance-themed-off-$suffix") {
            Appearance(IconSettings(themedIcons = false, forceThemedIcons = false))
        }
    }

    @Test
    fun iconRows() {
        V2Screenshot.capture(rule = composeRule, screen = "settings-appearance-icons-$suffix") {
            Appearance(IconSettings(liveIcons = true, legacyIconInset = 15), anchor = LauncherSettingsSection.Icons)
        }
    }

    @Test
    fun searchKeyboardRow() {
        V2Screenshot.capture(rule = composeRule, screen = "settings-search-keyboard-$suffix") {
            Page {
                SettingsSectionPage(title = "Search", onBack = {}) {
                    SearchSection(
                        searchEngine = LauncherSettings().searchEngine,
                        appListOrder = LauncherSettings().appListOrder,
                        learnFromUsage = true,
                        onSearchEngineChange = {},
                        onAppListOrderChange = {},
                        onLearnFromUsageChange = {},
                        onClearUsageHistory = {},
                        showTitle = false,
                        opensKeyboard = false,
                    )
                }
            }
        }
    }

    @Test
    fun wallpaperDimRow() {
        V2Screenshot.capture(rule = composeRule, screen = "settings-appearance-dim-$suffix") {
            Appearance(IconSettings(), anchor = LauncherSettingsSection.Panel, wallpaperDimPercent = 45)
        }
    }

    @Composable
    private fun Appearance(icons: IconSettings, anchor: LauncherSettingsSection? = null, wallpaperDimPercent: Int = 0) {
        Page {
            SettingsAppearancePage(
                settings = LauncherSettings(theme = ThemeSettings(mode = theme, wallpaperDimPercent = wallpaperDimPercent), icons = icons),
                iconPacks = emptyList(),
                onThemeChange = {},
                onIconsChange = {},
                onDuplicatePalette = { _, _ -> },
                onOpenPalette = {},
                onImportPalette = {},
                onBack = {},
                modifier = Modifier.fillMaxSize(),
                initialAnchor = anchor,
            )
        }
    }

    @Composable
    private fun Page(content: @Composable () -> Unit) {
        NLauncherTheme(ThemeSettings(mode = theme), surface = V2Surface.Page) {
            Column(Modifier.fillMaxSize().background(LauncherTheme.colors.bg)) {
                V2StatusBar()
                Box(Modifier.weight(1f).fillMaxWidth()) { content() }
            }
        }
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun themes(): List<Array<Any>> = listOf(arrayOf(ThemeMode.Dark), arrayOf(ThemeMode.Light))
    }
}
