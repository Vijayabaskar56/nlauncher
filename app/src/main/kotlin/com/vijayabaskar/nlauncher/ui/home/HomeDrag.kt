package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.AnimationVector2D
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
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
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.glass
import com.vijayabaskar.nlauncher.ui.ResultAction
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2AppCircle
import com.vijayabaskar.nlauncher.ui.components.V2AppCircleSurface
import com.vijayabaskar.nlauncher.ui.components.V2FolderSize
import com.vijayabaskar.nlauncher.ui.components.V2FolderTile
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2LiftState
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled
import com.vijayabaskar.nlauncher.ui.components.rememberV2LiftState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** What the drag overlay draws: the item's identity, its label and its cached icon if it has one. */
internal data class DragReplica(
    val key: HomeItemKey,
    val label: String,
    val bitmap: ImageBitmap?,
    val spanX: Int = 1,
    val spanY: Int = 1,
    /** The open folder a member was dragged out of; null for items already on Home. */
    val fromFolderId: String? = null,
)

/**
 * One drag on Home, shared by tile long presses and widget wrapper intercepts. The live finger
 * position and the settle/vanish animatables are read only in the replica's layout (offset) and
 * draw (graphicsLayer) lambdas, so moving or settling a drag never recomposes the page. Drop
 * geometry is plain data, written when views are positioned and in the same window coordinates as
 * [position].
 */
@Stable
internal class HomeDragState {
    // Home is not mutated until a drop commits, so a cancel only has to restore the UI to idle;
    // the lifecycle still ignores a second pickup and makes the drop commit at most once.
    private val lifecycle = DragLifecycle(Unit)
    private val dragPointer = Any()

    var isDragging by mutableStateOf(false)
        private set

    /** A widget's long press armed and has not moved or lifted yet. */
    private var widgetHeld by mutableStateOf(false)

    /** True while an item is lifted by a long press or dragged: the finger belongs to it. */
    val isHeld: Boolean get() = widgetHeld || isDragging

    fun holdWidget(held: Boolean) {
        widgetHeld = held
    }

    var replica by mutableStateOf<DragReplica?>(null)
        private set

    /** The folder a dragged member came from, while that drag is active; null for other drags. */
    var folderDragId by mutableStateOf<String?>(null)
        private set

    /** Finger position in window pixels; read only inside the replica's offset/transform lambdas. */
    var position by mutableStateOf(Offset.Zero)
        private set

    var hover by mutableStateOf<DropTarget>(DropTarget.None)
        private set

    /**
     * A tile whose cell the drag currently hovers and which should slide over to the drag's
     * source cell to make room. Only changes when the hovered target changes.
     */
    var displacedKey by mutableStateOf<HomeItemKey?>(null)
        private set

    /** The source cell of the dragged item, on [sourcePage]; null for a folder member. */
    var sourceCell: GridCell? = null
        private set
    var sourcePage: Int = 0
        private set

    /** Looks up the tile living at a cell, assigned by the page so hover rules stay in the state. */
    var tileAt: ((page: Int, x: Int, y: Int) -> HomeItemKey?)? = null

    /** True while the replica springs from where it was let go into a cell. */
    var settling by mutableStateOf(false)
        private set

    /** True while the replica shrinks and fades into the remove target. */
    var vanishing by mutableStateOf(false)
        private set

    private var settleHolder: Animatable<Offset, AnimationVector2D>? = null
    private var settleTarget = Offset.Zero
    private var settleJob: Job? = null
    private var vanishHolder: Animatable<Float, AnimationVector1D>? = null
    private var vanishTarget = Offset.Zero
    private var vanishJob: Job? = null

    /** The drop bar's Uninstall entry when the dragged app offers one, else null. */
    var barUninstall by mutableStateOf<ResultAction?>(null)

    var dropLayout: DropLayout = DropLayout()
        private set

    /** True once the finger moved past touch slop during the current drag. */
    var moved by mutableStateOf(false)
        private set
    private var startPosition = Offset.Zero
    private var moveSlopPx = 8f

    var overlayOriginInWindow: Offset = Offset.Zero

    private var barHits: Map<DragBarAction, BarHit> = emptyMap()
    private var lastRemoveHit: BarHit? = null
    private var surfaceWidthPx = 0f
    private var edgeBandWidthPx = 0f
    private var edgeRearmPx = 0f
    private var edgeFlipRules: EdgeFlipRules? = null
    private var grabOffset = GridCell(0, 0)

