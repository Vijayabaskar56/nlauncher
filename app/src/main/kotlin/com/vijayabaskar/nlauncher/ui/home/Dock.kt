package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.homegrid.HomeCellMetrics
import com.vijayabaskar.nlauncher.settings.HomeFolder
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.theme.HomeMetrics
import com.vijayabaskar.nlauncher.theme.LauncherMotion

/** The dock slot the design draws labelled app circles in, wide enough for a 64 dp circle. */
internal val DockSlotWidth = 72.dp

/**
 * The dock: one row of `columns` slots spread across the grid width, with the same tile cells as
 * the pages, drawn straight on the wallpaper with no plate behind it. Dock labels are always
 * shown, per the v2 home design. [onDockBounds] reports the row's window position for drag rules.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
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
    sharedTransition: SharedTransitionScope? = null,
    sharedVisibilityScope: AnimatedVisibilityScope? = null,
    folderMotionMs: Int = LauncherMotion.folderOpenMs,
    dockHeightDp: Float = metrics.dockHeight,
) {
    val currentOnTap by rememberUpdatedState(onTap)
    val iconSize = metrics.iconSize.dp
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
            val slotWidth = if (columns <= 4) DockSlotWidth else (maxWidth / columns) - 4.dp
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
                            val view = homeTileView(tile, apps, hiddenApps)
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
                                        sharedTransition = sharedTransition,
                                        sharedVisibilityScope = sharedVisibilityScope,
                                        folderMotionMs = folderMotionMs,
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
