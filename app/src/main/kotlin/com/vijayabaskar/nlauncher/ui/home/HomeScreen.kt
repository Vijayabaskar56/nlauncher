package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.apps.AppSystemFlags
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.settings.GestureAction
import com.vijayabaskar.nlauncher.settings.HomeGesture
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settingsearch.LauncherSettingsSection
import com.vijayabaskar.nlauncher.theme.HomeMetrics
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.ui.GlyphSize
import com.vijayabaskar.nlauncher.ui.LauncherGlyphs
import com.vijayabaskar.nlauncher.ui.selectionIndication

/** Where Home tiles get their icons: cached memory lookups, the last shown icon, and a load. */
class HomeIcons(
    val cached: (InstalledApp, sizePx: Int) -> ImageBitmap?,
    val lastShown: (InstalledApp) -> ImageBitmap?,
    val load: suspend (InstalledApp, sizePx: Int) -> ImageBitmap?,
)

/**
 * The Home surface. F0 stub: draws the clock and the always-visible Search button, so the app
 * opens usable and reaches Search; WP-C builds the pager, grid, dock, folders and widgets here.
 * The parameter list is the contract between F0, WP-C and WP-D.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun HomeScreen(
    home: HomeSettings,
    apps: Map<String, InstalledApp>?,
    hiddenApps: Set<String>,
    icons: HomeIcons,
    iconStyleKey: Any,
    badgeCount: (InstalledApp) -> Int,
    initialPage: Int,
    resets: Int,
    resetToFirstPage: Boolean,
    openFolderId: String?,
    gestureActions: Map<HomeGesture, GestureAction>,
    onGesture: (HomeGesture, anchor: Offset?) -> Unit,
    onPageSettled: (Int) -> Unit,
    onOpenFolder: (String?) -> Unit,
    onLaunch: (InstalledApp) -> Unit,
    onOpenSearch: () -> Unit,
    onHomeChange: ((HomeSettings) -> HomeSettings) -> Unit,
    onAppInfo: (InstalledApp) -> Unit,
    onUninstall: (InstalledApp) -> Unit,
    loadSystemFlags: suspend (InstalledApp) -> AppSystemFlags?,
    onAddWidget: (page: Int) -> Unit,
    onOpenSettings: (LauncherSettingsSection?) -> Unit,
    onDeleteWidget: (appWidgetId: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout)),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        if (home.showClock) HomeClock(modifier = Modifier.fillMaxWidth())
        Spacer(modifier = Modifier.weight(1f))
        HomeSearchButton(onClick = onOpenSearch, modifier = Modifier.fillMaxWidth())
    }
}

/** The always-visible Search entry. WP-C restyles it as part of the Home column. */
@Composable
private fun HomeSearchButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LauncherTheme.colors
    val metrics = LauncherTheme.metrics
    val openLabel = stringResource(R.string.home_open_search)

    Row(
        modifier = modifier
            .padding(horizontal = HomeMetrics.padH, vertical = 8.dp)
            .height(HomeMetrics.searchButton)
            .clip(LauncherTheme.shapes.field)
            .background(colors.backgroundSecondary)
            .clickable(
                interactionSource = null,
                indication = selectionIndication(),
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = openLabel }
            .padding(horizontal = metrics.rowHorizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = LauncherGlyphs.Search,
            contentDescription = null,
            tint = colors.textTertiary,
            modifier = Modifier.size(GlyphSize),
        )
        Spacer(modifier = Modifier.width(metrics.rowIconGap))
        Text(
            text = stringResource(R.string.home_search),
            style = LauncherTheme.typography.title,
            color = colors.textSecondary,
            maxLines = 1,
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}