    fun start(
        replica: DragReplica,
        windowPosition: Offset,
        page: Int,
        fromFolderId: String? = null,
        grabOffset: GridCell = GridCell(0, 0),
        sourceCell: GridCell? = null,
        slopPx: Float = 8f,
    ): Boolean {
        if (!lifecycle.onDown(dragPointer)) return false
        // Re-grabbing the same item while it is still settling continues from where the settle
        // currently is, instead of jumping back to the finger or to the cell.
        val continuing = settling && settleHolder != null && this.replica?.key == replica.key
        val continuedPosition = if (continuing) settleHolder?.value else null
        cancelSettle()
        cancelVanish()
        isDragging = true
        moved = false
        startPosition = windowPosition
        moveSlopPx = slopPx
        this.replica = replica
        this.grabOffset = grabOffset
        folderDragId = fromFolderId
        this.sourceCell = if (fromFolderId == null) sourceCell else null
        this.sourcePage = page
        position = continuedPosition ?: windowPosition
        barUninstall = null
        barHits = emptyMap()
        edgeFlipRules?.onEnd()
        dropLayout = dropLayout.copy(page = page, barHits = emptyList())
        hover = dropTargetAt(windowPosition.x, windowPosition.y, dropLayout, grabOffset)
        refreshDisplaced()
        return true
    }

    /** Moves the drag; returns the edge flip the dwell asked for, if any. */
    fun move(windowPosition: Offset, pageCount: Int, hasPendingPage: Boolean, nowMs: Long): EdgeFlip? {
        if (!lifecycle.isDragging) return null
        position = windowPosition
        if (!moved && (windowPosition - startPosition).getDistance() > moveSlopPx) moved = true
        val next = dropTargetAt(windowPosition.x, windowPosition.y, dropLayout, grabOffset)
        if (next != hover) {
            hover = next
            refreshDisplaced()
        }
        return edgeFlipRules?.onDrag(windowPosition.x, dropLayout.page, pageCount, hasPendingPage, nowMs)
    }

    /** Re-checks the edge bands while the finger dwells still; pointer moves alone cannot expire the dwell. */
    fun pollEdgeFlip(pageCount: Int, hasPendingPage: Boolean, nowMs: Long): EdgeFlip? {
        if (!lifecycle.isDragging) return null
        return edgeFlipRules?.onDrag(position.x, dropLayout.page, pageCount, hasPendingPage, nowMs)
    }

    fun finishDrop(onDrop: (DragReplica, DropTarget) -> Unit) {
        lifecycle.onDrop(dragPointer) {
            val dropped = replica
            val target = dropTargetAt(position.x, position.y, dropLayout, grabOffset)
            clearDragFields()
            if (dropped != null) onDrop(dropped, target)
            if (!settling && !vanishing) replica = null
        }
    }

    private fun clearDragFields() {
        isDragging = false
        moved = false
        folderDragId = null
        hover = DropTarget.None
        displacedKey = null
        barUninstall = null
        barHits = emptyMap()
        grabOffset = GridCell(0, 0)
        edgeFlipRules?.onEnd()
        dropLayout = dropLayout.copy(barHits = emptyList())
    }

    /**
     * Cancels a live drag from Back or pointer-cancel but leaves the replica where the finger
     * left it, so the caller can settle it back into its cell instead of teleporting it.
     */
    fun cancel() {
        if (!lifecycle.onCancel(dragPointer)) return
        clearDragFields()
    }

    /** Drops any drag, settle or vanish at once, for a Home press reset. */
    fun reset() {
        widgetHeld = false
        lifecycle.onCancel(dragPointer)
        cancelSettle()
        cancelVanish()
        clearDragFields()
        replica = null
        position = Offset.Zero
    }

    /** Starts the spring from the release point into [target], in window coordinates. */
    fun beginSettle(target: Offset, scope: CoroutineScope, animationsDisabled: Boolean = false) {
        if (replica == null || isDragging) return
        if (animationsDisabled) {
            position = target
            cancelSettle()
            cancelVanish()
            settleHolder = null
            vanishHolder = null
            replica = null
            return
        }
        settleTarget = target
        settleHolder = Animatable(position, Offset.VectorConverter)
        settling = true
        settleJob?.cancel()
        settleJob = scope.launch {
            val holder = settleHolder ?: return@launch
            holder.animateTo(
                settleTarget,
                spring(dampingRatio = V2Motion.dragSettleDamping, stiffness = Spring.StiffnessMedium),
            )
            if (settleHolder === holder) {
                settleHolder = null
                settling = false
                settleJob = null
                if (!vanishing) replica = null
            }
        }
    }

