package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.homegrid.HomeCellMetrics
import com.vijayabaskar.nlauncher.homegrid.HomeItemKey
import com.vijayabaskar.nlauncher.theme.HomeMetrics
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.ui.MinTouchTarget
import com.vijayabaskar.nlauncher.ui.ResultAction
import com.vijayabaskar.nlauncher.ui.SeparatorThickness
import kotlin.math.roundToInt

private const val DRAG_PICKUP_SCALE = 1.1f

/** What the drag overlay draws: the item's identity, its label and its cached icon if it has one. */
internal data class DragReplica(
    val key: HomeItemKey,
    val label: String,
    val bitmap: ImageBitmap?,
)

/**
 * One drag on Home, shared by tile long presses and widget wrapper intercepts. The position and
 * hover target are snapshot state read only where they draw (the replica's graphicsLayer and the
 * small overlays), so moving a drag never recomposes the page. Drop geometry is plain data,
 * written when views are positioned and in the same window coordinates as [position].
 */
@Stable
internal class HomeDragState {
    var isDragging by mutableStateOf(false)
        private set

    var replica by mutableStateOf<DragReplica?>(null)
        private set

    /** Finger position in window pixels; read only inside the replica's graphicsLayer lambda. */
    var position by mutableStateOf(Offset.Zero)
        private set

    var hover by mutableStateOf<DropTarget>(DropTarget.None)
        private set

    /** The drop bar's Uninstall entry when the dragged app offers one, else null. */
    var barUninstall by mutableStateOf<ResultAction?>(null)

    var dropLayout: DropLayout = DropLayout()

    var overlayOriginInWindow: Offset = Offset.Zero

    private var barHits: Map<DragBarAction, BarHit> = emptyMap()

    fun start(replica: DragReplica, windowPosition: Offset, page: Int) {
        isDragging = true
        this.replica = replica
        position = windowPosition
        barUninstall = null
        barHits = emptyMap()
        dropLayout = dropLayout.copy(page = page, barHits = emptyList())
        hover = DropRules.targetAt(windowPosition.x, windowPosition.y, dropLayout)
    }

    fun move(windowPosition: Offset) {
        if (!isDragging) return
        position = windowPosition
        val next = DropRules.targetAt(windowPosition.x, windowPosition.y, dropLayout)
        if (next != hover) hover = next
    }

    fun finishDrop(onDrop: (DragReplica, DropTarget) -> Unit) {
        if (!isDragging) return
        val dropped = replica
        val target = DropRules.targetAt(position.x, position.y, dropLayout)
        reset()
        if (dropped != null) onDrop(dropped, target)
    }

    fun cancel() {
        if (isDragging) reset()
    }

    fun updatePagePosition(left: Float, top: Float) {
        dropLayout = dropLayout.copy(pageLeft = left, pageTop = top)
    }

    fun updatePageMetrics(
        cellWidth: Float,
        cellHeight: Float,
        gap: Float,
        columns: Int,
        rows: Int,
        headerRows: Int,
    ) {
        dropLayout = dropLayout.copy(
            cellWidth = cellWidth,
            cellHeight = cellHeight,
            gap = gap,
            columns = columns,
            rows = rows,
            headerRows = headerRows,
        )
    }

    fun updateDock(left: Float, top: Float, cellPitch: Float, slots: Int) {
        dropLayout = dropLayout.copy(
            dockLeft = left,
            dockTop = top,
            dockCellPitch = cellPitch,
            dockSlots = slots,
        )
    }

    fun updateBarHit(action: DragBarAction, hit: BarHit) {
        barHits = barHits + (action to hit)
        dropLayout = dropLayout.copy(barHits = barHits.values.toList())
    }

    private fun reset() {
        isDragging = false
        replica = null
        hover = DropTarget.None
        barUninstall = null
        barHits = emptyMap()
        dropLayout = dropLayout.copy(barHits = emptyList())
    }
}

/** Drawn above the pager: the hover cell, the dragged replica and the drop bar. */
@Composable
internal fun HomeDragOverlay(
    state: HomeDragState,
    metrics: HomeCellMetrics,
    showLabels: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coordinates -> state.overlayOriginInWindow = coordinates.positionInWindow() },
    ) {
        if (state.isDragging) {
            DropTargetHighlight(state = state, metrics = metrics)
            DragReplicaLayer(state = state, metrics = metrics, showLabels = showLabels)
            DropBar(state = state)
        }
    }
}

