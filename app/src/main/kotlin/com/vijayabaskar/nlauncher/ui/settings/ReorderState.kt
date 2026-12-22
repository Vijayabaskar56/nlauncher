package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animate
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollDispatcher
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.ui.components.V2HapticType
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Closer than this to where it belongs, a row is there. */
private const val ROW_AT_REST_PX = 0.5f

private const val NANOS_PER_SECOND = 1_000_000_000f

/**
 * One row of a [RowListState]: where layout put it, and how far from there it is drawn. [shift] is
 * read only in the row's layer, so a moving row is drawn again and never composed again.
 */
@Stable
internal class ListRow(val key: Any, isInPlace: Boolean) {
    /** Animates the row in when it joins a list already on screen, and out when it leaves. */
    val presence = MutableTransitionState(isInPlace)

    /** Pixels below its laid-out place, on its way to 0. */
    var shift by mutableFloatStateOf(0f)
        private set

    var isHeld by mutableStateOf(false)

    // Written by layout, which runs before the layers and the gestures that read them.
    var height = 0f
    var top = 0f
        private set
    private var index = -1

    private var speed = 0f
    private var slide: Job? = null

    /** Stops where it is drawn now, and says where that is. */
    fun catchAt(): Float {
        slide?.cancel()
        val drawnTop = top + shift
        shift = 0f
        speed = 0f
        return drawnTop
    }

    /** Slides home from [from] pixels off, at [velocity] pixels a second to begin with. */
    fun slideFrom(from: Float, velocity: Float, spec: AnimationSpec<Float>, scope: CoroutineScope, animationsDisabled: Boolean) {
        slide?.cancel()
        speed = 0f
        if (animationsDisabled || abs(from) < ROW_AT_REST_PX) {
            shift = 0f
            return
        }
        shift = from
        slide = scope.launch {
            animate(initialValue = from, targetValue = 0f, initialVelocity = velocity, animationSpec = spec) { value, velocityNow ->
                shift = value
                speed = velocityNow
            }
            speed = 0f
        }
    }

    /**
     * Layout has put the row at [newTop], as number [newIndex]. A new number is a change of order, so
     * the row slides over from where it was drawn. The same number is a neighbour opening or closing,
     * which already moves it smoothly.
     */
    fun placedAt(newIndex: Int, newTop: Float, scope: CoroutineScope, animationsDisabled: Boolean) {
        // Read outside the observer: the slide's own frames must not lay the list out again.
        Snapshot.withoutReadObservation {
            val hasMoved = index >= 0 && index != newIndex && top != newTop
            val from = top + shift - newTop
            index = newIndex
            top = newTop
            if (hasMoved && !isHeld) slideFrom(from, speed, V2Motion.placementSpring, scope, animationsDisabled)
        }
    }
}

/**
 * A list whose rows can be dragged into order by a handle and that opens and closes around rows that
 * come and go. [ListOrder] decides the order; this holds where things are on screen.
 *
 * The held row is drawn at the finger whatever layout does under it: its place in the list changes as
 * it passes others, and the page scrolls when the finger nears an edge.
 */
@Stable
internal class RowListState(private val scope: CoroutineScope) {
    private var order by mutableStateOf(ListOrder(emptyList()))

    /** The held row's top if nothing stopped it. It runs past the ends, so a finger that comes back finds the row where it left it. */
    private var heldTop by mutableFloatStateOf(0f)
    private var heldRow: ListRow? = null

    private val rows = HashMap<Any, ListRow>()
    private var shownKeys = emptyList<Any>()
    private var hasShown = false
    private var departures by mutableIntStateOf(0)

    /** Rows drawn above the others: the held one, and any still on its way down. */
    private val raised = mutableStateListOf<ListRow>()

    private var fingerY = 0f
    private var edgeScroll: Job? = null

    /** Moves the page the list is on, whichever scroller that is. */
    val pageScroll = NestedScrollDispatcher()

    // What the list's composable knows of its surroundings.
    var animationsDisabled = false
    var gapPx = 0f
    var viewportTop = 0f
    var viewportBottom = 0f
    var edgeBandPx = 0f
    var edgeScrollMaxPx = 0f
    var haptic: (V2HapticType) -> Unit = {}

    /** The rows to draw for the stored [keys], those on their way out included. Call it from composition. */
    fun rowsFor(keys: List<Any>): List<ListRow> {
        departures
        val next = order.storedIs(keys)
        if (next !== order) order = next
        if (next.held == null) heldRow?.let { row -> letGo(row, velocity = 0f) }
        val live = next.shown.toHashSet()
        shownKeys = withLeaving(shownKeys, next.shown)
        val list = shownKeys.map { key ->
            rows.getOrPut(key) { ListRow(key, isInPlace = !hasShown) }.also { row -> row.presence.targetState = key in live }
        }
        hasShown = true
        return list
    }

