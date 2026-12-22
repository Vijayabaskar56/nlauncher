package com.vijayabaskar.nlauncher.ui.settings

import android.content.ClipData
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.apps.withProfileInSearch
import com.vijayabaskar.nlauncher.backup.BackupUi
import com.vijayabaskar.nlauncher.icons.IconPack
import com.vijayabaskar.nlauncher.settings.CustomPalette
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.IconSettings
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import com.vijayabaskar.nlauncher.settings.PaletteRole
import com.vijayabaskar.nlauncher.settings.PaletteSharing
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.settings.addAndSelectCustomPalette
import com.vijayabaskar.nlauncher.settings.addCustomPalette
import com.vijayabaskar.nlauncher.settings.cleanPaletteName
import com.vijayabaskar.nlauncher.settings.deleteCustomPalette
import com.vijayabaskar.nlauncher.settings.newCustomPaletteId
import com.vijayabaskar.nlauncher.settings.paletteIdFor
import com.vijayabaskar.nlauncher.settings.renameCustomPalette
import com.vijayabaskar.nlauncher.settings.selectPalette
import com.vijayabaskar.nlauncher.settings.setCustomPaletteColor
import com.vijayabaskar.nlauncher.settingsearch.LauncherSettingsSection
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.SystemBarsEffect
import com.vijayabaskar.nlauncher.ui.components.LocalV2ListEnterGroup
import com.vijayabaskar.nlauncher.ui.components.V2ListEnterGroup
import com.vijayabaskar.nlauncher.ui.components.V2SurfaceSpecs
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled
import kotlinx.coroutines.launch

private enum class SettingsPage {
    Main,
    Appearance,
    HomeScreen,
    Search,
    Gestures,
    Widgets,
    Notifications,
    Backup,
    About,
    PaletteEditor,
    ColorEditor,
    HiddenApps,
    QuickActions,
    Profiles,
}

private fun rootPageFor(section: LauncherSettingsSection?): SettingsPage = when (section) {
    null, LauncherSettingsSection.Apps -> SettingsPage.Main
    LauncherSettingsSection.Appearance,
    LauncherSettingsSection.Panel,
    LauncherSettingsSection.Text,
    LauncherSettingsSection.Icons,
    -> SettingsPage.Appearance
    LauncherSettingsSection.Home -> SettingsPage.HomeScreen
    LauncherSettingsSection.Widgets -> SettingsPage.Widgets
    LauncherSettingsSection.Notifications -> SettingsPage.Notifications
    LauncherSettingsSection.Gestures -> SettingsPage.Gestures
    LauncherSettingsSection.Search -> SettingsPage.Search
    LauncherSettingsSection.Backup -> SettingsPage.Backup
}

private val SettingsPage.depth: Int
    get() = when (this) {
        SettingsPage.Main -> 0
        SettingsPage.Appearance,
        SettingsPage.HomeScreen,
        SettingsPage.Search,
        SettingsPage.Gestures,
        SettingsPage.Widgets,
        SettingsPage.Notifications,
        SettingsPage.Backup,
        SettingsPage.About,
        SettingsPage.HiddenApps,
        SettingsPage.Profiles,
        -> 1
        SettingsPage.PaletteEditor, SettingsPage.QuickActions -> 2
        SettingsPage.ColorEditor -> 3
    }

/**
 * The page an AnimatedContent slot draws, with the editor's palette and role carried on it.
 * An outgoing editor keeps rendering its last content while the ids that opened it are cleared.
 */
private data class SettingsPageTarget(
    val page: SettingsPage,
    val palette: CustomPalette? = null,
    val role: PaletteRole? = null,
)

/**
 * Every launcher setting. It shows [settings] and reports each change through [onSettingsChange];
 * hosted inside `NLauncherTheme(settings.theme)`, each change restyles this screen at once. Each
 * settings section has its own v2 page; Back goes up a level, and from the top calls [onBack].
 * [initialSection] is the part search asked for; null opens at the top. [hiddenApps] fills the
 * Hidden apps page; settings reads no app list of its own.
 */
