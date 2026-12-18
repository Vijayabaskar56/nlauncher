package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.apps.AppShortcut
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.ui.AsyncIcon
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2MenuItemPill

private const val MENU_TOP_DP = 380
private const val LIFTED_TOP_DP = 688

/**
 * The app menu a long press on a tile opens, as a stack of glass menu pills over a scrim, with
 * the lifted tile pinned at the bottom. It offers only actions the launcher has: app info,
 * removing the tile, and the app's own shortcuts.
 */
@Composable
internal fun HomeTileMenuOverlay(
    label: String,
    app: InstalledApp?,
    shortcuts: List<AppShortcut>,
    icons: HomeIcons,
    iconStyleKey: Any,
    onAppInfo: (() -> Unit)?,
    onRemove: (() -> Unit)?,
    onLaunchShortcut: (AppShortcut) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LauncherTheme.colors
    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.scrimGlass)
                .clickable(interactionSource = null, indication = null, onClick = onDismiss),
        )
        Column(
            modifier = Modifier
                .padding(start = 24.dp, top = MENU_TOP_DP.dp)
                .width(300.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (app != null && onAppInfo != null) {
                V2MenuItemPill(
                    label = stringResource(R.string.home_drag_app_info),
                    leading = { V2Icon(V2Glyphs.Info, 20.dp, colors.text) },
                    onClick = onAppInfo,
                )
            }
            if (onRemove != null) {
                V2MenuItemPill(
                    label = stringResource(R.string.home_drag_remove),
                    leading = { V2Icon(V2Glyphs.CircleMinus, 20.dp, colors.text) },
                    onClick = onRemove,
                )
            }
            if (shortcuts.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                shortcuts.take(3).forEach { shortcut ->
                    V2MenuItemPill(
                        label = shortcut.label,
                        leading = { V2Icon(V2Glyphs.Send, 20.dp, colors.text) },
                        onClick = { onLaunchShortcut(shortcut) },
                    )
                }
            }
        }
        HomeLiftedTile(
            label = label,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 24.dp, top = LIFTED_TOP_DP.dp),
            icon = { tint ->
                if (app != null) {
                    AsyncIcon(
                        key = app.id to iconStyleKey,
                        size = 24.dp,
                        load = { sizePx -> icons.load(app, sizePx) },
                        cached = { sizePx -> icons.cached(app, sizePx) },
                        lastShown = { icons.lastShown(app) },
                        placeholder = { LiftedPlaceholder(tint) },
                    )
                } else {
                    V2Icon(V2Glyphs.Folder, 24.dp, tint)
                }
            },
        )
    }
}

@Composable
private fun LiftedPlaceholder(tint: Color) {
    Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
        V2Icon(V2Glyphs.Grid, 24.dp, tint)
    }
}
