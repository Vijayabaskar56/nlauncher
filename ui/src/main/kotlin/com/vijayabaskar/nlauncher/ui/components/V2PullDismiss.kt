package com.vijayabaskar.nlauncher.ui.components

import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.V2Motion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.max

/**
 * Whether a released downward pull closes its surface: a downward fling faster than
 * [flingThresholdPxPerSecond], or a pull past [distancePx] (by default [fraction] of [extentPx])
 * that was not flicked back up. Nothing closes without a pull, so a fling that merely reaches the
 * top of a list never does.
 */
fun shouldDismissPull(
    offsetPx: Float,
    extentPx: Float,
    velocityPxPerSecond: Float,
    flingThresholdPxPerSecond: Float,
    fraction: Float = DismissFraction,
    distancePx: Float = extentPx * fraction,
): Boolean {
    if (offsetPx <= 0f) return false
    if (velocityPxPerSecond > flingThresholdPxPerSecond) return true
    if (velocityPxPerSecond < -flingThresholdPxPerSecond) return false
    return extentPx > 0f && offsetPx > distancePx
}

/**
 * How far a pull must go to close: [fraction] of the surface, but no more than half the room the
 * finger has below where it went down, so a pull that starts near the bottom edge (Search's
 * field) can still close without a fling. Never less than [minPullPx], so the pull is deliberate.
 */
fun pullDistanceToDismiss(
    extentPx: Float,
    roomBelowPx: Float,
    minPullPx: Float,
    fraction: Float = DismissFraction,
): Float {
    val share = extentPx * fraction
    val reachable = (roomBelowPx * RoomBelowShare).coerceAtLeast(minPullPx)
    return minOf(share, reachable)
}

/** Pulling a surface down past this share of its height closes it. */
private const val DismissFraction = 0.2f

/**
 * A downward fling this fast closes a surface whatever the distance. At 110 dp a second a slow scroll
 * that ran out at the top closed the sheet; this needs a deliberate flick.
 */
private val DismissVelocityPerSecond = 700.dp

/** The share of the room below the finger that a pull started low has to cover. */
private const val RoomBelowShare = 0.5f

/** The shortest pull that closes a surface without a fling. */
internal val MinDismissPull = 32.dp

/**
 * How far a surface has been pulled down by the finger, in pixels, and the spring that returns
 * it. Read [offsetPx] only in layout or draw lambdas so following the finger never recomposes.
 * [extentPx] is the distance that counts as a full pull (a sheet's height, a screen's height).
 * With a [growth] the finger makes the surface taller or shorter before it pulls it away.
 */
@Stable
class V2PullDismissState internal constructor(private val growth: V2SheetGrowth?) {
    constructor() : this(growth = null)

    private val offset = mutableFloatStateOf(0f)
    private var settleJob: Job? = null
    private var pastDismissDistance = false

    /** The current downward pull in pixels, never negative. */
    val offsetPx: Float get() = offset.floatValue

    /** The distance a full pull covers; set from the surface's measured height. */
    var extentPx by mutableFloatStateOf(0f)

    /**
     * How much room the finger had below where the current direct drag went down; unbounded for
     * a pull handed over by a scrolling child. Never read in composition.
     */
    var roomBelowPx: Float = Float.POSITIVE_INFINITY

    /**
     * How fast the finger was moving, in pixels a second (positive is down), when it let go of the
     * pull that is closing the surface, so the exit can carry on at that speed. 0 for a close that
     * no pull started, and again once the pull is [reset] or springs back.
     */
    var releaseVelocityPx: Float = 0f
        internal set

    /** The pull as a share of [extentPx], 0 at rest and 1 at a full pull. */
    val fraction: Float get() = if (extentPx <= 0f) 0f else (offsetPx / extentPx).coerceIn(0f, 1f)

    /** Whether a drag up has something to move before what is inside scrolls. */
    internal val canRise: Boolean get() = offsetPx > 0f || growth?.canGrow == true

    /** Whether letting go now has something to decide: close, or settle at a height. */
    internal val isHeld: Boolean get() = offsetPx > 0f || growth?.gaveWay == true || growth?.isBetween == true

