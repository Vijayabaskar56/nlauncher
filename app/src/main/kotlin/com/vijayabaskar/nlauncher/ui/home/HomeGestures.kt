package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.SuspendingPointerInputModifierNode
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.settings.GestureAction
import com.vijayabaskar.nlauncher.settings.HomeGesture
import com.vijayabaskar.nlauncher.theme.HomeMetrics
import kotlin.math.abs
import kotlin.math.max

/**
 * Reports the home page gestures: a vertical drag past the threshold anywhere on the page, and a
 * double tap or long press on empty space. [gestures] are the actions that do something; a
 * gesture missing from it gets no detector. [accessibilityActions] are put on the page for
 * screen readers.
 *
 * When Swipe up opens Search and [onSwipeUpFollow] is given, an upward drag is reported
 * continuously as a 0..1 progress (with rubber-band overshoot past 1) and its release as a
 * commit/cancel decision, instead of firing once at the threshold. Every other gesture keeps its
 * configured threshold action.
 *
 * The vertical detector runs in the Main pass before the enclosing pager. It waits for the first
 * move past touch slop, then either claims the drag for a vertical gesture or returns without
 * consuming anything, leaving a sideways drag for the pager. Before claiming it consumes nothing,
 * so child taps and tile drags are untouched. A double tap or long press only starts on a down
 * no child consumed and that [isEmptySpace] accepts, and it never consumes that down, so a hosted
 * widget (whose view sees touches after the page) still gets its own taps. While [allowed] is
 * false (an item is lifted or dragged, edit mode, the resize frame) nothing fires, and a swipe
 * that is already following lets go as a cancel.
 */
internal fun Modifier.homePageGestures(
    gestures: Map<HomeGesture, GestureAction>,
    accessibilityActions: List<CustomAccessibilityAction>,
    onGesture: (HomeGesture, anchor: Offset?) -> Unit,
    onSwipeUpFollow: ((Float) -> Unit)? = null,
    onSwipeUpRelease: ((Boolean) -> Unit)? = null,
    isEmptySpace: (Offset) -> Boolean = { true },
    allowed: () -> Boolean = { true },
): Modifier = this
    .then(
        HomePageGesturesElement(
            gestures = gestures,
            onGesture = onGesture,
            onSwipeUpFollow = onSwipeUpFollow,
            onSwipeUpRelease = onSwipeUpRelease,
            isEmptySpace = isEmptySpace,
            allowed = allowed,
        ),
    )
    .semantics { customActions = accessibilityActions }

private data class HomePageGesturesElement(
    val gestures: Map<HomeGesture, GestureAction>,
    val onGesture: (HomeGesture, anchor: Offset?) -> Unit,
    val onSwipeUpFollow: ((Float) -> Unit)?,
    val onSwipeUpRelease: ((Boolean) -> Unit)?,
    val isEmptySpace: (Offset) -> Boolean,
    val allowed: () -> Boolean,
) : ModifierNodeElement<HomePageGesturesNode>() {
    override fun create() =
        HomePageGesturesNode(gestures, onGesture, onSwipeUpFollow, onSwipeUpRelease, isEmptySpace, allowed)

    override fun update(node: HomePageGesturesNode) =
        node.update(gestures, onGesture, onSwipeUpFollow, onSwipeUpRelease, isEmptySpace, allowed)

    override fun InspectorInfo.inspectableProperties() {
        name = "homePageGestures"
        properties["gestures"] = gestures.keys
    }
}