    /** Starts the shrink-and-fade into the remove target at [target], in window coordinates. */
    fun beginVanish(target: Offset, scope: CoroutineScope, animationsDisabled: Boolean = false) {
        if (replica == null || isDragging) return
        if (animationsDisabled) {
            replica = null
            return
        }
        vanishTarget = target
        vanishHolder = Animatable(0f)
        vanishing = true
        vanishJob?.cancel()
        vanishJob = scope.launch {
            val holder = vanishHolder ?: return@launch
            holder.animateTo(1f, tween(durationMillis = V2Motion.menuExitMs, easing = V2Motion.menuEasing))
            if (vanishHolder === holder) {
                vanishHolder = null
                vanishing = false
                vanishJob = null
                if (!settling) replica = null
            }
        }
    }

    private fun cancelSettle() {
        settleJob?.cancel()
        settleJob = null
        settleHolder = null
        settling = false
    }

    private fun cancelVanish() {
        vanishJob?.cancel()
        vanishJob = null
        vanishHolder = null
        vanishing = false
    }

    /** Where the replica is drawn right now, in window coordinates; for layout and tests. */
    val replicaCenter: Offset
        get() = when {
            settling -> settleHolder?.value ?: position
            vanishing -> position
            else -> position
        }

    /** The current shrink-and-fade progress of a remove drop, 0f..1f. */
    val vanishFraction: Float
        get() = vanishHolder?.value ?: 0f

    /** The remove target's center in window coordinates, when it has been measured. */
    val removeTargetCenter: Offset?
        get() = (barHits[DragBarAction.Remove] ?: lastRemoveHit)?.let { hit ->
            Offset((hit.left + hit.right) / 2f, (hit.top + hit.bottom) / 2f)
        }

    /** Switches the page the drag is over, after an edge flip moved the pager. */
    fun setPage(page: Int) {
        dropLayout = dropLayout.copy(page = page)
    }

    val page: Int get() = dropLayout.page

    /** The flip animation finished or was cancelled, so the edge bands can arm again. */
    fun edgeFlipEnded() {
        edgeFlipRules?.onFlipEnded()
    }

    /** Keeps the edge bands measured against the surface the drag position lives in. */
    fun updateSurfaceWidth(widthPx: Float, bandWidthPx: Float, rearmDistancePx: Float) {
        if (widthPx <= 0f) return
        val unchanged = edgeFlipRules != null &&
            widthPx == surfaceWidthPx &&
            bandWidthPx == edgeBandWidthPx &&
            rearmDistancePx == edgeRearmPx
        if (unchanged) return
        surfaceWidthPx = widthPx
        edgeBandWidthPx = bandWidthPx
        edgeRearmPx = rearmDistancePx
        edgeFlipRules = EdgeFlipRules(
            bandWidth = bandWidthPx,
            dwellMs = V2Motion.pageFlipDwellMs.toLong(),
            rearmDistance = rearmDistancePx,
            width = widthPx,
        )
    }

    private var pageFrame = PageFrame()
    private var pageCells = PageCells()
    private var pageScale = 1f

    /** The page area's unscaled window bounds and the grid's side inset, in pixels. */
    fun updatePageFrame(left: Float, top: Float, width: Float, height: Float, padH: Float) {
        val next = PageFrame(left, top, width, height, padH)
        if (next == pageFrame) return
        pageFrame = next
        rebuildPageLayout()
    }

    fun updatePageMetrics(
        cellWidth: Float,
        cellHeight: Float,
        gap: Float,
        columns: Int,
        rows: Int,
        headerRows: Int,
    ) {
        val next = PageCells(cellWidth, cellHeight, gap, columns, rows, headerRows)
        if (next == pageCells) return
        pageCells = next
        rebuildPageLayout()
    }

    /** The zoom edit mode applies to the page, about its centre; set when a drag starts. */
    fun setPageScale(scale: Float) {
        if (scale == pageScale) return
        pageScale = scale
        rebuildPageLayout()
    }

    private fun rebuildPageLayout() {
        val scaled = scaledPageGrid(pageFrame, pageCells, pageScale)
        dropLayout = dropLayout.copy(
            pageLeft = scaled.left,
            pageTop = scaled.top,
            cellWidth = scaled.cellWidth,
            cellHeight = scaled.cellHeight,
            gap = scaled.gap,
            columns = pageCells.columns,
            rows = pageCells.rows,
            headerRows = pageCells.headerRows,
        )
    }

