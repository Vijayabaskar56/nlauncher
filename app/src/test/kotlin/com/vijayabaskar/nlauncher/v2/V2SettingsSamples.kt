package com.vijayabaskar.nlauncher.v2

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.settings.FontChoice
import com.vijayabaskar.nlauncher.settings.HomeLayout
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.IconSettings
import com.vijayabaskar.nlauncher.settings.IconShape
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import com.vijayabaskar.nlauncher.settings.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.components.V2AiMark
import com.vijayabaskar.nlauncher.ui.components.V2GestureBar
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2SettingsDivider
import com.vijayabaskar.nlauncher.ui.components.V2SettingsGroupCard
import com.vijayabaskar.nlauncher.ui.components.V2SettingsRow
import com.vijayabaskar.nlauncher.ui.components.V2SettingsTrailing
import com.vijayabaskar.nlauncher.ui.components.V2StatusBar
import com.vijayabaskar.nlauncher.ui.settings.SettingsAppearancePage
import com.vijayabaskar.nlauncher.ui.settings.SettingsHomeScreenPage
import com.vijayabaskar.nlauncher.ui.settings.SettingsMainPage
import com.vijayabaskar.nlauncher.ui.settings.SettingsMainSummary

/** Fixture theme: v2 Page surface in the light system appearance at the default shapes. */
private fun lightTheme() = ThemeSettings(mode = ThemeMode.Light)

@Composable
private fun PageFixture(content: @Composable () -> Unit) {
    NLauncherTheme(lightTheme(), surface = V2Surface.Page) {
        Column(Modifier.fillMaxSize().background(LauncherTheme.colors.bg)) {
            V2StatusBar()
            Box(Modifier.weight(1f).fillMaxWidth()) { content() }
            V2GestureBar()
        }
    }
}

/** The Settings page with the design's authored copy and fixture values. */
@Composable
fun V2SettingsMainSample() {
    NLauncherTheme(lightTheme(), surface = V2Surface.Page) {
        val colors = LauncherTheme.colors
        Column(Modifier.fillMaxSize().background(colors.bg)) {
            V2StatusBar()
            Box(Modifier.weight(1f).fillMaxWidth()) {
                SettingsMainPage(
                    summary = SettingsMainSummary(
                        widgetsSubtitle = "12 active on 3 pages",
                        backupSubtitle = "Last saved yesterday",
                        versionLabel = "1.0",
                        notificationsValue = "1 NEW",
                    ),
                    hiddenAppCount = 0,
                    onOpenAppearance = {},
                    onOpenHomeScreen = {},
                    onOpenSearch = {},
                    onOpenGestures = {},
                    onOpenWidgets = {},
                    onOpenNotifications = {},
                    onOpenBackup = {},
                    onOpenAbout = {},
                    onOpenHiddenApps = {},
                    modifier = Modifier.fillMaxSize(),
                    fixtureAssistantGroup = {
                        V2SettingsGroupCard(Modifier.fillMaxWidth()) {
                            V2SettingsRow(
                                title = "Assistant",
                                subtitle = "On device · reads 4 sources",
                                leading = {
                                    Box(Modifier.size(V2Spacing.pageGlyph), contentAlignment = Alignment.Center) {
                                        V2AiMark()
                                    }
                                },
                            )
                        }
                    },
                )
            }
            V2GestureBar()
        }
    }
}

/** The Appearance page with fixture values that match the design's drawn rows. */
@Composable
fun V2SettingsAppearanceSample() {
    val settings = LauncherSettings(
        theme = lightTheme().copy(font = FontChoice.System),
        icons = IconSettings(themedIcons = true, shape = IconShape.Circle),
    )
    PageFixture {
        NLauncherTheme(settings.theme, surface = V2Surface.Page) {
            val colors = LauncherTheme.colors
            SettingsAppearancePage(
                settings = settings,
                iconPacks = emptyList(),
                onThemeChange = {},
                onIconsChange = {},
                onDuplicatePalette = { _, _ -> },
                onOpenPalette = {},
                onImportPalette = {},
                onBack = {},
                modifier = Modifier.fillMaxSize(),
                // Fixture-only row for the design's drawn theme group; the shipping page omits
                // the feature because the app has no dot-matrix figures setting.
                extraThemeRows = {
                    V2SettingsRow(
                        title = "Dot-matrix figures",
                        subtitle = "Time, results, counts",
                        trailing = V2SettingsTrailing.Switch,
                        checked = true,
                        onCheckedChange = {},
                        leading = { V2Icon(V2Glyphs.DotMatrix, V2Spacing.pageGlyph, colors.text) },
                    )
                },
            )
        }
    }
}

/** The Home screen page with fixture values that match the design's drawn rows. */
@Composable
fun V2SettingsHomeScreenSample() {
    val home = HomeSettings(
        pageCount = 3,
        layout = HomeLayout(columns = 4, rows = 6, showLabels = false),
    )
    PageFixture {
        NLauncherTheme(lightTheme(), surface = V2Surface.Page) {
            val colors = LauncherTheme.colors
            SettingsHomeScreenPage(
                home = home,
                onHomeChange = {},
                onBack = {},
                modifier = Modifier.fillMaxSize(),
                fixtureFolderSizeRow = {
                    V2SettingsRow(
                        title = "Default folder size",
                        subtitle = "Palette, type, icon shape",
                        trailing = V2SettingsTrailing.Value,
                        value = "2×2",
                        leading = { V2Icon(V2Glyphs.Folder, V2Spacing.pageGlyph, colors.text) },
                    )
                },
                fixtureAssistantSection = {
                    V2SettingsGroupCard(Modifier.fillMaxWidth()) {
                        V2SettingsRow(
                            title = "Brief card",
                            subtitle = "One line about what is next",
                            trailing = V2SettingsTrailing.Switch,
                            checked = true,
                            onCheckedChange = {},
                            leading = { V2Icon(V2Glyphs.BriefLines, V2Spacing.pageGlyph, colors.text) },
                        )
                        V2SettingsDivider()
                        V2SettingsRow(
                            title = "Suggested row",
                            subtitle = "Four apps for this time and place",
                            trailing = V2SettingsTrailing.Switch,
                            checked = true,
                            onCheckedChange = {},
                            leading = { V2Icon(V2Glyphs.StackedRows, V2Spacing.pageGlyph, colors.text) },
                        )
                    }
                },
                fixtureSearchSection = {
                    V2SettingsGroupCard(Modifier.fillMaxWidth()) {
                        V2SettingsRow(
                            title = "Search pill",
                            subtitle = "Always at the bottom",
                            trailing = V2SettingsTrailing.Switch,
                            checked = true,
                            onCheckedChange = {},
                            leading = { V2Icon(V2Glyphs.Search, V2Spacing.pageGlyph, colors.text) },
                        )
                    }
                },
            )
        }
    }
}
