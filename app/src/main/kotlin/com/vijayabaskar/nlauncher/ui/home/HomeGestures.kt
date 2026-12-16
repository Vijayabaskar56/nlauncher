package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.SuspendingPointerInputModifierNode
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.settings.GestureAction
import com.vijayabaskar.nlauncher.settings.HomeGesture
import kotlin.math.abs

/** How far a vertical drag goes before it fires its gesture. */
private val VerticalSwipeThreshold = 72.dp

/**
 * Reports the home page gestures: a vertical drag past the threshold anywhere on the page, and a
 * double tap or long press on empty space. [gestures] are the actions that do something; a
 * gesture missing from it gets no detector. [accessibilityActions] are put on the page for
 * screen readers.
 *
 * The vertical detector runs in the Main pass before the enclosing pager. It waits for the first
 * move past touch slop, then either claims the drag for a vertical gesture or returns without
 * consuming anything, leaving a sideways drag for the pager. Before claiming it consumes nothing,
 * so child taps and tile drags are untouched. An empty-space tap only starts on a down no child
 * consumed, so a tap on a tile never triggers the page's double tap or long press.
 */
internal fun Modifier.homePageGestures(
    gestures: Map<HomeGesture, GestureAction>,
    accessibilityActions: List<CustomAccessibilityAction>,
    onGesture: (HomeGesture, anchor: Offset?) -> Unit,
): Modifier = this
    .then(HomePageGesturesElement(gestures, onGesture))
    .semantics { customActions = accessibilityActions }

private data class HomePageGesturesElement(
    val gestures: Map<HomeGesture, GestureAction>,
    val onGesture: (HomeGesture, anchor: Offset?) -> Unit,
) : ModifierNodeElement<HomePageGesturesNode>() {
    override fun create() = HomePageGesturesNode(gestures, onGesture)

    override fun update(node: HomePageGesturesNode) = node.update(gestures, onGesture)

    override fun InspectorInfo.inspectableProperties() {
        name = "homePageGestures"
        properties["gestures"] = gestures.keys
    }
}

private class HomePageGesturesNode(
    gestures: Map<HomeGesture, GestureAction>,
    private var onGesture: (HomeGesture, anchor: Offset?) -> Unit,
) : DelegatingNode(), CompositionLocalConsumerModifierNode {
    private var gestures = activeGestures(gestures)
    private var dragDetector: DelegatableNode? = null
    private var tapDetector: DelegatableNode? = null

    init {
        install()
    }

    fun update(gestures: Map<HomeGesture, GestureAction>, onGesture: (HomeGesture, anchor: Offset?) -> Unit) {
        this.onGesture = onGesture
        val active = activeGestures(gestures)
        if (active == this.gestures) return
        uninstall()
        this.gestures = active
        install()
    }

    private fun install() {
        val enabled = gestures
        if (HomeGesture.SwipeUp in enabled || HomeGesture.PullDown in enabled) {
            dragDetector = delegate(SuspendingPointerInputModifierNode {
                detectVerticalPageSwipe(enabled) { gesture, anchor -> fire(gesture, anchor) }
            })
        }
        val doubleTap = HomeGesture.DoubleTap in enabled
        val longPress = HomeGesture.LongPress in enabled
        if (doubleTap || longPress) {
            tapDetector = delegate(SuspendingPointerInputModifierNode {
                detectEmptySpaceTaps(doubleTap, longPress) { gesture, anchor -> fire(gesture, anchor) }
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
        fun activeGestures(gestures: Map<HomeGesture, GestureAction>): Set<HomeGesture> =
            gestures.filterValues { action -> action != GestureAction.None }.keys
    }
}

private suspend fun PointerInputScope.detectVerticalPageSwipe(
    enabled: Set<HomeGesture>,
    onGesture: (HomeGesture, anchor: Offset?) -> Unit,
) {
    val threshold = VerticalSwipeThreshold.toPx()
    val touchSlop = viewConfiguration.touchSlop
    awaitEachGesture {
        awaitDetectVerticalSwipe(threshold, touchSlop, enabled, onGesture)
    }
}

private suspend fun AwaitPointerEventScope.awaitDetectVerticalSwipe(
    threshold: Float,
    touchSlop: Float,
    enabled: Set<HomeGesture>,
    onGesture: (HomeGesture, anchor: Offset?) -> Unit,
) {
    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
    val tracker = VerticalSwipeTracker(threshold, enabled)
    tracker.onDown()
    var isClaimed = false
    var fedY = 0f
    while (true) {
        val event = awaitPointerEvent(PointerEventPass.Main)
        val change = event.changes.firstOrNull { it.id == down.id } ?: break
        if (!change.pressed) break
        if (!isClaimed) {
            if (change.isConsumed) break
            val travel = change.position - down.position
            if (travel.getDistance() <= touchSlop) continue
            // A mostly sideways drag belongs to the pager; leave it with no consumption.
            if (abs(travel.y) <= abs(travel.x)) break
            isClaimed = true
            change.consume()
            fedY = travel.y
            tracker.onMove(fedY)?.let { gesture -> onGesture(gesture, down.position) }
        } else {
            if (change.isConsumed) break
            change.consume()
            val totalY = change.position.y - down.position.y
            tracker.onMove(totalY - fedY)?.let { gesture -> onGesture(gesture, down.position) }
            fedY = totalY
        }
    }
}

private suspend fun PointerInputScope.detectEmptySpaceTaps(
    doubleTap: Boolean,
    longPress: Boolean,
    onGesture: (HomeGesture, anchor: Offset?) -> Unit,
) {
    detectTapGestures(
        onDoubleTap = if (doubleTap) { offset -> onGesture(HomeGesture.DoubleTap, offset) } else null,
        onLongPress = if (longPress) { offset -> onGesture(HomeGesture.LongPress, offset) } else null,
    )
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
}