    /** Moves the pull by [deltaPx] (positive is down) and returns the part it used. */
    fun pull(deltaPx: Float): Float {
        // Down, the surface gives up its extra height before it moves; up, it comes back to rest before it grows.
        val shrunk = if (deltaPx > 0f) growth?.drag(deltaPx) ?: 0f else 0f
        val before = offset.floatValue
        val after = max(0f, before + deltaPx - shrunk)
        offset.floatValue = after
        val moved = shrunk + after - before
        return if (deltaPx < 0f) moved + (growth?.drag(deltaPx - moved) ?: 0f) else moved
    }

    /** Draws the surface down by [share] of its height, for a Back swipe. */
    internal fun follow(share: Float) {
        cancelSettle()
        offset.floatValue = share * extentPx
    }

    /** Whether letting go at [velocityPx] closes the surface: see [shouldDismissPull]. A flick down closes it at any height. */
    internal fun closesAt(velocityPx: Float, flingPx: Float, distancePx: Float): Boolean =
        (growth?.gaveWay == true && velocityPx > flingPx) ||
            shouldDismissPull(offsetPx, extentPx, velocityPx, flingPx, distancePx = distancePx)

    /**
     * Whether the last move took the pull past [distancePx], where letting go starts to close. True
     * once per crossing; coming back under the distance arms it again.
     */
    internal fun crossesDismissDistance(distancePx: Float): Boolean {
        val wasPast = pastDismissDistance
        pastDismissDistance = extentPx > 0f && offset.floatValue > distancePx
        return pastDismissDistance && !wasPast
    }

    /** Stops a running return spring so a new drag or a close owns the offset. */
    fun cancelSettle() {
        growth?.cancelSettle()
        settleJob?.cancel()
        settleJob = null
    }

    /**
     * Settles the pull back to rest from [velocityPx], the speed in pixels a second it was let go at;
     * snaps when [disabled]. Cancelled by the next drag. A speed past [flingPx] also picks which height
     * a surface that grows settles at.
     */
    fun settle(scope: CoroutineScope, disabled: Boolean, velocityPx: Float = 0f, flingPx: Float = Float.POSITIVE_INFINITY) {
        cancelSettle()
        growth?.settle(scope, disabled, velocityPx, flingPx)
        releaseVelocityPx = 0f
        val start = offset.floatValue
        if (disabled || start == 0f) {
            offset.floatValue = 0f
            return
        }
        settleJob = scope.launch {
            animate(
                initialValue = start,
                targetValue = 0f,
                initialVelocity = velocityPx,
                animationSpec = V2Motion.settle(visibilityThreshold = 1f),
            ) { value, _ ->
                // A fast flick up would carry it past rest and open a gap under the surface.
                offset.floatValue = max(0f, value)
            }
        }
    }

    /** Drops the pull without animating, for a surface that has closed. */
    fun reset() {
        cancelSettle()
        growth?.reset()
        releaseVelocityPx = 0f
        pastDismissDistance = false
        offset.floatValue = 0f
    }
}

/**
 * Hands a scrolling child's leftover downward drag to [state] once the child is at its top, takes
 * it back first when the finger reverses, and decides close or return on the fling. Only touch
 * scrolling pulls: a fling that runs into the top does not, which is how a sheet avoids closing
 * when a list is flung back up. Downward leftover is all used here, so an enclosing surface
 * that also pulls (Search behind a sheet) never moves with this one.
 */
internal class V2PullDismissConnection(
    private val state: V2PullDismissState,
    private val isEnabled: () -> Boolean,
    private val onPulled: () -> Unit,
    private val onRelease: (velocityPxPerSecond: Float) -> Unit,
) : NestedScrollConnection {
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (!isEnabled() || source != NestedScrollSource.UserInput) return Offset.Zero
        if (available.y >= 0f || !state.canRise) return Offset.Zero
        state.cancelSettle()
        val used = state.pull(available.y)
        onPulled()
        return Offset(0f, used)
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (!isEnabled() || source != NestedScrollSource.UserInput || available.y <= 0f) return Offset.Zero
        state.cancelSettle()
        if (state.offsetPx <= 0f) state.roomBelowPx = Float.POSITIVE_INFINITY
        state.pull(available.y)
        onPulled()
        return Offset(0f, available.y)
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (!isEnabled() || !state.isHeld) return Velocity.Zero
        onRelease(available.y)
        return available
    }
}