@Composable
fun SettingsScreen(
    settings: LauncherSettings,
    iconPacks: List<IconPack>,
    onSettingsChange: (transform: (LauncherSettings) -> LauncherSettings) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    initialSection: LauncherSettingsSection? = null,
    hiddenApps: HiddenApps = HiddenApps.None,
    // Inert until the activity's backup controller passes the real one.
    backup: BackupUi = BackupUi(),
    // Null wipes the process-wide usage store directly, so the page works before an activity wires it.
    onClearUsageHistory: () -> Unit = {},
    // The bottom pill opens the launcher's search, where the phone's and the launcher's settings
    // pages are found. Inert in previews and tests that do not wire it.
    onSearchSettings: () -> Unit = {},
    onOpenHome: () -> Unit = {},
    onOpenAllApps: () -> Unit = {},
    onOpenWallpaper: () -> Unit = {},
    onOpenTags: () -> Unit = {},
    onAtRootChanged: (Boolean) -> Unit = {},
    profiles: ProfilesUi = ProfilesUi(),
    gestureApps: GestureAppChoices = GestureAppChoices.None,
    searchApps: SearchAppChoices = SearchAppChoices.None,
) {
    SystemBarsEffect()
    val rootPage = rememberSaveable { mutableStateOf(rootPageFor(initialSection)) }
    var selectedPage by rememberSaveable { mutableStateOf<SettingsPage?>(null) }
    val initialAnchor = remember { initialSection?.takeIf { it in setOf(LauncherSettingsSection.Panel, LauncherSettingsSection.Text, LauncherSettingsSection.Icons) } }
    val scrollToHiddenApps = remember { initialSection == LauncherSettingsSection.Apps }
    val initialHomeScroll = remember { initialSection == LauncherSettingsSection.Home }
    var editorPaletteId by rememberSaveable { mutableStateOf<String?>(null) }
    var editorRoleName by rememberSaveable { mutableStateOf<String?>(null) }
    var isHiddenAppsOpen by rememberSaveable { mutableStateOf(false) }
    var isQuickActionsOpen by rememberSaveable { mutableStateOf(false) }
    // A palette just created is shown before the store reports it back, so opening it never flashes the main page.
    var createdPalette by remember { mutableStateOf<CustomPalette?>(null) }

    // Re-opening Settings with another section must not land on the previously opened page.
    var seededSection by rememberSaveable { mutableStateOf(initialSection) }
    LaunchedEffect(initialSection) {
        if (seededSection != initialSection) {
            seededSection = initialSection
            rootPage.value = rootPageFor(initialSection)
            selectedPage = null
            editorPaletteId = null
            editorRoleName = null
            isHiddenAppsOpen = false
            isQuickActionsOpen = false
        }
    }

    val editedPalette = editorPaletteId?.let { paletteId ->
        settings.theme.customPalettes.firstOrNull { palette -> palette.id == paletteId }
            ?: createdPalette?.takeIf { palette -> palette.id == paletteId }
    }
    val editedRole = editorRoleName?.let { roleName -> PaletteRole.entries.firstOrNull { role -> role.name == roleName } }
    val page = when {
        isHiddenAppsOpen -> SettingsPage.HiddenApps
        isQuickActionsOpen -> SettingsPage.QuickActions
        editedPalette != null && editedRole != null -> SettingsPage.ColorEditor
        editedPalette != null -> SettingsPage.PaletteEditor
        else -> selectedPage ?: rootPage.value
    }
    val pageTarget = SettingsPageTarget(page = page, palette = editedPalette, role = editedRole)

    fun goUp() {
        when {
            editorRoleName != null -> editorRoleName = null
            editorPaletteId != null -> editorPaletteId = null
            isHiddenAppsOpen -> isHiddenAppsOpen = false
            isQuickActionsOpen -> isQuickActionsOpen = false
            selectedPage != null -> selectedPage = null
            else -> onBack()
        }
    }

    fun openPalette(paletteId: String) {
        editorRoleName = null
        editorPaletteId = paletteId
    }

    fun changeTheme(transform: (ThemeSettings) -> ThemeSettings) {
        onSettingsChange { current -> current.copy(theme = transform(current.theme)) }
    }

    fun changeIcons(transform: (IconSettings) -> IconSettings) {
        onSettingsChange { current -> current.copy(icons = transform(current.icons)) }
    }

    fun changeHome(transform: (HomeSettings) -> HomeSettings) {
        onSettingsChange { current -> current.copy(home = transform(current.home)) }
    }

    // At a root page the hosting activity owns Back so its predictive gesture can slide the
    // whole Settings surface away; inside Settings the page stack pops one level at a time.
    val atRoot = selectedPage == null && editorRoleName == null && editorPaletteId == null && !isHiddenAppsOpen && !isQuickActionsOpen
    LaunchedEffect(atRoot) { onAtRootChanged(atRoot) }
    BackHandler(enabled = !atRoot, onBack = ::goUp)

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val resources = LocalResources.current
    val colors = LauncherTheme.colors

    fun showMessage(message: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(backup.message) {
        val message = backup.message ?: return@LaunchedEffect
        showMessage(backupMessageText(resources, message))
        backup.onMessageShown()
    }

    fun importPalette() {
        scope.launch {
            val clipText = clipboard.getClipEntry()?.clipData
                ?.takeIf { clip -> clip.itemCount > 0 }
                ?.getItemAt(0)
                ?.coerceToText(context)
                ?.toString()
                .orEmpty()
            val imported = PaletteSharing.import(clipText, newId = newCustomPaletteId())
            if (imported == null) {
                showMessage(resources.getString(R.string.settings_import_palette_invalid))
                return@launch
            }
            changeTheme { theme -> theme.addCustomPalette(imported) }
            showMessage(resources.getString(R.string.settings_import_palette_done, imported.name))
        }
    }

    fun sharePalette(palette: CustomPalette) {
        scope.launch {
            clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(resources.getString(R.string.settings_palette_clip_label), PaletteSharing.export(palette))))
            showMessage(resources.getString(R.string.settings_palette_editor_copied))
        }
    }

    val versionLabel = remember(context) {
        try {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
        } catch (_: PackageManager.NameNotFoundException) {
            ""
        }
    }
    val widgets = settings.home.widgets
    val widgetPages = widgets.map { widget -> widget.page }.distinct().size
    val widgetsSubtitle = if (widgets.isEmpty()) {
        stringResource(R.string.settings_widgets_summary_none)
    } else {
        resources.getQuantityString(R.plurals.settings_widgets_summary, widgetPages, widgets.size, widgetPages)
    }
    val mainSummary = SettingsMainSummary(
        widgetsSubtitle = widgetsSubtitle,
        versionLabel = versionLabel,
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colors.bg,
        contentColor = colors.text,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    containerColor = colors.text,
                    contentColor = colors.bg,
                    shape = LauncherTheme.shapes.row,
                ) {
                    Text(text = data.visuals.message, style = LauncherTheme.typography.body)
                }
            }
        },
    ) { innerPadding ->
        val pageModifier = Modifier
            .padding(innerPadding)
            .consumeWindowInsets(innerPadding)
            .imePadding()
        val animationsDisabled = rememberAnimationsDisabled()
        val slideOffsetPx = with(LocalDensity.current) { 28.dp.roundToPx() }
        AnimatedContent(
            targetState = pageTarget,
            modifier = pageModifier.fillMaxSize(),
            contentKey = { target -> target.page },
            transitionSpec = {
                if (animationsDisabled) {
                    (EnterTransition.None togetherWith ExitTransition.None).using(null)
                } else {
                    val forward = targetState.page.depth >= initialState.page.depth
                    val enter = fadeIn(V2SurfaceSpecs.enter(animationsDisabled = false)) +
                        slideInVertically(V2SurfaceSpecs.slide(animationsDisabled = false)) {
                            if (forward) slideOffsetPx else -slideOffsetPx
                        }
                    val exit = fadeOut(V2SurfaceSpecs.exit(animationsDisabled = false)) +
                        slideOutVertically(V2SurfaceSpecs.slide(animationsDisabled = false)) {
                            if (forward) -slideOffsetPx else slideOffsetPx
                        }
                    (enter togetherWith exit).using(null)
                }
            },
            label = "settingsPage",
        ) { target ->
        val enterGroup = remember(target.page) { V2ListEnterGroup() }
        androidx.compose.runtime.CompositionLocalProvider(
            LocalV2ListEnterGroup provides enterGroup,
        ) {
        when (target.page) {
            SettingsPage.Main -> SettingsMainPage(
                summary = mainSummary,
                hiddenAppCount = hiddenApps.count,
                onOpenAppearance = { selectedPage = SettingsPage.Appearance },
                onOpenHomeScreen = { selectedPage = SettingsPage.HomeScreen },
                onOpenSearch = { selectedPage = SettingsPage.Search },
                onOpenGestures = { selectedPage = SettingsPage.Gestures },
                onOpenWidgets = { selectedPage = SettingsPage.Widgets },
                onOpenNotifications = { selectedPage = SettingsPage.Notifications },
                onOpenBackup = { selectedPage = SettingsPage.Backup },
                onOpenAbout = { selectedPage = SettingsPage.About },
                onOpenHiddenApps = { isHiddenAppsOpen = true },
                modifier = Modifier.fillMaxSize(),
                scrollToHiddenApps = scrollToHiddenApps,
                searchSettings = onSearchSettings,
                onOpenHome = onOpenHome,
                onOpenAllApps = onOpenAllApps,
                onOpenWallpaper = onOpenWallpaper,
                onOpenTags = onOpenTags,
                onOpenProfiles = { selectedPage = SettingsPage.Profiles },
            )
            SettingsPage.Appearance -> SettingsAppearancePage(
                settings = settings,
                iconPacks = iconPacks,
                onThemeChange = ::changeTheme,
                onIconsChange = ::changeIcons,
                onDuplicatePalette = { isDark, source ->
                    val copy = CustomPalette(
                        id = newCustomPaletteId(),
                        name = cleanPaletteName(resources.getString(R.string.settings_palette_copy_name, source.name)),
                        isDark = isDark,
                        colors = source.colors,
                    )
                    createdPalette = copy
                    changeTheme { theme -> theme.addAndSelectCustomPalette(copy) }
                    openPalette(copy.id)
                },
                onOpenPalette = ::openPalette,
                onImportPalette = ::importPalette,
                onBack = ::goUp,
                modifier = Modifier.fillMaxSize(),
                initialAnchor = initialAnchor,
            )
            SettingsPage.HomeScreen -> SettingsHomeScreenPage(
                home = settings.home,
                onHomeChange = ::changeHome,
                onBack = ::goUp,
                modifier = Modifier.fillMaxSize(),
                initialScrollToClock = initialHomeScroll,
                onlineResults = settings.onlineResults,
            )
            SettingsPage.Search -> SettingsSectionPage(
                title = stringResource(R.string.settings_section_search),
                onBack = ::goUp,
                modifier = Modifier.fillMaxSize(),
            ) {
                SearchSettingsContent(
                    settings = settings,
                    onSettingsChange = onSettingsChange,
                    onClearUsageHistory = onClearUsageHistory,
                    onOpenQuickActions = { isQuickActionsOpen = true },
                )
                SearchTileSection()
            }
            SettingsPage.QuickActions -> SettingsSectionPage(
                title = stringResource(R.string.settings_quick_actions_title),
                onBack = ::goUp,
                modifier = Modifier.fillMaxSize(),
            ) {
                QuickActionsSettingsContent(settings = settings, onSettingsChange = onSettingsChange, searchApps = searchApps)
            }
            SettingsPage.Gestures -> SettingsSectionPage(
                title = stringResource(R.string.settings_section_gestures),
                onBack = ::goUp,
                modifier = Modifier.fillMaxSize(),
            ) {
                GesturesSection(home = settings.home, onHomeChange = ::changeHome, showTitle = false, appChoices = gestureApps)
            }
            SettingsPage.Widgets -> SettingsSectionPage(
                title = stringResource(R.string.settings_section_widgets),
                onBack = ::goUp,
                modifier = Modifier.fillMaxSize(),
            ) {
                WidgetsSection(home = settings.home, onHomeChange = ::changeHome, showTitle = false)
            }
            SettingsPage.Notifications -> SettingsSectionPage(
                title = stringResource(R.string.settings_section_notifications),
                onBack = ::goUp,
                modifier = Modifier.fillMaxSize(),
            ) {
                NotificationsSection(home = settings.home, onHomeChange = ::changeHome, showTitle = false)
            }
            SettingsPage.Backup -> SettingsSectionPage(
                title = stringResource(R.string.settings_section_backup),
                onBack = ::goUp,
                modifier = Modifier.fillMaxSize(),
            ) {
                BackupSection(backup = backup, showTitle = false)
            }
            SettingsPage.About -> SettingsAboutPage(
                versionLabel = versionLabel,
                onThemeChange = ::changeTheme,
                onIconsChange = ::changeIcons,
                onBack = ::goUp,
                modifier = Modifier.fillMaxSize(),
            )
            SettingsPage.PaletteEditor -> target.palette?.let { palette ->
                SettingsDetailPage(
                    title = palette.name,
                    onBack = ::goUp,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    PaletteEditorPage(
                        palette = palette,
                        isInUse = settings.theme.paletteIdFor(palette.isDark) == palette.id,
                        onRename = { name -> changeTheme { theme -> theme.renameCustomPalette(palette.id, name) } },
                        onUse = { changeTheme { theme -> theme.selectPalette(palette.isDark, palette.id) } },
                        onEditColor = { role -> editorRoleName = role.name },
                        onShare = { sharePalette(palette) },
                        onDelete = {
                            editorPaletteId = null
                            changeTheme { theme -> theme.deleteCustomPalette(palette.id) }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            SettingsPage.ColorEditor -> if (target.palette != null && target.role != null) {
                val palette = target.palette
                val role = target.role
                SettingsDetailPage(
                    title = paletteRoleName(role),
                    onBack = ::goUp,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    ColorEditorPage(
                        palette = palette,
                        role = role,
                        onColorChange = { argb -> changeTheme { theme -> theme.setCustomPaletteColor(palette.id, role, argb) } },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            SettingsPage.Profiles -> SettingsSectionPage(
                title = stringResource(R.string.profiles_title),
                onBack = ::goUp,
                modifier = Modifier.fillMaxSize(),
            ) {
                ProfilesSection(
                    profiles = profiles,
                    hiddenFromSearch = settings.profilesHiddenFromSearch,
                    onShowInSearchChange = { kind, shown -> onSettingsChange { current -> current.withProfileInSearch(kind, shown) } },
                )
            }
            SettingsPage.HiddenApps -> SettingsDetailPage(
                title = stringResource(R.string.hidden_apps_title),
                onBack = ::goUp,
                modifier = Modifier.fillMaxSize(),
            ) {
                HiddenAppsPage(hiddenApps = hiddenApps, modifier = Modifier.weight(1f))
            }
        }

        }
        }
    }
}
