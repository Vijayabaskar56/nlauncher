package com.vijayabaskar.nlauncher.ui.home

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.computedStateOf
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.center
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.center
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.toOffset
import androidx.compose.ui.unit.toSize
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.homegrid.HomeItemKey
import com.vijayabaskar.nlauncher.theme.HomeMetrics
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.glass
import com.vijayabaskar.nlauncher.ui.ActionGlyphs
import com.vijayabaskar.nlauncher.ui.ResultAction
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2LiftState
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled
import com.vijayabaskar.nlauncher.ui.components.rememberV2LiftState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

/**
 * Where an item is drawn right now: its [center] in window pixels, its own unscaled [size], and the
 * [scale] the layers above it give it, such as edit mode's zoom or a press.
 */
internal data class ItemPlace(val center: Offset, val size: IntSize, val scale: Float = 1f) {
    val bounds: Rect get() = (size.toSize() * scale).let { drawn -> Rect(center - drawn.center, drawn) }
}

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
 * What the drag overlay draws: the item's identity, its label, and the [place] it was lifted from,
 * which is where a drag that lands nowhere puts it back. A tile brings its own [face], drawn with
 * the ink of an open folder's card or of the wallpaper; a widget, whose view cannot be drawn twice,
 * brings a [bitmap] of it.
 */
internal data class DragReplica(
    val key: HomeItemKey,
    val label: String,
    val place: ItemPlace,
    val bitmap: ImageBitmap? = null,
    val spanX: Int = 1,
    val spanY: Int = 1,
    /** What the item shrinks to over the dock, where a large folder is one slot like the rest. */
    val dockScale: Float = 1f,
    /** The open folder a member was dragged out of; null for items already on Home. */
    val fromFolderId: String? = null,
    /** The middle of that folder's tile, where the member goes back once the card has closed. */
    val folderCenter: Offset? = null,
    val face: @Composable (onCard: Boolean, V2LiftState) -> Unit = { _, _ -> },
)

/** A finger that has not moved for this long is at rest: the same gap the velocity tracker takes for a stop. */
private const val RestedMs = 40L

/** The most a settle may start with, in ways per second: any faster and it would run past its target. */
private const val MaxSettleSpeed = 38f

/**
 * [velocity], in pixels per second, as shares per second of the [way] a settle runs, for a settle
 * that goes from 0 to 1 along it. Only the part along the way counts; it is negative going away.
 */
internal fun settleSpeed(way: Offset, velocity: Offset): Float {
    val distanceSquared = way.getDistanceSquared()
    if (distanceSquared < 1f) return 0f
    val speed = (way.x * velocity.x + way.y * velocity.y) / distanceSquared
    return if (speed.isFinite()) speed.coerceIn(-MaxSettleSpeed, MaxSettleSpeed) else 0f
}

/** The longest a dropped copy waits for its move to be stored. */
private const val LandingWaitMs = 500L

/**
 * Home draws a moved item at its old place until the move is stored, and the copy hides it there.
 * With animations off, or a slow write, the copy would otherwise go first and show it twice.
 */