private class HomePageGesturesNode(
    gestures: Map<HomeGesture, GestureAction>,
    private var onGesture: (HomeGesture, anchor: Offset?) -> Unit,
    private var onSwipeUpFollow: ((Float) -> Unit)?,
    private var onSwipeUpRelease: ((Boolean) -> Unit)?,
    private var isEmptySpace: (Offset) -> Boolean,
    private var allowed: () -> Boolean,
) : DelegatingNode(), CompositionLocalConsumerModifierNode {
    private var gestures = activeGestureActions(gestures)
    private var dragDetector: DelegatableNode? = null
    private var tapDetector: DelegatableNode? = null

    init {
        install()
    }

    fun update(
        gestures: Map<HomeGesture, GestureAction>,
        onGesture: (HomeGesture, anchor: Offset?) -> Unit,
        onSwipeUpFollow: ((Float) -> Unit)?,
        onSwipeUpRelease: ((Boolean) -> Unit)?,
        isEmptySpace: (Offset) -> Boolean,
        allowed: () -> Boolean,
    ) {
        this.onGesture = onGesture
        this.onSwipeUpFollow = onSwipeUpFollow
        this.onSwipeUpRelease = onSwipeUpRelease
        this.isEmptySpace = isEmptySpace
        this.allowed = allowed
        val active = activeGestureActions(gestures)
        if (active == this.gestures) return
        uninstall()
        this.gestures = active
        install()
    }

    private fun install() {
        val actions = gestures
        val enabled = actions.keys
        val followsSwipeUp = onSwipeUpFollow != null && onSwipeUpRelease != null &&
            actions[HomeGesture.SwipeUp] == GestureAction.OpenSearch
        if (HomeGesture.SwipeUp in enabled || HomeGesture.PullDown in enabled) {
            dragDetector = delegate(SuspendingPointerInputModifierNode {
                val minVelocity = SwipeUpRule.CommitVelocityDpPerSec * density
                detectVerticalPageSwipe(
                    enabled = enabled,
                    followSwipeUp = followsSwipeUp,
                    minVelocityPxPerSec = minVelocity,
                    density = this,
                    allowed = { allowed() },
                    onGesture = { gesture, anchor -> fire(gesture, anchor) },
                    onFollow = { progress -> onSwipeUpFollow?.invoke(progress) },
                    onRelease = { commit -> onSwipeUpRelease?.invoke(commit) },
                )
            })
        }
        val doubleTap = HomeGesture.DoubleTap in enabled
        val longPress = HomeGesture.LongPress in enabled
        if (doubleTap || longPress) {
            tapDetector = delegate(SuspendingPointerInputModifierNode {
                detectEmptySpaceTaps(
                    doubleTap = doubleTap,
                    longPress = longPress,
                    startsHere = { position -> allowed() && isEmptySpace(position) },
                    allowed = { allowed() },
                ) { gesture, anchor -> fire(gesture, anchor) }
            })
        }
    }

    private fun uninstall() {
        dragDetector?.let(::undelegate)
        tapDetector?.let(::undelegate)
        dragDetector = null
        tapDetector = null
    }

    private fun fire(gesture: HomeGesture, anchor: Offset?) {
        when (gesture) {
            HomeGesture.SwipeUp, HomeGesture.PullDown ->
                currentValueOf(LocalHapticFeedback).performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
            HomeGesture.LongPress ->
                currentValueOf(LocalHapticFeedback).performHapticFeedback(HapticFeedbackType.LongPress)
            else -> Unit
        }
        onGesture(gesture, anchor)
    }

    private companion object {
        fun activeGestureActions(gestures: Map<HomeGesture, GestureAction>): Map<HomeGesture, GestureAction> =
            gestures.filterValues { action -> action != GestureAction.None }
    }
}

private suspend fun PointerInputScope.detectVerticalPageSwipe(
    enabled: Set<HomeGesture>,
    followSwipeUp: Boolean,
    minVelocityPxPerSec: Float,
    density: Density,
    allowed: () -> Boolean,
    onGesture: (HomeGesture, anchor: Offset?) -> Unit,
    onFollow: (Float) -> Unit,
    onRelease: (Boolean) -> Unit,
) {
    val threshold = with(density) { HomeMetrics.verticalSwipeThreshold.toPx() }
    val touchSlop = viewConfiguration.touchSlop
    awaitEachGesture {
        awaitDetectVerticalSwipe(
            threshold = threshold,
            touchSlop = touchSlop,
            enabled = enabled,
            followSwipeUp = followSwipeUp,
            minVelocityPxPerSec = minVelocityPxPerSec,
            allowed = allowed,
            onGesture = onGesture,
            onFollow = onFollow,
            onRelease = onRelease,
        )
    }
}

private suspend fun AwaitPointerEventScope.awaitDetectVerticalSwipe(
    threshold: Float,
    touchSlop: Float,
    enabled: Set<HomeGesture>,
    followSwipeUp: Boolean,
    minVelocityPxPerSec: Float,
    allowed: () -> Boolean,
    onGesture: (HomeGesture, anchor: Offset?) -> Unit,
    onFollow: (Float) -> Unit,
    onRelease: (Boolean) -> Unit,
) {
    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
    val tracker = VerticalSwipeTracker(threshold, enabled)
    tracker.onDown()
    val velocityTracker = VelocityTracker()
    velocityTracker.addPosition(down.uptimeMillis, down.position)
    var isClaimed = false
    var following = false
    var released = false
    var fedY = 0f
    var lastY = down.position.y
    val heightPx = size.height.toFloat()
    try {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Main)
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            velocityTracker.addPosition(change.uptimeMillis, change.position)
            lastY = change.position.y
            // A long press lifted an item under this finger: the drag owns it from here on.
            if (!allowed()) break
            if (!change.pressed) {
                if (following) {
                    released = true
                    val velocity = velocityTracker.calculateVelocity()
                    val upward = down.position.y - lastY
                    onRelease(
                        SwipeUpRule.shouldCommit(
                            upwardPx = upward,
                            heightPx = heightPx,
                            upwardVelocityPxPerSec = max(0f, -velocity.y),
                            minVelocityPxPerSec = minVelocityPxPerSec,
                        ),
                    )
                }
                break
            }
            if (!isClaimed) {
                if (change.isConsumed) break
                val travel = change.position - down.position
                if (travel.getDistance() <= touchSlop) continue
                // A mostly sideways drag belongs to the pager; leave it with no consumption.
                if (abs(travel.y) <= abs(travel.x)) break
                isClaimed = true
                change.consume()
                fedY = travel.y
                if (followSwipeUp && travel.y < 0f) {
                    following = true
                    onFollow(SwipeUpRule.progress(-travel.y, heightPx))
                } else {
                    tracker.onMove(fedY)?.let { gesture -> onGesture(gesture, down.position) }
                }
            } else {
                if (change.isConsumed) break
                change.consume()
                val totalY = change.position.y - down.position.y
                if (following) {
                    onFollow(SwipeUpRule.progress(max(0f, -totalY), heightPx))
                } else {
                    tracker.onMove(totalY - fedY)?.let { gesture -> onGesture(gesture, down.position) }
                }
                fedY = totalY
            }
        }
    } finally {
        // A consumed stream, lost pointer, Home press or node uninstall must never leave the
        // Search layer stuck half-open: a cancelled follow releases as a cancel.
        if (following && !released) onRelease(false)
    }
}