    fun updateDock(left: Float, top: Float, cellPitch: Float, slots: Int, dockHeight: Float, slotWidth: Float = 0f) {
        dropLayout = dropLayout.copy(
            dockLeft = left,
            dockTop = top,
            dockCellPitch = cellPitch,
            dockSlots = slots,
            dockHeight = dockHeight,
            dockSlotWidth = slotWidth,
        )
    }

    fun updateBarHit(action: DragBarAction, hit: BarHit) {
        if (action == DragBarAction.Remove) lastRemoveHit = hit
        barHits = barHits + (action to hit)
        dropLayout = dropLayout.copy(barHits = barHits.values.toList())
    }

    private fun refreshDisplaced() {
        val cell = hover as? DropTarget.Cell
        val source = sourceCell
        val lookup = tileAt
        val next: HomeItemKey? = if (
            cell != null && source != null && lookup != null &&
            cell.page == sourcePage && !(cell.x == source.x && cell.y == source.y)
        ) {
            lookup(cell.page, cell.x, cell.y)
                ?.takeIf { key -> key != replica?.key && key !is HomeItemKey.Widget }
        } else {
            null
        }
        if (next != displacedKey) displacedKey = next
    }
}

/** Drawn above the pager: the hover cell, the dragged replica and the remove target. */
@Composable
internal fun HomeDragOverlay(
    state: HomeDragState,
    metrics: HomeCellMetrics,
    showLabels: Boolean,
    modifier: Modifier = Modifier,
) {
    val lift = rememberV2LiftState()
    val disabled = rememberAnimationsDisabled()
    val overlayActive = state.isDragging || state.settling || state.vanishing
    LaunchedEffect(lift, state.isDragging, disabled) {
        lift.animateLifted(state.isDragging, animationsDisabled = disabled)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coordinates -> state.overlayOriginInWindow = coordinates.positionInWindow() },
    ) {
        if (overlayActive) {
            if (state.isDragging) DropTargetHighlight(state = state)
            DragReplicaLayer(state = state, metrics = metrics, showLabels = showLabels, lift = lift)
        }
        // Kept composed outside the overlay gate so its slide-out can finish after a cancel/drop.
        DropBar(state = state)
    }
}

@Composable
private fun DragReplicaLayer(
    state: HomeDragState,
    metrics: HomeCellMetrics,
    showLabels: Boolean,
    lift: V2LiftState,
) {
    val replica = state.replica ?: return
    val density = LocalDensity.current
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val ink = LauncherTheme.homeInk
    val labelStyle = typography.iconLabel.copy(
        shadow = ink.shadow.toShadow(density),
    )
    val spanX = replica.spanX.coerceAtLeast(1)
    val spanY = replica.spanY.coerceAtLeast(1)
    val isWidget = replica.key is HomeItemKey.Widget
    val width = if (isWidget) metrics.widgetWidth(spanX).dp else metrics.cellWidth.dp
    val height = if (isWidget) metrics.widgetHeight(spanY).dp else (metrics.iconSize + metrics.labelBlock).dp
    val widthPx = with(density) { width.toPx() }
    val heightPx = with(density) { height.toPx() }
    val panelShape = LauncherTheme.shapes.widget

    Box(
        modifier = Modifier
            .offset {
                val center = state.replicaCenter
                val origin = state.overlayOriginInWindow
                IntOffset(
                    (center.x - origin.x - widthPx / 2f).roundToInt(),
                    (center.y - origin.y - heightPx / 2f).roundToInt(),
                )
            }
            .graphicsLayer {
                val liftScale = 1f + (HomeLiftScale - 1f) * lift.fraction
                val fraction = state.vanishFraction
                var scale = liftScale
                if (fraction > 0f) {
                    val target = state.removeTargetCenter
                    if (target != null) {
                        translationX = (target.x - state.position.x) * fraction
                        translationY = (target.y - state.position.y) * fraction
                    }
                    scale *= 1f - (1f - V2Motion.dragVanishScale) * fraction
                    alpha = 1f - fraction
                }
                scaleX = scale
                scaleY = scale
            }
            .testTag("home_drag_replica")
            .width(width)
            .height(height),
        contentAlignment = Alignment.Center,
    ) {
        if (isWidget) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .liftShadow(lift, panelShape)
                    .clip(panelShape)
                    .background(colors.tile),
                contentAlignment = Alignment.Center,
            ) {
                if (replica.bitmap != null) {
                    Image(
                        bitmap = replica.bitmap,
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(
                        text = replica.label,
                        style = typography.title,
                        color = colors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(HomeMetrics.labelGap),
                    )
                }
            }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Top,
                modifier = Modifier.fillMaxSize(),
            ) {
                // The same glass circle and glyph the tile draws at rest, so lifting it only
                // raises it: no bare icon at full circle size, no square box behind it.
                val iconSize = metrics.iconSize.dp
                val isFolder = replica.key is HomeItemKey.Folder
                val folderShape = homeFolderShape()
                Box(modifier = Modifier.liftShadow(lift, if (isFolder) folderShape else CircleShape)) {
                    when {
                        isFolder -> V2FolderTile(
                            apps = emptyList(),
                            size = V2FolderSize.OneByOne,
                            tileSize = iconSize,
                            shape = folderShape,
                        )
                        else -> V2AppCircle(
                            surface = V2AppCircleSurface.Glass,
                            size = iconSize,
                            iconSize = HomeMetrics.appGlyph,
                            icon = { _ ->
                                if (replica.bitmap != null) {
                                    Image(
                                        bitmap = replica.bitmap,
                                        contentDescription = null,
                                        modifier = Modifier.size(HomeMetrics.appGlyph),
                                    )
                                }
                            },
                        )
                    }
                }
                if (showLabels) {
                    Spacer(modifier = Modifier.height(HomeMetrics.labelGap))
                    Text(
                        text = replica.label,
                        style = labelStyle,
                        color = ink.ink2,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(width),
                    )
                }
            }
        }
    }
}

