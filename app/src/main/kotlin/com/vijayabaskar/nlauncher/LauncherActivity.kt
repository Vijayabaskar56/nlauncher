package com.vijayabaskar.nlauncher

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vijayabaskar.nlauncher.icons.IconStyle
import com.vijayabaskar.nlauncher.settings.AppOverride
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.SystemBarsEffect
import com.vijayabaskar.nlauncher.theme.WallpaperBlurEffect
import com.vijayabaskar.nlauncher.ui.AppCustomizeSheet
import com.vijayabaskar.nlauncher.ui.LauncherScreen
import com.vijayabaskar.nlauncher.ui.LauncherViewModel
import com.vijayabaskar.nlauncher.ui.RowIcons
import com.vijayabaskar.nlauncher.ui.settings.SettingsScreen

class LauncherActivity : ComponentActivity() {
    private val viewModel: LauncherViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            // Until the stored settings are read only the wallpaper shows, never the wrong theme.
            val settings = viewModel.settings.collectAsStateWithLifecycle().value ?: return@setContent
            NLauncherTheme(settings.theme) {
                SystemBarsEffect()
                if (viewModel.isSettingsOpen) {
                    val iconPacks by viewModel.iconPacks.collectAsStateWithLifecycle()
                    SettingsScreen(
                        settings = settings,
                        iconPacks = iconPacks,
                        onSettingsChange = viewModel::updateSettings,
                        onBack = viewModel::closeSettings,
                    )
                } else {
                    WallpaperBlurEffect(settings.theme.wallpaperBlurDp)
                    Launcher(viewModel, settings)
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.refreshIconDay()
    }

    // Home pressed while the launcher is already in front arrives here, not in onCreate.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        viewModel.clearQuery()
        viewModel.stopCustomizing()
        viewModel.closeSettings()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) viewModel.clearQuery()
    }
}

/** Everything that changes an icon's pixels. Rows reload their icons when it changes. */
private data class IconReloadKey(
    val style: IconStyle,
    val appOverrides: Map<String, AppOverride>,
    val appListGeneration: Int,
    val iconDay: Long,
)

@Composable
private fun Launcher(viewModel: LauncherViewModel, settings: LauncherSettings) {
    val results by viewModel.results.collectAsStateWithLifecycle()
    val colors = LauncherTheme.colors
    val iconStyle = remember(settings.icons, colors) {
        IconStyle(
            settings = settings.icons,
            themedBackgroundArgb = colors.backgroundSecondary.toArgb(),
            themedForegroundArgb = colors.accent.toArgb(),
        )
    }
    val iconReloadKey = IconReloadKey(
        style = iconStyle,
        appOverrides = settings.appOverrides,
        appListGeneration = viewModel.appListGeneration,
        iconDay = viewModel.iconDay,
    )
    val rowIcons = remember(viewModel, iconStyle) {
        RowIcons(
            cached = { app, sizePx -> viewModel.cachedIcon(app, sizePx, iconStyle) },
            lastShown = viewModel::lastShownIcon,
            load = { app, sizePx -> viewModel.loadIcon(app, sizePx, iconStyle) },
        )
    }

    // Draws every row's icon ahead of the list, at the size the rows ask for. A new key cancels the
    // old warm-up and starts again; icons already drawn come straight from the cache.
    val apps by viewModel.apps.collectAsStateWithLifecycle()
    val rowIconSizePx = with(LocalDensity.current) { LauncherTheme.metrics.rowIconSize.roundToPx() }
    LaunchedEffect(apps, rowIconSizePx, iconReloadKey) {
        viewModel.warmIcons(apps, rowIconSizePx, iconStyle)
    }

    LauncherScreen(
        query = viewModel.query,
        results = results,
        onQueryChange = viewModel::onQueryChange,
        onLaunch = viewModel::launch,
        icons = rowIcons,
        iconStyleKey = iconReloadKey,
        onOpenSettings = viewModel::openSettings,
        onCustomizeApp = viewModel::startCustomizing,
    )

    viewModel.customizingApp?.let { app ->
        val iconPacks by viewModel.iconPacks.collectAsStateWithLifecycle()
        AppCustomizeSheet(
            app = app,
            override = settings.appOverrides[app.id],
            iconPacks = iconPacks,
            preferredPack = settings.icons.iconPackPackage,
            loadAppIcon = { customizedApp, sizePx -> viewModel.loadOwnIcon(customizedApp, sizePx, iconStyle) },
            cachedAppIcon = { customizedApp, sizePx -> viewModel.cachedOwnIcon(customizedApp, sizePx, iconStyle) },
            packIcons = viewModel::packIcons,
            loadPackIcon = viewModel::loadPackIcon,
            cachedPackIcon = viewModel::cachedPackIcon,
            onSave = { override -> viewModel.saveOverride(app, override) },
            onDismiss = viewModel::stopCustomizing,
        )
    }
}