private suspend fun PointerInputScope.detectEmptySpaceTaps(
    doubleTap: Boolean,
    longPress: Boolean,
    startsHere: (Offset) -> Boolean,
    allowed: () -> Boolean,
    onGesture: (HomeGesture, anchor: Offset?) -> Unit,
) {
    val longPressTimeout = viewConfiguration.longPressTimeoutMillis
    val doubleTapTimeout = viewConfiguration.doubleTapTimeoutMillis
    awaitEachGesture {
        // Never consume this down: a hosted widget only sees touches after the page does.
        val down = awaitFirstDown(requireUnconsumed = true)
        if (!startsHere(down.position)) return@awaitEachGesture
        var cancelled = false
        val up = withTimeoutOrNull(longPressTimeout) {
            waitForUpOrCancellation().also { lifted -> if (lifted == null) cancelled = true }
        }
        if (cancelled) return@awaitEachGesture
        if (up == null) {
            if (longPress && allowed()) {
                onGesture(HomeGesture.LongPress, down.position)
                // The press is spent; swallow the rest so the release taps nothing below it.
                do {
                    val event = awaitPointerEvent()
                    event.changes.forEach { change -> change.consume() }
                } while (event.changes.any { change -> change.pressed })
            }
            return@awaitEachGesture
        }
        if (!doubleTap) return@awaitEachGesture
        val second = withTimeoutOrNull(doubleTapTimeout) { awaitFirstDown(requireUnconsumed = true) }
            ?: return@awaitEachGesture
        if (!startsHere(second.position)) return@awaitEachGesture
        val secondUp = waitForUpOrCancellation() ?: return@awaitEachGesture
        if (!allowed()) return@awaitEachGesture
        secondUp.consume()
        onGesture(HomeGesture.DoubleTap, second.position)
    }
}

/** One custom accessibility action per thing the gestures do, so none is reachable only by a gesture. */
@Composable
internal fun gestureAccessibilityActions(
    gestureActions: Map<HomeGesture, GestureAction>,
    onGesture: (HomeGesture, anchor: Offset?) -> Unit,
): List<CustomAccessibilityAction> {
    // Several gestures may share an action; a screen reader needs it once.
    val firstGestureForAction = gestureActions.entries.distinctBy { (_, action) -> action }
    val labels = firstGestureForAction.map { (_, action) -> stringResource(gestureActionLabel(action)) }
    return remember(firstGestureForAction, labels, onGesture) {
        firstGestureForAction.zip(labels) { (gesture, _), label ->
            CustomAccessibilityAction(label) {
                onGesture(gesture, null)
                true
            }
        }
    }
}

internal fun gestureActionLabel(action: GestureAction): Int = when (action) {
    GestureAction.None -> R.string.gesture_action_none
    GestureAction.Notifications -> R.string.gesture_action_notifications
    GestureAction.QuickSettings -> R.string.gesture_action_quick_settings
    GestureAction.LauncherSettings -> R.string.gesture_action_launcher_settings
    GestureAction.LockScreen -> R.string.gesture_action_lock_screen
    GestureAction.OpenSearch -> R.string.gesture_action_open_search
    GestureAction.HomeMenu -> R.string.gesture_action_home_menu
    GestureAction.PowerMenu -> R.string.gesture_action_power_menu
    GestureAction.Recents -> R.string.gesture_action_recents
    GestureAction.LaunchResult -> R.string.gesture_action_launch_result
    GestureAction.WidgetPanel -> R.string.gesture_action_widget_panel
}
