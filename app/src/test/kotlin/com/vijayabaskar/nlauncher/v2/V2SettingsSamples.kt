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
import androidx.compose.ui.draw.clip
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
                // Fixture-only line matching the design's preview copy; the shipping page describes
                // only the features the launcher has.
                fixturePreviewDescription = "Clock and brief on top, your tiles in the middle, suggestions and search under your thumb.",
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

// --- Production renders: the shipping composables with realistic app data, light and dark. ---

@Composable
private fun ProductionPage(dark: Boolean, content: @Composable () -> Unit) {
    val mode = if (dark) ThemeMode.Dark else ThemeMode.Light
    NLauncherTheme(ThemeSettings(mode = mode), surface = V2Surface.Page) {
        Column(Modifier.fillMaxSize().background(LauncherTheme.colors.bg)) {
            V2StatusBar()
            Box(Modifier.weight(1f).fillMaxWidth()) { content() }
            V2GestureBar()
        }
    }
}

@Composable
private fun V2SettingsProductionMain(dark: Boolean) {
    ProductionPage(dark) {
        SettingsMainPage(
            summary = SettingsMainSummary(
                widgetsSubtitle = androidx.compose.ui.res.stringResource(com.vijayabaskar.nlauncher.R.string.settings_widgets_summary_none),
                backupSubtitle = androidx.compose.ui.res.stringResource(com.vijayabaskar.nlauncher.R.string.settings_subtitle_backup),
                versionLabel = "1.0",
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
        )
    }
}

@Composable
fun V2SettingsProductionMainLight() = V2SettingsProductionMain(dark = false)

@Composable
fun V2SettingsProductionMainDark() = V2SettingsProductionMain(dark = true)

@Composable
private fun V2SettingsProductionAppearance(dark: Boolean) {
    val mode = if (dark) ThemeMode.Dark else ThemeMode.Light
    val settings = LauncherSettings(theme = ThemeSettings(mode = mode))
    ProductionPage(dark) {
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
        )
    }
}

@Composable
fun V2SettingsProductionAppearanceLight() = V2SettingsProductionAppearance(dark = false)

@Composable
fun V2SettingsProductionAppearanceDark() = V2SettingsProductionAppearance(dark = true)

