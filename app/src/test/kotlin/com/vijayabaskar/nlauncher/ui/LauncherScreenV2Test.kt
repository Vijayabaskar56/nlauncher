package com.vijayabaskar.nlauncher.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import org.junit.Assert.assertTrue
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.settingsearch.LauncherSettingsSection
import com.vijayabaskar.nlauncher.settingsearch.SettingCategory
import com.vijayabaskar.nlauncher.settingsearch.SettingDestination
import com.vijayabaskar.nlauncher.settingsearch.SettingTarget
import com.vijayabaskar.nlauncher.settings.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Surface
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class LauncherScreenV2Test {
    @get:Rule
    val rule = createComposeRule()

    private val chromeSetting = SettingResult(
        SettingDestination(
            id = "setting:chrome",
            title = "Chrome",
            keywords = emptyList(),
            target = SettingTarget.Launcher(LauncherSettingsSection.Search),
            category = SettingCategory.System,
        ),
    )

    private val wifiSetting = SettingResult(
        SettingDestination(
            id = "setting:wifi",
            title = "Wi-Fi",
            keywords = emptyList(),
            target = SettingTarget.Launcher(LauncherSettingsSection.Search),
            category = SettingCategory.Network,
        ),
    )

    private val emptyIcons = RowIcons(cached = { _, _ -> null }, lastShown = { null }, load = { _, _ -> null })

    @Test
    fun blankSearchShowsApplicationsHeadingAndPlaceholderHint() {
        var query by mutableStateOf("")
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                LauncherScreen(
                    query = query,
                    sections = listOf(ResultSection(ResultSectionKind.Applications, listOf(chromeSetting))),
                    onQueryChange = { query = it },
                    onLaunch = {},
                    icons = emptyIcons,
                    iconStyleKey = 0,
                    onOpenSettings = {},
                    onShowActions = {},
                    onClose = {},
                )
            }
        }
        rule.onNodeWithText("Applications").assertExists()
        rule.onAllNodesWithText("Search or ask").assertCountEquals(0)
        rule.onNode(
            SemanticsMatcher("field has a search hint") { node ->
                node.config.contains(SemanticsProperties.HintText)
            },
        ).assertExists()
    }

    @Test
    fun thePillLeadingMarkOpensSettingsAndTheLensOpensAllApps() {
        var settingsOpened = false
        var allAppsOpened = false
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                LauncherScreen(
                    query = "",
                    sections = emptyList(),
                    onQueryChange = {},
                    onLaunch = {},
                    icons = emptyIcons,
                    iconStyleKey = 0,
                    onOpenSettings = { settingsOpened = true },
                    onShowActions = {},
                    onClose = {},
                    onOpenAllApps = { allAppsOpened = true },
                )
            }
        }
        rule.onNodeWithContentDescription("Settings").performClick()
        rule.onNodeWithContentDescription("All apps").performClick()
        assertTrue(settingsOpened)
        assertTrue(allAppsOpened)
    }

    @Test
    fun typedQueryShowsEnterButtonWithTopResultDescription() {
        var query by mutableStateOf("ch")
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                LauncherScreen(
                    query = query,
                    sections = listOf(ResultSection(ResultSectionKind.Results, listOf(chromeSetting, wifiSetting))),
                    onQueryChange = { query = it },
                    onLaunch = {},
                    icons = emptyIcons,
                    iconStyleKey = 0,
                    onOpenSettings = {},
                    onShowActions = {},
                    onClose = {},
                )
            }
        }
        rule.onNodeWithContentDescription("Open Chrome").assertExists()
        rule.onNodeWithText("Chrome").assertExists()
        // The best match draws a keycap instead of its kind, but still says it to screen readers.
        rule.onAllNodesWithText("Setting").assertCountEquals(2)
    }
}