/** A soft shadow under [shape] that grows with the lift; drawn in the layer, never recomposed. */
private fun Modifier.liftShadow(lift: V2LiftState, shape: androidx.compose.ui.graphics.Shape): Modifier =
    graphicsLayer {
        shadowElevation = HomeLiftElevation.toPx() * lift.fraction
        this.shape = shape
        clip = false
    }

private class DropBarMemo {
    var key: HomeItemKey? = null
    var uninstall: ResultAction? = null
}

@Composable
private fun DropBar(state: HomeDragState) {
    val replica = state.replica
    val memo = remember { DropBarMemo() }
    if (state.isDragging && replica != null) {
        memo.key = replica.key
        memo.uninstall = state.barUninstall
    }
    val key = replica?.key ?: memo.key ?: return
    val uninstall = memo.uninstall
    val hoveredAction by remember {
        derivedStateOf { (state.hover as? DropTarget.Bar)?.action }
    }
    val colors = LauncherTheme.colors
    val shape = LauncherTheme.shapes.pill
    val slide = remember { Animatable(0f) }
    val disabled = rememberAnimationsDisabled()
    val barVisible = state.isDragging || state.vanishing
    var shown by remember { mutableStateOf(barVisible) }
    LaunchedEffect(barVisible, disabled) {
        if (barVisible) shown = true
        val target = if (barVisible) 1f else 0f
        if (disabled) {
            slide.snapTo(target)
        } else if (barVisible) {
            slide.animateTo(target, tween(durationMillis = V2Motion.menuEnterMs, easing = V2Motion.menuEasing))
        } else {
            slide.animateTo(target, tween(durationMillis = V2Motion.menuExitMs, easing = V2Motion.menuEasing))
        }
        if (!barVisible) shown = false
    }
    if (!shown && !barVisible) return
    val entries = buildList {
        add(DragBarAction.Remove to stringResource(R.string.home_drag_remove))
        if (key is HomeItemKey.App && !isShortcutTileId(key.appId)) {
            add(DragBarAction.AppInfo to stringResource(R.string.home_drag_app_info))
            when (uninstall) {
                ResultAction.Uninstall -> add(DragBarAction.Uninstall to stringResource(R.string.home_drag_uninstall))
                ResultAction.UninstallUpdates ->
                    add(DragBarAction.Uninstall to stringResource(R.string.home_drag_uninstall_updates))
                else -> Unit
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = slide.value },
        contentAlignment = Alignment.TopCenter,
    ) {
        Row(
            modifier = Modifier
                // Layout-phase offset instead of a graphics-layer translation so the pills'
                // onGloballyPositioned hit bounds follow the bar as it slides into place.
                .offset {
                    IntOffset(
                        x = 0,
                        y = ((slide.value - 1f) * V2Spacing.touchTarget.toPx()).roundToInt(),
                    )
                }
                .padding(horizontal = HomeMetrics.padH, vertical = HomeMetrics.gap),
            horizontalArrangement = Arrangement.spacedBy(HomeMetrics.menuGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            entries.forEach { (action, label) ->
                DropBarPill(
                    state = state,
                    action = action,
                    label = label,
                    hovered = hoveredAction == action,
                    disabled = disabled,
                    shape = shape,
                )
            }
        }
    }
}

@Composable
private fun DropBarPill(
    state: HomeDragState,
    action: DragBarAction,
    label: String,
    hovered: Boolean,
    disabled: Boolean,
    shape: androidx.compose.ui.graphics.Shape,
) {
    val colors = LauncherTheme.colors
    val isRemove = action == DragBarAction.Remove
    val glyph = when (action) {
        DragBarAction.Remove -> V2Glyphs.CircleMinus
        DragBarAction.AppInfo -> V2Glyphs.Info
        DragBarAction.Uninstall -> V2Glyphs.Remove
    }
    val hover = remember { Animatable(if (hovered) 1f else 0f) }
    LaunchedEffect(hovered, disabled) {
        val target = if (hovered) 1f else 0f
        if (disabled) {
            hover.snapTo(target)
        } else {
            hover.animateTo(target, tween(V2Motion.smallStateDurationMs, easing = V2Motion.smallStateEasing))
        }
    }
    val tint = if (hovered) colors.onInverse else colors.text
    Box(
        modifier = Modifier
            .then(if (isRemove) Modifier.testTag("home_drag_remove_target") else Modifier)
            .heightIn(min = V2Spacing.menuItemHeight)
            .graphicsLayer {
                val scale = 1f + V2Motion.dragHoverScale * hover.value
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .glass(shape, solid = true)
            .drawBehind {
                drawRect(color = lerp(Color.Transparent, colors.inverse, hover.value))
            }
            .onGloballyPositioned { coordinates ->
                val bounds = coordinates.boundsInWindow()
                state.updateBarHit(
                    action,
                    BarHit(action, bounds.left, bounds.top, bounds.right, bounds.bottom),
                )
            }
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            V2Icon(
                vector = glyph,
                size = HomeMetrics.menuGlyph,
                tint = tint,
            )
            Text(
                text = label,
                style = LauncherTheme.typography.menuItem,
                color = tint,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun DropTargetHighlight(state: HomeDragState) {
    val hover = state.hover
    val layout = state.dropLayout
    val replica = state.replica ?: return
    if (layout.cellWidth <= 0f || layout.cellHeight <= 0f) return
    val origin = state.overlayOriginInWindow
    val density = LocalDensity.current
    val spanX = replica.spanX.coerceAtLeast(1)
    val spanY = replica.spanY.coerceAtLeast(1)
    val bounds: Pair<Offset, Pair<Int, Int>> = when (val target = hover) {
        is DropTarget.Cell -> {
            if (target.page != layout.page) return
            if (target.x < 0 || target.y < 0) return
            if (target.x + spanX > layout.columns || target.y + spanY > layout.rows) return
            if (target.page == 0 && target.y < layout.headerRows) return
            // The source cell already shows its own dotted placeholder.
            if (target.page == state.sourcePage && state.sourceCell == GridCell(target.x, target.y)) return
            val left = layout.pageLeft + target.x * (layout.cellWidth + layout.gap) - origin.x
            val top = layout.pageTop + target.y * (layout.cellHeight + layout.gap) - origin.y
            val width = spanX * layout.cellWidth + (spanX - 1) * layout.gap
            val height = spanY * layout.cellHeight + (spanY - 1) * layout.gap
            Offset(left, top) to (width.roundToInt() to height.roundToInt())
        }
        is DropTarget.Dock -> {
            val left = layout.dockLeft + target.slot * layout.dockCellPitch - origin.x
            val top = layout.dockTop - origin.y
            val height = layout.dockHeight.roundToInt()
            Offset(left, top) to (layout.dockSlotWidth.roundToInt() to height)
        }
        DropTarget.None, is DropTarget.Bar -> return
    }
    val (position, size) = bounds
    DropCellPreview(
        shape = LauncherTheme.shapes.widget,
        modifier = Modifier
            .offset { IntOffset(position.x.roundToInt(), position.y.roundToInt()) }
            .size(
                width = with(density) { size.first.toDp() },
                height = with(density) { size.second.toDp() },
            )
            .testTag("home_drop_preview"),
    )
}