/**
 * Lets the user close a surface by pulling it down from anywhere on it. Scrolling children hand
 * over through nested scroll once they are at their top; areas that do not scroll are dragged
 * directly. The caller draws the pull from [state] (an offset, a scrim fade) and closes in
 * [onDismiss], where [V2PullDismissState.releaseVelocityPx] is the speed to leave at; a pull that
 * does not pass [shouldDismissPull] settles back from the finger's speed. One haptic tells the
 * finger that letting go now closes, each time the pull goes past that distance. [canPull] is asked
 * outside composition, for conditions that change every frame (a surface still animating in).
 * With [shortPullNearBottom], a direct drag that starts near the bottom edge closes on a shorter
 * pull ([pullDistanceToDismiss]); the fling speed that closes stays the same.
 */
@Composable
fun Modifier.v2PullToDismiss(
    state: V2PullDismissState,
    onDismiss: () -> Unit,
    enabled: Boolean = true,
    canPull: () -> Boolean = { true },
    onDragStarted: () -> Unit = {},
    shortPullNearBottom: Boolean = false,
): Modifier {
    val scope = rememberCoroutineScope()
    val disabled = rememberAnimationsDisabled()
    val currentEnabled by rememberUpdatedState(enabled)
    val currentCanPull by rememberUpdatedState(canPull)
    val currentDisabled by rememberUpdatedState(disabled)
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val currentOnDragStarted by rememberUpdatedState(onDragStarted)
    val flingThresholdPx = with(LocalDensity.current) { DismissVelocityPerSecond.toPx() }
    val minPullPx = with(LocalDensity.current) { MinDismissPull.toPx() }
    val currentShortPull by rememberUpdatedState(shortPullNearBottom)
    val haptics = LocalHapticFeedback.current
    val dismissDistance = remember(state, minPullPx) {
        {
            val roomBelow = if (currentShortPull) state.roomBelowPx else Float.POSITIVE_INFINITY
            pullDistanceToDismiss(state.extentPx, roomBelow, minPullPx)
        }
    }
    val pulled = remember(state, dismissDistance, haptics) {
        {
            if (state.crossesDismissDistance(dismissDistance())) haptics.performV2Haptic(V2HapticType.Threshold)
        }
    }
    val release = remember(state, scope, flingThresholdPx, dismissDistance) {
        { velocity: Float ->
            state.cancelSettle()
            val distance = dismissDistance()
            state.roomBelowPx = Float.POSITIVE_INFINITY
            if (state.closesAt(velocity, flingPx = flingThresholdPx, distancePx = distance)) {
                state.releaseVelocityPx = velocity
                currentOnDismiss()
            } else {
                state.settle(scope, currentDisabled, velocity, flingThresholdPx)
            }
        }
    }
    val connection = remember(state, pulled, release) {
        V2PullDismissConnection(
            state = state,
            isEnabled = { currentEnabled && (state.offsetPx > 0f || currentCanPull()) },
            onPulled = pulled,
            onRelease = release,
        )
    }
    val dragState = rememberDraggableState { delta ->
        if (currentEnabled && (state.offsetPx > 0f || currentCanPull())) {
            state.pull(delta)
            pulled()
        }
    }
    return this
        .nestedScroll(connection)
        .draggable(
            state = dragState,
            orientation = Orientation.Vertical,
            enabled = enabled,
            onDragStarted = { start ->
                state.cancelSettle()
                state.roomBelowPx = state.extentPx - start.y
                currentOnDragStarted()
            },
            onDragStopped = { velocity -> if (state.isHeld) release(velocity) },
        )
}
