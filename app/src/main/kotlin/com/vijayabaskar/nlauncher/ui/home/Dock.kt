package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.vijayabaskar.nlauncher.theme.LauncherTheme

/**
 * The dock: one row of `columns` slots on a `backgroundSecondary` plate in `shapes.panel`, with
 * the same tile cells as the pages. Its plate spans the grid width so dock slots line up with
 * page cells; [onPlateBounds] reports the plate's window position for the drag rules.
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
) {
    val colors = LauncherTheme.colors
    val currentOnTap by rememberUpdatedState(onTap)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = HomeMetrics.padH),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(metrics.dockHeight.dp)
                .clip(LauncherTheme.shapes.panel)
                .background(colors.backgroundSecondary)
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
            for (tile in tiles) {
                if (tile.x !in 0 until columns) continue
                val view = homeTileView(tile, apps, hiddenApps) ?: continue
                key(view.key) {
                    Box(
                        modifier = Modifier
                            .offset(x = (tile.x * (metrics.cellWidth + metrics.gap)).dp)
                            .width(metrics.cellWidth.dp)
                            .height(metrics.dockHeight.dp),
                    ) {
                        HomeTileCell(
                            view = view,
                            icons = icons,
                            iconStyleKey = iconStyleKey,
                            badgeCount = badgeCount,
                            iconSize = metrics.iconSize.dp,
                            showLabels = showLabels,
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
