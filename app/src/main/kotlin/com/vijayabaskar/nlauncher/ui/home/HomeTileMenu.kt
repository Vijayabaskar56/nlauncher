package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.apps.AppShortcut
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.theme.HomeMetrics
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.ui.AsyncIcon
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2MenuItemPill
import com.vijayabaskar.nlauncher.ui.components.V2Scrim
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled

/** Plain holder for the measured menu height; read only in the graphics-layer lambda. */
private class TileMenuHeightHolder {
    var px: Float = 0f
}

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
    anchor: Offset? = null,
    visible: Boolean = true,
    onHidden: () -> Unit = {},
    motion: PopMotion? = null,
) {
    val colors = LauncherTheme.colors
    val pop = motion ?: rememberPopMotion(initialOpen = false)
    val disabled = rememberAnimationsDisabled()
    val density = LocalDensity.current
    val menuHeight = remember { TileMenuHeightHolder() }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(visible, disabled) {
        if (visible) {
            if (disabled) pop.snapTo(1f) else pop.open()
        } else {
            if (disabled) pop.snapTo(0f) else pop.close()
            onHidden()
        }
    }
    LaunchedEffect(visible) {
        if (visible) runCatching { focusRequester.requestFocus() }
    }
    val leftPx = with(density) { HomeMetrics.menuStart.toPx() }
    val topPx = with(density) { HomeMetrics.menuTop.toPx() }
    val widthPx = with(density) { HomeMetrics.menuWidth.toPx() }
    Box(modifier = modifier.fillMaxSize()) {
        V2Scrim(
            modifier = Modifier.bleedIntoSystemBars(),
            onDismiss = onDismiss,
            alpha = { pop.fraction },
        )
        Column(
            modifier = Modifier
                .onSizeChanged { size -> menuHeight.px = size.height.toFloat() }
                .graphicsLayer {
                    val fraction = pop.fraction
                    alpha = popAlpha(fraction)
                    val scale = popScale(fraction)
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = popOrigin(anchor, leftPx, topPx, widthPx, menuHeight.px)
                }
                .padding(start = HomeMetrics.menuStart, top = HomeMetrics.menuTop)
                .width(HomeMetrics.menuWidth)
                .focusRequester(focusRequester)
                .focusable()
                .semantics {
                    paneTitle = label
                    isTraversalGroup = true
                },
            verticalArrangement = Arrangement.spacedBy(HomeMetrics.menuGap),
        ) {
            if (app != null && onAppInfo != null) {
                V2MenuItemPill(
                    label = stringResource(R.string.home_drag_app_info),
                    leading = { V2Icon(V2Glyphs.Info, HomeMetrics.menuGlyph, colors.text) },
                    onClick = onAppInfo,
                )
            }
            if (onRemove != null) {
                V2MenuItemPill(
                    label = stringResource(R.string.home_drag_remove),
                    leading = { V2Icon(V2Glyphs.CircleMinus, HomeMetrics.menuGlyph, colors.text) },
                    onClick = onRemove,
                )
            }
            if (shortcuts.isNotEmpty()) {
                Spacer(Modifier.height(HomeMetrics.menuSectionGap))
                shortcuts.take(3).forEach { shortcut ->
                    V2MenuItemPill(
                        label = shortcut.label,
                        leading = { V2Icon(V2Glyphs.Send, HomeMetrics.menuGlyph, colors.text) },
                        onClick = { onLaunchShortcut(shortcut) },
                    )
                }
            }
        }
        HomeLiftedTile(
            label = label,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = HomeMetrics.menuStart, top = HomeMetrics.liftedTop)
                .graphicsLayer {
                    val fraction = pop.fraction
                    alpha = popAlpha(fraction)
                    val scale = popScale(fraction)
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(0.5f, 0.5f)
                },
            icon = { tint ->
                if (app != null) {
                    AsyncIcon(
                        key = app.id to iconStyleKey,
                        size = HomeMetrics.liftedIcon,
                        load = { sizePx -> icons.load(app, sizePx) },
                        cached = { sizePx -> icons.cached(app, sizePx) },
                        lastShown = { icons.lastShown(app) },
                        placeholder = { LiftedPlaceholder(tint) },
                    )
                } else {
                    V2Icon(V2Glyphs.Folder, HomeMetrics.liftedIcon, tint)
                }
            },
        )
    }
}

@Composable
private fun LiftedPlaceholder(tint: Color) {
    Box(Modifier.size(HomeMetrics.liftedIcon), contentAlignment = Alignment.Center) {
        V2Icon(V2Glyphs.Grid, HomeMetrics.liftedIcon, tint)
    }
}
