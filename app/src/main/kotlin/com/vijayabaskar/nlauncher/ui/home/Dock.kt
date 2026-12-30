package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.homegrid.HomeCellMetrics
import com.vijayabaskar.nlauncher.homegrid.HomeItemKey
import com.vijayabaskar.nlauncher.settings.HomeFolder
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.theme.HomeMetrics

/** How wide one of the dock's [columns] slots is; the drop rules measure the dock with it too. */
internal fun dockSlotWidth(rowWidth: Dp, columns: Int): Dp =
    if (columns <= 4) HomeMetrics.dockSlotWidth else rowWidth / columns - HomeMetrics.dockSlotInset

/**
 * The dock: one row of `columns` slots spread across the grid width, with the same tile cells as
 * the pages, drawn straight on the wallpaper with no plate behind it. Dock labels are always
 * shown, per the v2 home design. [onDockBounds] reports the row's window position for drag rules.
 */
@Composable
internal fun Dock(
    tiles: List<HomeTile>,
    apps: Map<String, InstalledApp>?,
    hiddenApps: Set<String>,
    icons: HomeIcons,
    iconStyleKey: Any,
    badgeCount: (InstalledApp) -> Int,
    metrics: HomeCellMetrics,
    showLabels: Boolean,
    columns: Int,
    gestureHandlers: HomeTileGestureHandlers,
    onDockBounds: (Offset) -> Unit,
    onTap: (() -> Unit)? = null,
    onLaunch: (InstalledApp) -> Unit,
    onOpenFolder: (HomeFolder) -> Unit,
    modifier: Modifier = Modifier,
    dockHeightDp: Float = metrics.dockHeight,
    editing: Boolean = false,
    selectedKey: HomeItemKey? = null,
    onSelectTile: (HomeItemKey) -> Unit = {},
    onRemoveTile: (HomeItemKey) -> Unit = {},
    onTileBounds: (HomeItemKey, Rect) -> Unit = { _, _ -> },
    onOpenFrom: (HomeItemKey, Rect) -> Unit = { _, _ -> },
    dragState: HomeDragState? = null,
    itemMotions: HomeItemMotions? = null,
    folderMotion: FolderMotion? = null,
) {
    val currentOnTap by rememberUpdatedState(onTap)
    val iconSize = metrics.iconSize.dp
    val pinnedShortcuts = LocalHomeShortcuts.current.byId
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = HomeMetrics.padH),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(dockHeightDp.dp)
                .onGloballyPositioned { coordinates -> onDockBounds(coordinates.positionInWindow()) }
                .then(
                    if (onTap != null) {
                        Modifier.pointerInput(Unit) {
                            detectTapGestures(onTap = { currentOnTap?.invoke() })
                        }
                    } else {
                        Modifier
                    },
                ),
        ) {
            val slotWidth = dockSlotWidth(maxWidth, columns)
            Row(
                modifier = Modifier.fillMaxWidth().height(dockHeightDp.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (slot in 0 until columns) {
                    val tile = tiles.firstOrNull { it.x == slot }
                    Box(
                        modifier = Modifier.width(slotWidth).height(dockHeightDp.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (tile != null && tile.x in 0 until columns) {
                            val view = homeTileView(tile, apps, hiddenApps, pinnedShortcuts)
                            if (view != null) {
                                key(view.key) {
                                    HomeTileCell(
                                        view = view,
                                        icons = icons,
                                        iconStyleKey = iconStyleKey,
                                        badgeCount = badgeCount,
                                        iconSize = iconSize,
                                        showLabels = true,
                                        onLaunch = onLaunch,
                                        onOpenFolder = onOpenFolder,
                                        gestureHandlers = gestureHandlers,
                                        editing = editing,
                                        selected = selectedKey == view.key,
                                        onSelect = { onSelectTile(view.key) },
                                        onRemove = { onRemoveTile(view.key) },
                                        onBounds = { rect -> onTileBounds(view.key, rect) },
                                        onOpenFrom = { rect -> onOpenFrom(view.key, rect) },
                                        onLaunchMemberFrom = { app, rect ->
                                            if (rect != null) onOpenFrom(HomeItemKey.App(app.id), rect)
                                            onLaunch(app)
                                        },
                                        dragState = dragState,
                                        folderMotion = folderMotion,
                                        modifier = Modifier.itemMotion(itemMotions, view.key),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