@Composable
private fun V2SettingsProductionHomeScreen(dark: Boolean) {
    ProductionPage(dark) {
        SettingsHomeScreenPage(
            home = HomeSettings(
                pageCount = 3,
                layout = HomeLayout(columns = 4, rows = 6, showLabels = false),
            ),
            onHomeChange = {},
            onBack = {},
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
fun V2SettingsProductionHomeScreenLight() = V2SettingsProductionHomeScreen(dark = false)

@Composable
fun V2SettingsProductionHomeScreenDark() = V2SettingsProductionHomeScreen(dark = true)

@Composable
private fun ProductionSubPage(
    dark: Boolean,
    title: String,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    ProductionPage(dark) {
        com.vijayabaskar.nlauncher.ui.settings.SettingsSectionPage(title = title, onBack = {}) {
            content()
        }
    }
}

@Composable
private fun GesturesPage(dark: Boolean) {
    ProductionSubPage(
        dark = dark,
        title = androidx.compose.ui.res.stringResource(com.vijayabaskar.nlauncher.R.string.settings_section_gestures),
    ) {
        com.vijayabaskar.nlauncher.ui.settings.GesturesSection(
            home = HomeSettings(),
            onHomeChange = {},
            showTitle = false,
        )
    }
}

@Composable
fun V2SettingsGesturesLight() = GesturesPage(dark = false)

@Composable
fun V2SettingsGesturesDark() = GesturesPage(dark = true)

@Composable
private fun SearchPage(dark: Boolean) {
    val settings = LauncherSettings()
    ProductionSubPage(
        dark = dark,
        title = androidx.compose.ui.res.stringResource(com.vijayabaskar.nlauncher.R.string.settings_section_search),
    ) {
        com.vijayabaskar.nlauncher.ui.settings.SearchSection(
            searchEngine = settings.searchEngine,
            appListOrder = settings.appListOrder,
            learnFromUsage = settings.learnFromUsage,
            onSearchEngineChange = {},
            onAppListOrderChange = {},
            onLearnFromUsageChange = {},
            onClearUsageHistory = {},
            showTitle = false,
            allAppsLayout = settings.allAppsLayout,
            onAllAppsLayoutChange = {},
        )
    }
}

@Composable
fun V2SettingsSearchLight() = SearchPage(dark = false)

@Composable
fun V2SettingsSearchDark() = SearchPage(dark = true)

@Composable
private fun WidgetsPage(dark: Boolean) {
    ProductionSubPage(
        dark = dark,
        title = androidx.compose.ui.res.stringResource(com.vijayabaskar.nlauncher.R.string.settings_section_widgets),
    ) {
        com.vijayabaskar.nlauncher.ui.settings.WidgetsSection(
            home = HomeSettings(),
            onHomeChange = {},
            showTitle = false,
        )
    }
}

@Composable
fun V2SettingsWidgetsLight() = WidgetsPage(dark = false)

@Composable
fun V2SettingsWidgetsDark() = WidgetsPage(dark = true)

@Composable
private fun NotificationsPage(dark: Boolean) {
    ProductionSubPage(
        dark = dark,
        title = androidx.compose.ui.res.stringResource(com.vijayabaskar.nlauncher.R.string.settings_section_notifications),
    ) {
        com.vijayabaskar.nlauncher.ui.settings.NotificationsSection(
            home = HomeSettings(),
            onHomeChange = {},
            showTitle = false,
        )
    }
}

@Composable
fun V2SettingsNotificationsLight() = NotificationsPage(dark = false)

@Composable
fun V2SettingsNotificationsDark() = NotificationsPage(dark = true)

@Composable
private fun BackupPage(dark: Boolean) {
    ProductionSubPage(
        dark = dark,
        title = androidx.compose.ui.res.stringResource(com.vijayabaskar.nlauncher.R.string.settings_section_backup),
    ) {
        com.vijayabaskar.nlauncher.ui.settings.BackupSection(
            backup = com.vijayabaskar.nlauncher.backup.BackupUi(),
            showTitle = false,
        )
    }
}

@Composable
fun V2SettingsBackupLight() = BackupPage(dark = false)

@Composable
fun V2SettingsBackupDark() = BackupPage(dark = true)

@Composable
private fun AboutPage(dark: Boolean) {
    ProductionPage(dark) {
        com.vijayabaskar.nlauncher.ui.settings.SettingsAboutPage(
            versionLabel = "1.0",
            onThemeChange = {},
            onIconsChange = {},
            onBack = {},
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
fun V2SettingsAboutLight() = AboutPage(dark = false)

@Composable
fun V2SettingsAboutDark() = AboutPage(dark = true)

@Composable
private fun HiddenAppsSample(dark: Boolean) {
    ProductionPage(dark) {
        com.vijayabaskar.nlauncher.ui.settings.SettingsDetailPage(
            title = androidx.compose.ui.res.stringResource(com.vijayabaskar.nlauncher.R.string.hidden_apps_title),
            onBack = {},
        ) {
            com.vijayabaskar.nlauncher.ui.settings.HiddenAppsList(
                items = listOf("Camera", "Maps", "Chrome"),
                key = { label -> label },
                label = { label -> label },
                icon = {
                    val colors = LauncherTheme.colors
                    Box(
                        Modifier
                            .size(LauncherTheme.metrics.rowIconSize)
                            .clip(LauncherTheme.shapes.pill)
                            .background(colors.tile3),
                    )
                },
                onUnhide = {},
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
fun V2SettingsHiddenAppsLight() = HiddenAppsSample(dark = false)

@Composable
fun V2SettingsHiddenAppsDark() = HiddenAppsSample(dark = true)

private fun samplePalette(dark: Boolean): com.vijayabaskar.nlauncher.settings.CustomPalette {
    val base = if (dark) {
        com.vijayabaskar.nlauncher.theme.BuiltInPalettes.Dark.colors
    } else {
        com.vijayabaskar.nlauncher.theme.BuiltInPalettes.Light.colors
    }
    return com.vijayabaskar.nlauncher.settings.CustomPalette(
        id = "custom:sample",
        name = if (dark) "Ocean" else "Paper",
        isDark = dark,
        colors = base.copy(accent = if (dark) 0xFF3FB6FF.toInt() else 0xFF0A66D8.toInt()),
    )
}

@Composable
private fun PaletteEditorSample(dark: Boolean) {
    val palette = samplePalette(dark)
    ProductionPage(dark) {
        com.vijayabaskar.nlauncher.ui.settings.SettingsDetailPage(title = palette.name, onBack = {}) {
            com.vijayabaskar.nlauncher.ui.settings.PaletteEditorPage(
                palette = palette,
                isInUse = true,
                onRename = {},
                onUse = {},
                onEditColor = {},
                onShare = {},
                onDelete = {},
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
fun V2SettingsPaletteEditorLight() = PaletteEditorSample(dark = false)

@Composable
fun V2SettingsPaletteEditorDark() = PaletteEditorSample(dark = true)

@Composable
private fun ColorEditorSample(dark: Boolean) {
    val palette = samplePalette(dark)
    val role = com.vijayabaskar.nlauncher.settings.PaletteRole.Accent
    ProductionPage(dark) {
        com.vijayabaskar.nlauncher.ui.settings.SettingsDetailPage(
            title = androidx.compose.ui.res.stringResource(com.vijayabaskar.nlauncher.R.string.settings_role_accent),
            onBack = {},
        ) {
            com.vijayabaskar.nlauncher.ui.settings.ColorEditorPage(
                palette = palette,
                role = role,
                onColorChange = {},
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
fun V2SettingsColorEditorLight() = ColorEditorSample(dark = false)

@Composable
fun V2SettingsColorEditorDark() = ColorEditorSample(dark = true)