private suspend fun awaitLanding(landed: (suspend () -> Unit)?) {
    if (landed != null) withTimeoutOrNull(LandingWaitMs) { landed() }
}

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

    /**
     * The tile whose popup draws it above the dim, so the page leaves it out. Read where a tile is
     * drawn, so the tile and its copy trade places in one frame.
     */
    var litKey: () -> HomeItemKey? = { null }

    /** The folder a dragged member came from, while that drag is active; null for other drags. */
    val folderDragId: String? get() = if (isDragging) replica?.fromFolderId else null

    /** Finger position in window pixels; read only inside the replica's offset/transform lambdas. */
    var position by mutableStateOf(Offset.Zero)
        private set

    var hover by mutableStateOf<DropTarget>(DropTarget.None)
        private set

    /** What letting go now would do; follows [hover], so it changes only when the target does. */
    var outcome by mutableStateOf<DropOutcome>(DropOutcome.PutBack)
        private set

    /** Judges a drop against the layout Home shows, which only the screen knows. */
    var judge: (DragReplica, DropTarget) -> DropOutcome = { _, _ -> DropOutcome.Refused }

    /** The source cell of the dragged item, on [sourcePage]; null from the dock or out of a folder. */
    var sourceCell: GridCell? = null
        private set
    var sourcePage: Int = 0
        private set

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
    /** The page's current zoom, for mapping fingers to cells. */
    private var pageZoom by mutableFloatStateOf(1f)
    /** The page's resting zoom, which the replica scales to while it rides the page. */
    private var pageRest by mutableFloatStateOf(1f)

    /** The size of whatever the replica is over; [surfaceScale] springs to it. */
    val surfaceScaleTarget: Float get() = if (overPage) pageRest else replica?.dockScale ?: 1f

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

    private val velocityTracker = VelocityTracker()
    private var lastMoveMs = 0L

    /** How fast the finger went when it let go, in pixels per second; the settle carries it on. */
    private var releaseVelocity = Offset.Zero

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
        velocityTracker.resetTracking()
        releaseVelocity = Offset.Zero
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
        refreshTarget()
        return true
    }

    /**
     * Looks again at what is under the held item. Moving does this by itself; it is also needed when
     * the surface changes under a still finger: a page that starts to turn, or a folder that closed.
     */
    fun refreshTarget() {
        val held = replica ?: return
        if (!lifecycle.isDragging) return
        hover = targetUnder(position)
        outcome = judge(held, hover)
        // Between the page and the dock, or over the bar, it keeps the size it has.
        if (hover is DropTarget.Cell) overPage = true
        if (hover is DropTarget.Dock) overPage = false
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
        velocityTracker.addPosition(nowMs, windowPosition)
        lastMoveMs = nowMs
        if (!moved && (windowPosition - startPosition).getDistance() > moveSlopPx) moved = true
        if (targetUnder(windowPosition) != hover) refreshTarget()
        return edgeFlipRules?.onDrag(windowPosition.x, dropLayout.page, pageCount, hasPendingPage, nowMs)
    }

    /** Re-checks the edge bands while the finger dwells still; pointer moves alone cannot expire the dwell. */
    fun pollEdgeFlip(pageCount: Int, hasPendingPage: Boolean, nowMs: Long): EdgeFlip? {
        if (!lifecycle.isDragging) return null
        return edgeFlipRules?.onDrag(position.x, dropLayout.page, pageCount, hasPendingPage, nowMs)
    }

    fun finishDrop(nowMs: Long = SystemClock.uptimeMillis(), onDrop: (DragReplica, DropTarget) -> Unit) {
        lifecycle.onDrop(dragPointer) {
            // A finger that rested before it let go has no speed left, whatever it did earlier.
            releaseVelocity = if (nowMs - lastMoveMs > RestedMs) {
                Offset.Zero
            } else {
                velocityTracker.calculateVelocity().let { velocity -> Offset(velocity.x, velocity.y) }
            }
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
        outcome = DropOutcome.PutBack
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
     * It starts at the speed the finger had.
     * A drop that moved it passes [landed], which returns once Home shows the item in its new place.
     */
    fun beginSettle(
        target: Offset,
        scope: CoroutineScope,
        animationsDisabled: Boolean = false,
        onPage: Boolean = true,
        landed: (suspend () -> Unit)? = null,
    ) {
        if (replica == null || isDragging) return
        cancelSettle()
        cancelVanish()
        overPage = onPage
        if (animationsDisabled && landed == null) {
            replica = null
            return
        }
        val holder = Animatable(if (animationsDisabled) 1f else 0f)
        settleFrom = position
        settleTarget = target + grab * surfaceScaleTarget
        settleHolder = holder
        val speed = if (animationsDisabled) 0f else settleSpeed(settleTarget - settleFrom, releaseVelocity)
        settleJob = scope.launch {
            holder.animateTo(1f, V2Motion.settle(), initialVelocity = speed)
            awaitLanding(landed)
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
     * [intoBar], else a folder, which takes it in on the settle spring. See [beginSettle] for [landed].
     */
    fun beginVanish(
        target: Offset,
        scope: CoroutineScope,
        animationsDisabled: Boolean = false,
        intoBar: Boolean = true,
        landed: (suspend () -> Unit)? = null,
    ) {
        if (replica == null || isDragging) return
        cancelSettle()
        cancelVanish()
        if (animationsDisabled && landed == null) {
            replica = null
            return
        }
        val holder = Animatable(if (animationsDisabled) 1f else 0f)
        vanishTarget = target
        vanishIntoBar = intoBar
        vanishHolder = holder
        // Only towards the folder: a share below zero would make the item grow.
        val speed = if (animationsDisabled) 0f else settleSpeed(vanishTravel, releaseVelocity).coerceAtLeast(0f)
        vanishJob = scope.launch {
            if (intoBar) {
                holder.animateTo(1f, V2Motion.fast())
            } else {
                holder.animateTo(1f, V2Motion.settle(), initialVelocity = speed)
            }
            awaitLanding(landed)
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

    /** Switches the page the drag is over, as an edge flip starts: that page takes drops from here on. */
    fun setPage(page: Int) {
        dropLayout = dropLayout.copy(page = page)
        refreshTarget()
    }

    val page: Int get() = dropLayout.page

    /** The flip finished: the edge bands can arm again. */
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
        reservedRow: Int?,
    ) {
        val next = PageCells(cellWidth, cellHeight, gap, columns, rows, reservedRow)
        if (next == pageCells) return
        pageCells = next
        rebuildPageLayout()
    }

    /** The zoom edit mode applies to the page, about its centre; read when a drag starts and moves. */
    fun setPageScale(scale: Float) {
        setPageLayoutScale(scale)
        setPageRestScale(scale)
    }

    /** The page's zoom for hit-testing while its card is still moving; leaves the replica's target zoom alone. */
    fun setPageLayoutScale(scale: Float) {
        if (scale == pageZoom) return
        pageZoom = scale
        rebuildPageLayout()
    }

    /** The zoom the page card will rest at while the replica rides it. */
    fun setPageRestScale(scale: Float) {
        if (scale == pageRest) return
        pageRest = scale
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
            reservedRow = pageCells.reservedRow,
        )
    }

    /**
     * The middle of [target] in window coordinates when the page card is at [scale]: the scale
     * the page will rest at when the replica lands, not the scale it is leaving.
     */
    fun targetCenter(target: DropTarget, spanX: Int, spanY: Int, scale: Float = pageZoom): Offset? = when (target) {
        is DropTarget.Cell -> {
            val grid = scaledPageGrid(pageFrame, pageCells, scale)
            if (grid.cellWidth <= 0f || grid.cellHeight <= 0f) return null
            val width = spanX * grid.cellWidth + (spanX - 1) * grid.gap
            val height = spanY * grid.cellHeight + (spanY - 1) * grid.gap
            Offset(
                grid.left + target.x * (grid.cellWidth + grid.gap) + width / 2f,
                grid.top + target.y * (grid.cellHeight + grid.gap) + height / 2f,
            )
        }
        is DropTarget.Dock -> {
            val layout = dropLayout
            if (layout.dockSlotWidth <= 0f) return null
            Offset(
                layout.dockLeft + target.slot * layout.dockCellPitch + layout.dockSlotWidth / 2f,
                layout.dockTop + layout.dockHeight / 2f,
            )
        }
        else -> null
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
}

/**
 * Drawn above the pager: the hover cell, the dragged replica and the remove target. [onCard] while
 * the replica is over the open folder it came from.
 */
@Composable
internal fun HomeDragOverlay(state: HomeDragState, modifier: Modifier = Modifier, onCard: Boolean = false) {
    val lift = rememberV2LiftState()
    val disabled = rememberAnimationsDisabled()
    LaunchedEffect(lift, state.isDragging, disabled) {
        lift.animateLifted(state.isDragging, animationsDisabled = disabled)
    }
    LaunchedEffect(state, state.surfaceScale, disabled) {
        snapshotFlow { state.surfaceScaleTarget }.collectLatest { target ->
            if (disabled) state.surfaceScale.snapTo(target) else state.surfaceScale.animateTo(target, V2Motion.settle())
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coordinates -> state.overlayOriginInWindow = coordinates.positionInWindow() },
    ) {
        if (state.isDragging) DropTargetHighlight(state = state)
        DragReplicaLayer(state = state, onCard = onCard, lift = lift)
        // Kept composed outside the overlay gate so its slide-out can finish after a cancel/drop.
        DropBar(state = state)
    }
}

@Composable
private fun DragReplicaLayer(state: HomeDragState, onCard: Boolean, lift: V2LiftState) {
    val replica = state.replica ?: return
    val density = LocalDensity.current
    val itemSize = replica.place.size

    Box(
        modifier = Modifier
            .offset {
                // Unscaled, so it lies with the grabbed point on the hold point; the layer scales about it.
                val topLeft = state.holdPoint - state.overlayOriginInWindow - state.grab - itemSize.center.toOffset()
                topLeft.round()
            }
            .graphicsLayer {
                val fraction = state.vanishFraction
                var scale = state.surfaceScale.value * lift.scaleIn(this)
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
        if (replica.key is HomeItemKey.Widget) WidgetReplica(replica, lift) else replica.face(onCard, lift)
    }
}

/** A held widget as it looks on the page: its own picture, which may be see-through, or a named plate without one. */
@Composable
private fun WidgetReplica(replica: DragReplica, lift: V2LiftState) {
    val shape = LauncherTheme.shapes.widget
    val panel = Modifier
        .fillMaxSize()
        .liftShadow(lift, shape)
        .clip(shape)
    if (replica.bitmap != null) {
        Image(
            bitmap = replica.bitmap,
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = panel,
        )
    } else {
        Box(modifier = panel.background(LauncherTheme.colors.tile), contentAlignment = Alignment.Center) {
            Text(
                text = replica.label,
                style = LauncherTheme.typography.title,
                color = LauncherTheme.colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(HomeMetrics.labelGap),
            )
        }
    }
}

/** A soft shadow under [shape] that grows with the lift; drawn in the layer, never recomposed. */
internal fun Modifier.liftShadow(lift: V2LiftState, shape: androidx.compose.ui.graphics.Shape): Modifier =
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
        computedStateOf { (state.hover as? DropTarget.Bar)?.action }
    }
    val colors = LauncherTheme.colors
    val shape = LauncherTheme.shapes.pill
    val slide = remember { Animatable(0f) }
    val disabled = rememberAnimationsDisabled()
    // A long press that never moves opens the item's popup instead, so the bar waits for a movement.
    val barVisible = (state.isDragging && state.moved) || state.vanishingIntoBar
    var shown by remember { mutableStateOf(barVisible) }
    LaunchedEffect(barVisible, disabled) {
        if (barVisible) shown = true
        val target = if (barVisible) 1f else 0f
        if (disabled) {
            slide.snapTo(target)
        } else {
            slide.animateTo(target, if (barVisible) V2Motion.enter() else V2Motion.fast())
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
    // Red, as in the item's popup: it takes the app off the phone, not only off Home.
    val ink = if (action == DragBarAction.Uninstall) colors.accent else colors.text
    val glyph = when (action) {
        DragBarAction.Remove -> V2Glyphs.CircleMinus
        DragBarAction.AppInfo -> V2Glyphs.Info
        DragBarAction.Uninstall -> ActionGlyphs.Uninstall
    }
    val hover = remember { Animatable(if (hovered) 1f else 0f) }
    LaunchedEffect(hovered, disabled) {
        val target = if (hovered) 1f else 0f
        if (disabled) {
            hover.snapTo(target)
        } else {
            hover.animateTo(target, V2Motion.fast())
        }
    }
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
            // The label's colour follows the fill in the same draw pass, so the two never disagree.
            modifier = Modifier.graphicsLayer {
                colorFilter = ColorFilter.tint(lerp(ink, colors.onInverse, hover.value))
            },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            V2Icon(
                vector = glyph,
                size = HomeMetrics.menuGlyph,
                tint = ink,
            )
            Text(
                text = label,
                style = LauncherTheme.typography.menuItem,
                color = ink,
                maxLines = 1,
            )
        }
    }
}

private data class DropPreviewBox(val left: Float, val top: Float, val width: Float, val height: Float)

@Composable
private fun DropTargetHighlight(state: HomeDragState) {
    // Only cells that would take the item light up. A tile that would take it shows a folder plate.
    val layout = state.dropLayout
    val replica = state.replica
    val outcome = state.outcome
    val origin = state.overlayOriginInWindow
    val bounds: DropPreviewBox? = if (
        outcome == DropOutcome.Accepted() && replica != null && layout.cellWidth > 0f && layout.cellHeight > 0f
    ) {
        val spanX = replica.spanX.coerceAtLeast(1)
        val spanY = replica.spanY.coerceAtLeast(1)
        when (val target = state.hover) {
            is DropTarget.Cell -> if (target.page != layout.page) {
                null
            } else {
                val left = layout.pageLeft + target.x * (layout.cellWidth + layout.gap) - origin.x
                val top = layout.pageTop + target.y * (layout.cellHeight + layout.gap) - origin.y
                val width = spanX * layout.cellWidth + (spanX - 1) * layout.gap
                val height = spanY * layout.cellHeight + (spanY - 1) * layout.gap
                DropPreviewBox(left, top, width, height)
            }
            is DropTarget.Dock -> {
                val left = layout.dockLeft + target.slot * layout.dockCellPitch - origin.x
                val top = layout.dockTop - origin.y
                DropPreviewBox(left, top, layout.dockSlotWidth, layout.dockHeight)
            }
            DropTarget.None, is DropTarget.Bar -> null
        }
    } else {
        null
    }
    val animationsDisabled = rememberAnimationsDisabled()
    val left = remember { Animatable(0f) }
    val top = remember { Animatable(0f) }
    val width = remember { Animatable(0f) }
    val height = remember { Animatable(0f) }
    var placed by remember { mutableStateOf(false) }
    LaunchedEffect(bounds, animationsDisabled) {
        val target = bounds ?: return@LaunchedEffect
        if (!placed || animationsDisabled) {
            left.snapTo(target.left)
            top.snapTo(target.top)
            width.snapTo(target.width)
            height.snapTo(target.height)
            placed = true
            return@LaunchedEffect
        }
        coroutineScope {
            launch { left.animateTo(target.left, V2Motion.settle(visibilityThreshold = 0.5f)) }
            launch { top.animateTo(target.top, V2Motion.settle(visibilityThreshold = 0.5f)) }
            launch { width.animateTo(target.width, V2Motion.settle(visibilityThreshold = 0.5f)) }
            launch { height.animateTo(target.height, V2Motion.settle(visibilityThreshold = 0.5f)) }
        }
    }
    bounds ?: return
    DropCellPreview(
        shape = LauncherTheme.shapes.widget,
        modifier = Modifier
            .offset { IntOffset(left.value.roundToInt(), top.value.roundToInt()) }
            .layout { measurable, _ ->
                val w = width.value.roundToInt().coerceAtLeast(0)
                val h = height.value.roundToInt().coerceAtLeast(0)
                val placeable = measurable.measure(Constraints.fixed(w, h))
                layout(w, h) { placeable.placeRelative(0, 0) }
            }
            .testTag("home_drop_preview"),
    )
}
