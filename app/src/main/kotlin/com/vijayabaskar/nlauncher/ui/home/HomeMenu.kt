package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.theme.HomeMetrics
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.glass
import com.vijayabaskar.nlauncher.ui.selectionIndication

internal const val HOME_SCRIM_ALPHA = 0.5f

/**
 * The menu a long press on empty home space opens: add a widget, add a page, remove an empty
 * page or open settings. Back, a tap on the scrim or picking an item closes it.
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
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LauncherTheme.colors
    val title = stringResource(R.string.home_menu_title)

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background.copy(alpha = HOME_SCRIM_ALPHA))
                .clickable(interactionSource = null, indication = null, onClick = onDismiss),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = HomeMetrics.padH)
                .clip(LauncherTheme.shapes.panel)
                .glass(LauncherTheme.shapes.panel, solid = true)
                .semantics { paneTitle = title }
                .padding(vertical = HomeMetrics.gap),
        ) {
            HomeMenuItem(label = stringResource(R.string.widgets_add), onClick = onAddWidget)
            if (pageCount < HomeSettings.MAX_PAGES) {
                HomeMenuItem(label = stringResource(R.string.home_add_page), onClick = onAddPage)
            }
            if (canRemovePage && page != 0) {
                HomeMenuItem(label = stringResource(R.string.home_remove_empty_page), onClick = onRemoveEmptyPage)
            }
            HomeMenuItem(label = stringResource(R.string.launcher_settings), onClick = onOpenSettings)
        }
    }
}

@Composable
private fun HomeMenuItem(label: String, onClick: () -> Unit) {
    val colors = LauncherTheme.colors
    val metrics = LauncherTheme.metrics
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(metrics.rowHeight)
            .clickable(
                interactionSource = null,
                indication = selectionIndication(),
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = HomeMetrics.padH),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = label,
            style = LauncherTheme.typography.title,
            color = colors.text,
            maxLines = 1,
        )
    }
}
