package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.center
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.toOffset
import androidx.compose.ui.unit.toSize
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
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Where an item is drawn right now: its [center] in window pixels, its own unscaled [size], and the
 * [scale] the layers above it give it, such as edit mode's zoom or a press.
 */
internal data class ItemPlace(val center: Offset, val size: IntSize, val scale: Float = 1f)

/** Read live at the long press: edit mode zooms in the draw phase, which bounds saved earlier miss. */
internal fun LayoutCoordinates.itemPlace(): ItemPlace {
    val start = localToWindow(Offset.Zero)
    val end = localToWindow(Offset(size.width.toFloat(), size.height.toFloat()))
    return ItemPlace(
        center = (start + end) / 2f,
        size = size,
        scale = if (size.width > 0) (end.x - start.x) / size.width else 1f,
    )
}

/**
 * What the drag overlay draws: the item's identity, its label, its cached icon if it has one, and
 * the [place] it was lifted from, which is where a drag that lands nowhere puts it back.
 */
internal data class DragReplica(
    val key: HomeItemKey,
    val label: String,
    val bitmap: ImageBitmap?,
    val place: ItemPlace,
    val spanX: Int = 1,
    val spanY: Int = 1,
    /** The open folder a member was dragged out of; null for items already on Home. */
    val fromFolderId: String? = null,
    /** The middle of that folder's tile, where the member goes back once the card has closed. */
    val folderCenter: Offset? = null,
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
    val folderDragId: String? get() = if (isDragging) replica?.fromFolderId else null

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

    /** The source cell of the dragged item, on [sourcePage]; null from the dock or out of a folder. */
    var sourceCell: GridCell? = null
        private set
    var sourcePage: Int = 0
        private set

    /** Looks up the tile living at a cell, assigned by the page so hover rules stay in the state. */
    var tileAt: ((page: Int, x: Int, y: Int) -> HomeItemKey?)? = null

    /** True while the replica springs from where it was let go into a cell. */
    val settling: Boolean get() = replica != null && settleHolder != null

    /** True while the replica shrinks and fades into the drag bar or a folder. */
    val vanishing: Boolean get() = replica != null && vanishHolder != null

    /**
     * From the item's centre to the finger, in the item's own unscaled pixels. The replica is placed
     * and scaled about this point, so the finger keeps the spot it took hold of at any size.
     */
    var grab by mutableStateOf(Offset.Zero)
        private set

    /** The replica follows the page's zoom while it is over the page, and has none over the dock. */
    private var overPage by mutableStateOf(true)
    private var pageZoom by mutableFloatStateOf(1f)

    /** The size of whatever the replica is over; [surfaceScale] springs to it. */
    val surfaceScaleTarget: Float get() = if (overPage) pageZoom else 1f

    /** Starts at the size the item had when lifted; a new one per lift. Read its value in draw only. */
    var surfaceScale by mutableStateOf(Animatable(1f))
        private set

    // State, so the replica's layout and draw notice a settle or vanish that starts under them. A
    // finished one keeps its end value until the next lift: the overlay can draw once more before it
    // is recomposed away, and must not show the item back where the finger let go of it.
    private var settleHolder by mutableStateOf<Animatable<Float, AnimationVector1D>?>(null)
    private var settleFrom = Offset.Zero
    private var settleTarget = Offset.Zero
    private var settleJob: Job? = null
    private var vanishHolder by mutableStateOf<Animatable<Float, AnimationVector1D>?>(null)
    private var vanishTarget = Offset.Zero
    private var vanishJob: Job? = null

    private var vanishIntoBar = false

    /** True while the replica is on its way into the drag bar, which waits for it. */
    val vanishingIntoBar: Boolean get() = vanishing && vanishIntoBar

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

    fun start(
        replica: DragReplica,
        windowPosition: Offset,
        page: Int,
        sourceCell: GridCell? = null,
        slopPx: Float = 8f,
    ): Boolean {
        if (!lifecycle.onDown(dragPointer)) return false
        // Re-grabbing the same item while it is still settling takes hold of it where the settle
        // currently is, instead of jumping back to the finger or to the cell.
        val continuing = settling && this.replica?.key == replica.key
        val shownCenter = if (continuing) replicaCenter else replica.place.center
        val shownScale = if (continuing) surfaceScale.value else replica.place.scale
        cancelSettle()
        cancelVanish()
        isDragging = true
        moved = false
        startPosition = windowPosition
        moveSlopPx = slopPx
        this.replica = replica
        this.sourceCell = sourceCell
        this.sourcePage = page
        overPage = sourceCell != null
        grab = (windowPosition - shownCenter) / shownScale
        surfaceScale = Animatable(shownScale)
        position = windowPosition
        barUninstall = null
        barHits = emptyMap()
        edgeFlipRules?.onEnd()
        dropLayout = dropLayout.copy(page = page, barHits = emptyList())
        hover = targetUnder(windowPosition)
        refreshDisplaced()
        return true
    }

    /** Uses the page's zoom over the dock too, so the size change between them cannot flip the target back. */
    private fun targetUnder(finger: Offset): DropTarget {
        val center = finger - grab * pageZoom
        return DropRules.targetFor(
            fingerX = finger.x,
            fingerY = finger.y,
            centerX = center.x,
            centerY = center.y,
            spanX = replica?.spanX ?: 1,
            spanY = replica?.spanY ?: 1,
            layout = dropLayout,
        )
    }

    /** Moves the drag; returns the edge flip the dwell asked for, if any. */
    fun move(windowPosition: Offset, pageCount: Int, hasPendingPage: Boolean, nowMs: Long): EdgeFlip? {
        if (!lifecycle.isDragging) return null
        position = windowPosition
        if (!moved && (windowPosition - startPosition).getDistance() > moveSlopPx) moved = true
        val next = targetUnder(windowPosition)
        if (next != hover) {
            hover = next
            // Between the page and the dock, or over the bar, it keeps the size it has.
            if (next is DropTarget.Cell) overPage = true
            if (next is DropTarget.Dock) overPage = false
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
            val target = targetUnder(position)
            clearDragFields()
            if (dropped != null) onDrop(dropped, target)
            if (!settling && !vanishing) replica = null
        }
    }

    private fun clearDragFields() {
        isDragging = false
        moved = false
        hover = DropTarget.None
        displacedKey = null
        barUninstall = null
        barHits = emptyMap()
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

    /**
     * Springs the item's centre from where it was let go to [target], in window coordinates, and its
     * size to the page's when it lands [onPage], else to full size. It runs a share of the way rather
     * than the distance, so an item let go right on its place still comes down instead of cutting.
     */
    fun beginSettle(target: Offset, scope: CoroutineScope, animationsDisabled: Boolean = false, onPage: Boolean = true) {
        if (replica == null || isDragging) return
        cancelSettle()
        cancelVanish()
        overPage = onPage
        if (animationsDisabled) {
            replica = null
            return
        }
        val holder = Animatable(0f)
        settleFrom = position
        settleTarget = target + grab * surfaceScaleTarget
        settleHolder = holder
        settleJob = scope.launch {
            holder.animateTo(1f, V2Motion.dragSettleSpring)
            if (settleHolder === holder) replica = null
        }
    }

    /** Settles the item back to the place it was lifted from. */
    fun beginSettleHome(scope: CoroutineScope, animationsDisabled: Boolean = false) {
        val home = replica?.place ?: return
        beginSettle(home.center, scope, animationsDisabled, onPage = sourceCell != null)
    }

    /**
     * Shrinks and fades the item into [target], in window coordinates: the drag bar's Remove when
     * [intoBar], else a folder, which takes it in on the settle spring.
     */
    fun beginVanish(
        target: Offset,
        scope: CoroutineScope,
        animationsDisabled: Boolean = false,
        intoBar: Boolean = true,
    ) {
        if (replica == null || isDragging) return
        cancelSettle()
        cancelVanish()
        if (animationsDisabled) {
            replica = null
            return
        }
        val holder = Animatable(0f)
        vanishTarget = target
        vanishIntoBar = intoBar
        vanishHolder = holder
        vanishJob = scope.launch {
            holder.animateTo(
                targetValue = 1f,
                animationSpec = if (intoBar) {
                    tween(durationMillis = V2Motion.dragVanishMs, easing = V2Motion.dragVanishEasing)
                } else {
                    V2Motion.dragSettleSpring
                },
            )
            if (vanishHolder === holder) replica = null
        }
    }

    private fun cancelSettle() {
        settleJob?.cancel()
        settleJob = null
        settleHolder = null
    }

    private fun cancelVanish() {
        vanishJob?.cancel()
        vanishJob = null
        vanishHolder = null
    }

    /** The point the replica hangs from, in window coordinates: the finger, or its way home. */
    val holdPoint: Offset
        get() = settleHolder?.let { holder -> lerp(settleFrom, settleTarget, holder.value) } ?: position

    /** The item's centre in window coordinates before the small lift; for re-grabbing and tests. */
    val replicaCenter: Offset get() = holdPoint - grab * surfaceScale.value

    /** The current shrink-and-fade progress into the bar or a folder, 0f..1f. */
    val vanishFraction: Float
        get() = vanishHolder?.value ?: 0f

    /** How far [holdPoint] moves by the end of a vanish, for the item's centre to reach its target. */
    val vanishTravel: Offset
        get() = vanishTarget + grab * (surfaceScaleTarget * V2Motion.dragVanishScale) - position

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

    /** The zoom edit mode applies to the page, about its centre; read when a drag starts and moves. */
    fun setPageScale(scale: Float) {
        if (scale == pageZoom) return
        pageZoom = scale
        rebuildPageLayout()
    }

    private fun rebuildPageLayout() {
        val scaled = scaledPageGrid(pageFrame, pageCells, pageZoom)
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
    LaunchedEffect(state, state.surfaceScale, disabled) {
        snapshotFlow { state.surfaceScaleTarget }.collectLatest { target ->
            if (disabled) state.surfaceScale.snapTo(target) else state.surfaceScale.animateTo(target, V2Motion.dragSettleSpring)
        }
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
        shadow = ink.halo.toShadow(density),
    )
    val isWidget = replica.key is HomeItemKey.Widget
    val itemSize = replica.place.size
    val panelShape = LauncherTheme.shapes.widget

    Box(
        modifier = Modifier
            .offset {
                // Unscaled, so it lies with the grabbed point on the hold point; the layer scales about it.
                val topLeft = state.holdPoint - state.overlayOriginInWindow - state.grab - itemSize.center.toOffset()
                topLeft.round()
            }
            .graphicsLayer {
                val fraction = state.vanishFraction
                var scale = state.surfaceScale.value * lift.scale
                if (fraction > 0f) {
                    val travel = state.vanishTravel
                    translationX = travel.x * fraction
                    translationY = travel.y * fraction
                    scale *= 1f - (1f - V2Motion.dragVanishScale) * fraction
                    alpha = 1f - fraction
                }
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(
                    pivotFractionX = 0.5f + state.grab.x / itemSize.width.coerceAtLeast(1),
                    pivotFractionY = 0.5f + state.grab.y / itemSize.height.coerceAtLeast(1),
                )
            }
            .testTag("home_drag_replica")
            .size(with(density) { itemSize.toSize().toDpSize() }),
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
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

/** A soft shadow under [shape] that grows with the lift; drawn in the layer, never recomposed. */
private fun Modifier.liftShadow(lift: V2LiftState, shape: androidx.compose.ui.graphics.Shape): Modifier =
    graphicsLayer {
        shadowElevation = V2Motion.dragLiftElevation.toPx() * lift.fraction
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
    val barVisible = state.isDragging || state.vanishingIntoBar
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