@Composable
private fun DragReplicaLayer(state: HomeDragState, metrics: HomeCellMetrics, showLabels: Boolean) {
    val replica = state.replica ?: return
    val density = LocalDensity.current
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val labelStyle = typography.iconLabel.copy(
        shadow = colors.iconLabelShadow.toShadow(density),
    )
    val width = metrics.cellWidth.dp
    val height = (metrics.iconSize + metrics.labelBlock).dp
    val widthPx = with(density) { width.toPx() }
    val heightPx = with(density) { height.toPx() }

    Column(
        modifier = Modifier
            .graphicsLayer {
                val origin = state.overlayOriginInWindow
                translationX = state.position.x - origin.x - widthPx / 2f
                translationY = state.position.y - origin.y - heightPx / 2f
                scaleX = DRAG_PICKUP_SCALE
                scaleY = DRAG_PICKUP_SCALE
            }
            .width(width)
            .height(height),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        val iconSize = metrics.iconSize.dp
        if (replica.bitmap != null) {
            Image(bitmap = replica.bitmap, contentDescription = null, modifier = Modifier.size(iconSize))
        } else {
            Box(
                modifier = Modifier
                    .size(iconSize)
                    .clip(LauncherTheme.shapes.chip)
                    .background(colors.selection),
            )
        }
        if (showLabels) {
            Spacer(modifier = Modifier.height(HomeMetrics.labelGap))
            Text(
                text = replica.label,
                style = labelStyle,
                color = colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(width),
            )
        }
    }
}

@Composable
private fun DropBar(state: HomeDragState) {
    val replica = state.replica ?: return
    val hover = state.hover
    val uninstall = state.barUninstall
    val colors = LauncherTheme.colors
    val entries = buildList {
        add(DragBarAction.Remove to stringResource(R.string.home_drag_remove))
        if (replica.key is HomeItemKey.App) {
            add(DragBarAction.AppInfo to stringResource(R.string.home_drag_app_info))
            when (uninstall) {
                ResultAction.Uninstall -> add(DragBarAction.Uninstall to stringResource(R.string.home_drag_uninstall))
                ResultAction.UninstallUpdates ->
                    add(DragBarAction.Uninstall to stringResource(R.string.home_drag_uninstall_updates))
                else -> Unit
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Row(
            modifier = Modifier
                .padding(HomeMetrics.gap)
                .clip(LauncherTheme.shapes.panel)
                .background(colors.backgroundSecondary),
            horizontalArrangement = Arrangement.spacedBy(HomeMetrics.labelGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            entries.forEach { (action, label) ->
                val isHovered = (hover as? DropTarget.Bar)?.action == action
                Box(
                    modifier = Modifier
                        .heightIn(min = MinTouchTarget)
                        .clip(LauncherTheme.shapes.chip)
                        .then(if (isHovered) Modifier.background(colors.accent) else Modifier)
                        .onGloballyPositioned { coordinates ->
                            val bounds = coordinates.boundsInWindow()
                            state.updateBarHit(
                                action,
                                BarHit(action, bounds.left, bounds.top, bounds.right, bounds.bottom),
                            )
                        }
                        .padding(horizontal = HomeMetrics.padH),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = LauncherTheme.typography.title,
                        color = if (isHovered) colors.onAccent else colors.text,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun DropTargetHighlight(state: HomeDragState, metrics: HomeCellMetrics) {
    val hover = state.hover
    val layout = state.dropLayout
    if (layout.cellWidth <= 0f || layout.cellHeight <= 0f) return
    val origin = state.overlayOriginInWindow
    val density = LocalDensity.current
    val colors = LauncherTheme.colors
    val bounds: Pair<Offset, Pair<Int, Int>> = when (val target = hover) {
        is DropTarget.Cell -> {
            if (target.page != layout.page) return
            val left = layout.pageLeft + target.x * (layout.cellWidth + layout.gap) - origin.x
            val top = layout.pageTop + target.y * (layout.cellHeight + layout.gap) - origin.y
            Offset(left, top) to (layout.cellWidth.roundToInt() to layout.cellHeight.roundToInt())
        }
        is DropTarget.Dock -> {
            val left = layout.dockLeft + target.slot * layout.dockCellPitch - origin.x
            val top = layout.dockTop - origin.y
            val height = with(density) { metrics.dockHeight.dp.toPx() }.roundToInt()
            Offset(left, top) to (layout.cellWidth.roundToInt() to height)
        }
        DropTarget.None, is DropTarget.Bar -> return
    }
    val (position, size) = bounds
    Box(
        modifier = Modifier
            .offset { IntOffset(position.x.roundToInt(), position.y.roundToInt()) }
            .size(
                width = with(density) { size.first.toDp() },
                height = with(density) { size.second.toDp() },
            )
            .border(SeparatorThickness, colors.accent, LauncherTheme.shapes.row),
    )
}
