package com.vijayabaskar.nlauncher.ui.settings

import android.content.ClipData
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.ui.res.stringResource
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.backup.BackupUi
import com.vijayabaskar.nlauncher.icons.IconPack
import com.vijayabaskar.nlauncher.search.UsageHistory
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
import com.vijayabaskar.nlauncher.usage.DataStoreUsageRepository
import kotlinx.coroutines.launch

private const val OPAQUE = 1f

private enum class SettingsPage { Main, PaletteEditor, ColorEditor, HiddenApps }

/**
 * Every launcher setting. It shows [settings] and reports each change through [onSettingsChange];
 * hosted inside `NLauncherTheme(settings.theme)`, each change restyles this screen at once. Its own
 * pages (palette editor, colour picker) are local state: Back goes up one page, and from the top
 * page calls [onBack]. [initialSection] is the part search asked for; null opens at the top.
 * [hiddenApps] fills the Hidden apps page; settings reads no app list of its own.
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
    onClearUsageHistory: (() -> Unit)? = null,
) {
    var editorPaletteId by rememberSaveable { mutableStateOf<String?>(null) }
    var editorRoleName by rememberSaveable { mutableStateOf<String?>(null) }
    var isHiddenAppsOpen by rememberSaveable { mutableStateOf(false) }
    // A palette just created is shown before the store reports it back, so opening it never flashes the main page.
    var createdPalette by remember { mutableStateOf<CustomPalette?>(null) }

    val editedPalette = editorPaletteId?.let { paletteId ->
        settings.theme.customPalettes.firstOrNull { palette -> palette.id == paletteId }
            ?: createdPalette?.takeIf { palette -> palette.id == paletteId }
    }
    val editedRole = editorRoleName?.let { roleName -> PaletteRole.entries.firstOrNull { role -> role.name == roleName } }
    // Derived from settings, so a palette that disappears (deleted, reset elsewhere) drops back to the main page.
    val page = when {
        isHiddenAppsOpen -> SettingsPage.HiddenApps
        editedPalette == null -> SettingsPage.Main
        editedRole == null -> SettingsPage.PaletteEditor
        else -> SettingsPage.ColorEditor
    }

    fun goUp() {
        when (page) {
            SettingsPage.ColorEditor -> editorRoleName = null
            SettingsPage.PaletteEditor -> editorPaletteId = null
            SettingsPage.HiddenApps -> isHiddenAppsOpen = false
            SettingsPage.Main -> onBack()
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

    BackHandler(onBack = ::goUp)

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val resources = LocalResources.current
    val colors = LauncherTheme.colors
    val clearUsageHistory: () -> Unit = onClearUsageHistory ?: {
        scope.launch { DataStoreUsageRepository.getInstance(context).update { UsageHistory() } }
    }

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

    val title = when (page) {
        SettingsPage.Main -> stringResource(R.string.settings_title)
        SettingsPage.PaletteEditor -> editedPalette?.name.orEmpty()
        SettingsPage.ColorEditor -> editedRole?.let { role -> paletteRoleName(role) }.orEmpty()
        SettingsPage.HiddenApps -> stringResource(R.string.hidden_apps_title)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        // The panel colour carries the opacity setting; settings stay opaque so they read over any wallpaper.
        containerColor = colors.background.copy(alpha = OPAQUE),
        contentColor = colors.text,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            SettingsTopBar(
                title = title,
                onBack = ::goUp,
                modifier = Modifier.windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                ),
            )
        },
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    containerColor = colors.text,
                    contentColor = colors.backgroundSecondary,
                    shape = LauncherTheme.shapes.field,
                ) {
                    Text(text = data.visuals.message, style = LauncherTheme.typography.body)
                }
            }
        },
    ) { innerPadding ->
        // Padding goes outside each page's scroll, so the keyboard shrinks the viewport and a
        // focused field scrolls into the visible part instead of staying under the keyboard.
        val pageModifier = Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)
        when (page) {
            SettingsPage.Main -> SettingsMainPage(
                settings = settings,
                iconPacks = iconPacks,
                onThemeChange = ::changeTheme,
                onIconsChange = ::changeIcons,
                onHomeChange = ::changeHome,
                onSearchEngineChange = { engine -> onSettingsChange { current -> current.copy(searchEngine = engine) } },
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
                hiddenAppCount = hiddenApps.apps.size,
                onOpenHiddenApps = { isHiddenAppsOpen = true },
                modifier = pageModifier,
                initialSection = initialSection,
                backup = backup,
                onAppListOrderChange = { order -> onSettingsChange { current -> current.copy(appListOrder = order) } },
                onLearnFromUsageChange = { learn -> onSettingsChange { current -> current.copy(learnFromUsage = learn) } },
                onClearUsageHistory = clearUsageHistory,
            )
            SettingsPage.PaletteEditor -> {
                val palette = editedPalette ?: return@Scaffold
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
                    modifier = pageModifier,
                )
            }
            SettingsPage.ColorEditor -> {
                val palette = editedPalette ?: return@Scaffold
                val role = editedRole ?: return@Scaffold
                ColorEditorPage(
                    palette = palette,
                    role = role,
                    onColorChange = { argb -> changeTheme { theme -> theme.setCustomPaletteColor(palette.id, role, argb) } },
                    modifier = pageModifier,
                )
            }
            SettingsPage.HiddenApps -> HiddenAppsPage(hiddenApps = hiddenApps, modifier = pageModifier)
        }
    }
}
