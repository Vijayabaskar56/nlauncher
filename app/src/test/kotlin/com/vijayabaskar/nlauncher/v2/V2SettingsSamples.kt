package com.vijayabaskar.nlauncher.v2

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.FontChoice
import com.vijayabaskar.nlauncher.settings.HomeLayout
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.IconSettings
import com.vijayabaskar.nlauncher.settings.IconShape
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import com.vijayabaskar.nlauncher.theme.ThemeMode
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
import com.vijayabaskar.nlauncher.ui.home.LocalPinnedClock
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
        CompositionLocalProvider(LocalPinnedClock provides FixtureClock) {
            SettingsHomeScreenPage(
                home = home,
                theme = lightTheme(),
                onHomeChange = {},
                onBack = {},
                modifier = Modifier.fillMaxSize(),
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
        CompositionLocalProvider(LocalPinnedClock provides FixtureClock) {
            SettingsHomeScreenPage(
                home = HomeSettings(
                    pageCount = 3,
                    layout = HomeLayout(columns = 4, rows = 6, showLabels = false),
                ),
                theme = ThemeSettings(mode = if (dark) ThemeMode.Dark else ThemeMode.Light),
                onHomeChange = {},
                onBack = {},
                modifier = Modifier.fillMaxSize(),
            )
        }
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
private fun SearchPage(
    dark: Boolean,
    providers: List<Pair<com.vijayabaskar.nlauncher.search.SearchProviderId, com.vijayabaskar.nlauncher.search.ProviderState>> = emptyList(),
    onlineResults: Boolean = false,
) {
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
            providers = providers,
            onlineResults = onlineResults,
        )
    }
}

@Composable
fun V2SettingsSearchLight() = SearchPage(dark = false)

@Composable
fun V2SettingsSearchDark() = SearchPage(dark = true)

/** Every provider, in the states a user meets: one waiting for access, one off, the rest ready. */
private fun providerRows(onlineResults: Boolean): List<Pair<com.vijayabaskar.nlauncher.search.SearchProviderId, com.vijayabaskar.nlauncher.search.ProviderState>> {
    val granted = setOf(com.vijayabaskar.nlauncher.search.RequiredAccess.Calendar, com.vijayabaskar.nlauncher.search.RequiredAccess.Media)
    val off = setOf(com.vijayabaskar.nlauncher.search.SearchProviderId.Files, com.vijayabaskar.nlauncher.search.SearchProviderId.Currency)
    return (com.vijayabaskar.nlauncher.search.SearchProviderId.entries - com.vijayabaskar.nlauncher.search.SearchProviderId.Notes).map { id ->
        id to com.vijayabaskar.nlauncher.search.providerState(id, enabled = id !in off, onlineResults = onlineResults, granted = granted)
    }
}

/** What ships today: the registered sources only, contacts not yet allowed, calendar ready, files switched off, and no Notes app. */
private fun registeredRows(): List<Pair<com.vijayabaskar.nlauncher.search.SearchProviderId, com.vijayabaskar.nlauncher.search.ProviderState>> {
    val granted = setOf(com.vijayabaskar.nlauncher.search.RequiredAccess.Calendar)
    val shown = com.vijayabaskar.nlauncher.ui.providerRegistry.map { registration -> registration.id } - com.vijayabaskar.nlauncher.search.SearchProviderId.Notes
    return shown.map { id ->
        id to com.vijayabaskar.nlauncher.search.providerState(
            id,
            enabled = id != com.vijayabaskar.nlauncher.search.SearchProviderId.Files,
            onlineResults = false,
            granted = granted,
        )
    }
}

@Composable
fun V2SettingsSearchRegisteredLight() = SearchPage(dark = false, providers = registeredRows())

@Composable
fun V2SettingsSearchRegisteredDark() = SearchPage(dark = true, providers = registeredRows())

@Composable
fun V2SettingsSearchProvidersLight() = SearchPage(dark = false, providers = providerRows(onlineResults = false))

@Composable
fun V2SettingsSearchProvidersDark() = SearchPage(dark = true, providers = providerRows(onlineResults = false))

@Composable
fun V2SettingsSearchProvidersOnlineDark() = SearchPage(dark = true, providers = providerRows(onlineResults = true), onlineResults = true)

@Composable
private fun WidgetsPage(dark: Boolean, home: HomeSettings = HomeSettings()) {
    ProductionSubPage(
        dark = dark,
        title = androidx.compose.ui.res.stringResource(com.vijayabaskar.nlauncher.R.string.settings_section_widgets),
    ) {
        com.vijayabaskar.nlauncher.ui.settings.WidgetsSection(
            home = home,
            onHomeChange = {},
            showTitle = false,
        )
    }
}

@Composable
fun V2SettingsWidgetsLight() = WidgetsPage(dark = false)

@Composable
fun V2SettingsWidgetsDark() = WidgetsPage(dark = true)

/** "Glass widgets" on, before the user gives access to the wallpaper. */
@Composable
fun V2SettingsWidgetsGlassLight() = WidgetsPage(dark = false, home = HomeSettings(glassWidgets = true))

/** Two widgets from one provider on page 1: same glyph and label, told apart by size and spot. */
private val TwinWidgetsHome = HomeSettings(
    pageCount = 2,
    widgets = listOf(
        com.vijayabaskar.nlauncher.settings.PlacedWidget(
            appWidgetId = 41, provider = "com.example.clock/.ClockWidget", heightDp = 176, page = 0, x = 0, y = 0, spanX = 4, spanY = 2,
        ),
        com.vijayabaskar.nlauncher.settings.PlacedWidget(
            appWidgetId = 42, provider = "com.example.clock/.ClockWidget", heightDp = 176, page = 0, x = 2, y = 3, spanX = 2, spanY = 2,
        ),
    ),
)

@Composable
fun V2SettingsWidgetsPlacedLight() = WidgetsPage(dark = false, home = TwinWidgetsHome)

@Composable
fun V2SettingsWidgetsPlacedDark() = WidgetsPage(dark = true, home = TwinWidgetsHome)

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
        val listState = androidx.compose.foundation.lazy.rememberLazyListState()
        com.vijayabaskar.nlauncher.ui.settings.SettingsDetailPage(
            title = androidx.compose.ui.res.stringResource(com.vijayabaskar.nlauncher.R.string.hidden_apps_title),
            onBack = {},
            state = listState,
        ) { bigTitle ->
            com.vijayabaskar.nlauncher.ui.settings.HiddenAppsList(
                listState = listState,
                bigTitle = bigTitle,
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
        val scrollState = androidx.compose.foundation.rememberScrollState()
        com.vijayabaskar.nlauncher.ui.settings.SettingsDetailPage(title = palette.name, onBack = {}, state = scrollState) { bigTitle ->
            com.vijayabaskar.nlauncher.ui.settings.PaletteEditorPage(
                scrollState = scrollState,
                bigTitle = bigTitle,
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
        val scrollState = androidx.compose.foundation.rememberScrollState()
        com.vijayabaskar.nlauncher.ui.settings.SettingsDetailPage(
            title = androidx.compose.ui.res.stringResource(com.vijayabaskar.nlauncher.R.string.settings_role_accent),
            onBack = {},
            state = scrollState,
        ) { bigTitle ->
            com.vijayabaskar.nlauncher.ui.settings.ColorEditorPage(
                scrollState = scrollState,
                bigTitle = bigTitle,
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
