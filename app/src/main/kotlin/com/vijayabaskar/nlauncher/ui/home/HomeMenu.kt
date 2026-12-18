package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.theme.HomeMetrics
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2MenuItemPill

/**
 * The menu a long press on empty home space opens: add a widget, add a page, remove an empty
 * page, enter edit mode or open settings. Back, a tap on the scrim or picking an item closes it.
 */
@Composable
internal fun HomeMenu(
    page: Int,
    pageCount: Int,
    canRemovePage: Boolean,
    onAddWidget: () -> Unit,
    onAddPage: () -> Unit,
    onRemoveEmptyPage: () -> Unit,
    onOpenSettings: () -> Unit,
    onEditHome: () -> Unit = {},
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    anchor: Offset? = null,
    visible: Boolean = true,
    onHidden: () -> Unit = {},
    motion: PopMotion? = null,
) {
    val colors = LauncherTheme.colors
    val title = stringResource(R.string.home_menu_title)
    val pop = motion ?: rememberPopMotion(initialOpen = false)
    val density = androidx.compose.ui.platform.LocalDensity.current
    var menuHeightPx by remember { mutableStateOf(0f) }
    LaunchedEffect(visible) {
        if (visible) {
            pop.open()
        } else {
            pop.close()
            onHidden()
        }
    }
    val leftPx = with(density) { HomeMetrics.menuStart.toPx() }
    val topPx = with(density) { HomeMetrics.menuTop.toPx() }
    val widthPx = with(density) { HomeMetrics.menuWidth.toPx() }
    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = pop.fraction }
                .bleedIntoSystemBars()
                .background(colors.scrimGlass)
                .clickable(interactionSource = null, indication = null, onClick = onDismiss),
        )
        Column(
            modifier = Modifier
                .onSizeChanged { size -> menuHeightPx = size.height.toFloat() }
                .graphicsLayer {
                    val fraction = pop.fraction
                    alpha = popAlpha(fraction)
                    val scale = popScale(fraction)
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = popOrigin(anchor, leftPx, topPx, widthPx, menuHeightPx)
                }
                .padding(start = HomeMetrics.menuStart, top = HomeMetrics.menuTop)
                .widthIn(max = HomeMetrics.menuWidth)
                .semantics { paneTitle = title },
            verticalArrangement = Arrangement.spacedBy(HomeMetrics.menuGap),
        ) {
            HomeMenuItem(
                label = stringResource(R.string.widgets_add),
                icon = V2Glyphs.Plus,
                onClick = onAddWidget,
            )
            if (pageCount < HomeSettings.MAX_PAGES) {
                HomeMenuItem(
                    label = stringResource(R.string.home_add_page),
                    icon = V2Glyphs.Plus,
                    onClick = onAddPage,
                )
            }
            if (canRemovePage && page != 0) {
                HomeMenuItem(
                    label = stringResource(R.string.home_remove_empty_page),
                    icon = V2Glyphs.Remove,
                    onClick = onRemoveEmptyPage,
                )
            }
            HomeMenuItem(
                label = stringResource(R.string.home_edit_menu),
                icon = V2Glyphs.Edit,
                onClick = onEditHome,
            )
            HomeMenuItem(
                label = stringResource(R.string.launcher_settings),
                icon = V2Glyphs.Settings,
                onClick = onOpenSettings,
            )
        }
    }
}

@Composable
private fun HomeMenuItem(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    val colors = LauncherTheme.colors
    V2MenuItemPill(
        label = label,
        leading = { V2Icon(icon, HomeMetrics.menuGlyph, colors.text) },
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
    )
}