    /** Whether there is a place [by] rows from [row]. */
    fun canMove(row: ListRow, by: Int): Boolean = order.shown.indexOf(row.key) + by in order.shown.indices

    /** The row has finished leaving. */
    fun forget(row: ListRow) {
        if (row.presence.targetState) return
        rows.remove(row.key)
        raised.remove(row)
        shownKeys = shownKeys - row.key
        departures++
    }

    fun isRaised(row: ListRow): Boolean = row in raised

    val hasRaisedRow: Boolean get() = raised.isNotEmpty()

    /** The row is down among the others again. */
    fun settled(row: ListRow) {
        if (!row.isHeld) raised.remove(row)
    }

    /** How far from its laid-out place [row] is drawn; read only in its layer. */
    fun offsetOf(row: ListRow): Float = if (row.isHeld) drawnTop() - row.top else row.shift

    fun place(row: ListRow, index: Int, top: Float) = row.placedAt(index, top, scope, animationsDisabled)

    // The drag

    /** Picks [row] up at a finger at [windowY]. False while another row is held. */
    fun lift(row: ListRow, windowY: Float): Boolean {
        if (heldRow != null || !row.presence.targetState) return false
        order = order.lifted(row.key)
        if (order.held == null) return false
        heldTop = row.catchAt()
        heldRow = row
        row.isHeld = true
        if (row !in raised) raised.add(row)
        fingerY = windowY
        haptic(V2HapticType.Lift)
        return true
    }

    fun dragTo(windowY: Float) {
        if (heldRow == null) return
        val travel = windowY - fingerY
        fingerY = windowY
        holdAt(heldTop + travel)
        scrollNearEdge()
    }

    /** Lets the row down where it is, and says what to store. */
    fun drop(velocity: Float): ListMove? {
        val row = heldRow ?: return null
        val isAgainstAnEnd = heldTop != drawnTop()
        val (next, move) = order.dropped()
        letGo(row, if (isAgainstAnEnd) 0f else velocity)
        order = next
        haptic(V2HapticType.Drop)
        return move
    }

    /** The finger was taken away: the row goes back where it was, and nothing is stored. */
    fun cancel() {
        val row = heldRow ?: return
        letGo(row, velocity = 0f)
        order = order.cancelled()
    }

    /** [row] moved without a drag, by a screen reader's action. */
    fun move(row: ListRow, by: Int): ListMove? {
        val (next, move) = order.lifted(row.key).run { heldAt(shown.indexOf(row.key) + by) }.dropped()
        if (order.held != null) return null
        order = next
        return move
    }

    private fun letGo(row: ListRow, velocity: Float) {
        val from = drawnTop() - row.top
        heldRow = null
        row.isHeld = false
        edgeScroll?.cancel()
        row.slideFrom(from, velocity, V2Motion.dragSettleSpring, scope, animationsDisabled)
    }

    private fun drawnTop(): Float = heldTop.coerceIn(0f, lastSlotTop(otherHeights(), gapPx))

    private fun otherHeights(): List<Float> {
        val held = heldRow
        return order.shown.mapNotNull { key -> rows[key]?.takeIf { row -> row !== held }?.height }
    }

    private fun holdAt(top: Float) {
        heldTop = top
        val next = order.heldAt(slotFor(top, otherHeights(), gapPx))
        if (next === order) return
        order = next
        haptic(V2HapticType.Tick)
    }

    private fun edgeSpeed(): Float {
        val speed = edgeScrollSpeed(fingerY, viewportTop, viewportBottom, edgeBandPx, edgeScrollMaxPx)
        // Past either end of the list there is nowhere further to take the row.
        val isAtEnd = if (speed < 0f) heldTop <= 0f else heldTop >= lastSlotTop(otherHeights(), gapPx)
        return if (isAtEnd) 0f else speed
    }

    /** Scrolls the page for as long as the finger rests near an edge, with the row staying under it. */
    private fun scrollNearEdge() {
        if (edgeScroll?.isActive == true || edgeSpeed() == 0f) return
        edgeScroll = scope.launch {
            var lastFrame = withFrameNanos { frame -> frame }
            while (heldRow != null) {
                val frame = withFrameNanos { frame -> frame }
                val step = edgeSpeed() * (frame - lastFrame) / NANOS_PER_SECOND
                lastFrame = frame
                val scrolled = -pageScroll.dispatchPostScroll(
                    consumed = Offset.Zero,
                    available = Offset(0f, -step),
                    source = NestedScrollSource.UserInput,
                ).y
                // The finger left the edge, or the page has no more to scroll.
                if (scrolled == 0f) return@launch
                holdAt(heldTop + scrolled)
            }
        }
    }
}
