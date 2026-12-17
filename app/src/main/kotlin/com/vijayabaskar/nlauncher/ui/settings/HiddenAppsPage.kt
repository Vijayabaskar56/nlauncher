package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.ui.AsyncIcon
import com.vijayabaskar.nlauncher.ui.MinTouchTarget
import com.vijayabaskar.nlauncher.ui.selectionIndication

/**
 * The apps the user hid, and how settings draws and unhides them. The activity builds it, the way
 * it hands the customise sheet its icon loaders, so settings needs no view model of its own.
 */
@Immutable
class HiddenApps(
    /** Hidden apps that are still installed, in list order. A hidden app since removed is left out. */
    val apps: List<InstalledApp>,
    val loadIcon: suspend (InstalledApp, sizePx: Int) -> ImageBitmap?,
    val cachedIcon: (InstalledApp, sizePx: Int) -> ImageBitmap?,
    val onUnhide: (InstalledApp) -> Unit,
) {
    companion object {
        /** For screens with nothing hidden to show, such as previews. */
        val None = HiddenApps(apps = emptyList(), loadIcon = { _, _ -> null }, cachedIcon = { _, _ -> null }, onUnhide = {})
    }
}

/** Lists the hidden apps, each with an Unhide button, or says that none are hidden. */
@Composable
internal fun HiddenAppsPage(hiddenApps: HiddenApps, modifier: Modifier = Modifier) {
    val iconSize = LauncherTheme.metrics.rowIconSize
    HiddenAppsList(
        items = hiddenApps.apps,
        key = { app -> app.id },
        label = { app -> app.label },
        icon = { app ->
            AsyncIcon(
                key = app.id,
                size = iconSize,
                load = { sizePx -> hiddenApps.loadIcon(app, sizePx) },
                cached = { sizePx -> hiddenApps.cachedIcon(app, sizePx) },
            )
        },
        onUnhide = hiddenApps.onUnhide,
        modifier = modifier,
    )
}

/**
 * The page's list, generic over the item so previews can draw it with plain labels: an
 * [InstalledApp] needs a device profile to build.
 */
@Composable
internal fun <T> HiddenAppsList(
    items: List<T>,
    key: (T) -> Any,
    label: (T) -> String,
    icon: @Composable (T) -> Unit,
    onUnhide: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val metrics = LauncherTheme.metrics
    if (items.isEmpty()) {
        Box(modifier = modifier.fillMaxWidth().padding(horizontal = metrics.screenEdgePadding, vertical = SectionSpacing)) {
            Text(
                text = stringResource(R.string.hidden_apps_empty),
                style = LauncherTheme.typography.body,
                color = LauncherTheme.colors.textSecondary,
            )
        }
        return
    }
    // Lazy, so a phone with many hidden apps loads only the icons on screen. Each row clips its own
    // part of the card, since a lazy list cannot wrap its rows in one clipped column.
    LazyColumn(modifier = modifier.fillMaxWidth()) {
        item { Spacer(modifier = Modifier.height(metrics.sectionHeaderHeight)) }
        itemsIndexed(items, key = { _, item -> key(item) }) { index, item ->
            val isFirst = index == 0
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = metrics.screenEdgePadding)
                    .clip(LauncherTheme.shapes.panel.cardPart(isFirst = isFirst, isLast = index == items.lastIndex))
                    .background(LauncherTheme.colors.backgroundSecondary),
            ) {
                if (!isFirst) SettingsDivider()
                HiddenAppRow(label = label(item), icon = { icon(item) }, onUnhide = { onUnhide(item) })
            }
        }
        item { Spacer(modifier = Modifier.height(SectionSpacing)) }
    }
}

private val ZeroCorner = CornerSize(0)

/** The corners a row of a card keeps: the top ones on the first row, the bottom ones on the last. */
private fun CornerBasedShape.cardPart(isFirst: Boolean, isLast: Boolean): CornerBasedShape =
    copy(
        topStart = if (isFirst) topStart else ZeroCorner,
        topEnd = if (isFirst) topEnd else ZeroCorner,
        bottomStart = if (isLast) bottomStart else ZeroCorner,
        bottomEnd = if (isLast) bottomEnd else ZeroCorner,
    )

@Composable
private fun HiddenAppRow(label: String, icon: @Composable () -> Unit, onUnhide: () -> Unit) {
    val metrics = LauncherTheme.metrics
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = SettingsRowMinHeight)
            .padding(horizontal = metrics.rowHorizontalPadding, vertical = RowVerticalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon()
        Spacer(modifier = Modifier.width(metrics.rowIconGap))
        Text(
            text = label,
            style = LauncherTheme.typography.title,
            color = LauncherTheme.colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(metrics.rowIconGap))
        UnhideButton(appLabel = label, onClick = onUnhide)
    }
}

@Composable
private fun UnhideButton(appLabel: String, onClick: () -> Unit) {
    val spokenLabel = stringResource(R.string.hidden_apps_unhide_app, appLabel)
    Box(
        modifier = Modifier
            .heightIn(min = MinTouchTarget)
            .clip(LauncherTheme.shapes.field)
            .clickable(
                interactionSource = null,
                indication = selectionIndication(),
                role = Role.Button,
                onClick = onClick,
            )
            // "Unhide" alone would not say which app, since the name is a separate node.
            .semantics { contentDescription = spokenLabel }
            .padding(horizontal = LauncherTheme.metrics.rowHorizontalPadding),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.hidden_apps_unhide),
            style = LauncherTheme.typography.title,
            color = LauncherTheme.colors.text,
            maxLines = 1,
        )
    }
}
