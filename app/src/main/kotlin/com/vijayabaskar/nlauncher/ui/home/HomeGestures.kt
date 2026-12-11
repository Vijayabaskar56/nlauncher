package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScrollModifierNode
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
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
import androidx.compose.ui.util.fastFirstOrNull
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.settings.GestureAction
import com.vijayabaskar.nlauncher.settings.HomeGesture

/** How far past the list's top a pull goes before it counts. */
private val PullThreshold = 72.dp

/** How far sideways a swipe goes before it counts, measured when the finger lifts. */
private val SwipeThreshold = 96.dp

/**
 * Reports [gestures] on the list it is put on. Pull, double tap and long press get a detector only
 * when named, so one set to do nothing leaves the list's feel alone. A sideways drag is always
 * claimed, and fires only a swipe that is named: unclaimed, it would end as a tap on the row under
 * the finger and open it. [isAtTop] says whether the list rests at its top.
 *
 * Every detector runs after the list's children in the main pass and gives way to them: rows take
 * their tap and long press first, a widget that handles a touch keeps it, and the list's scroll
 * keeps any drag it claimed. [accessibilityActions] are put on the list for screen readers.
 */
internal fun Modifier.homeGestures(
    gestures: Set<HomeGesture>,
    isAtTop: () -> Boolean,
    accessibilityActions: List<CustomAccessibilityAction>,
    onGesture: (HomeGesture) -> Unit,
): Modifier = this
    .then(HomeGesturesElement(gestures, isAtTop, onGesture))
    .semantics { customActions = accessibilityActions }

/** One custom accessibility action per thing the gestures do, so none is reachable only by a gesture. */
@Composable
internal fun gestureAccessibilityActions(
    gestureActions: Map<HomeGesture, GestureAction>,
    onGesture: (HomeGesture) -> Unit,
): List<CustomAccessibilityAction> {
    // Several gestures may share an action; a screen reader needs it once.
    val firstGestureForAction = gestureActions.entries.distinctBy { (_, action) -> action }
    val labels = firstGestureForAction.map { (_, action) -> stringResource(gestureActionLabel(action)) }
    return remember(firstGestureForAction, labels, onGesture) {
        firstGestureForAction.zip(labels) { (gesture, _), label ->
            CustomAccessibilityAction(label) {
                onGesture(gesture)
                true
            }
        }
    }
}

private data class HomeGesturesElement(
    val gestures: Set<HomeGesture>,
    val isAtTop: () -> Boolean,
    val onGesture: (HomeGesture) -> Unit,
) : ModifierNodeElement<HomeGesturesNode>() {
    override fun create() = HomeGesturesNode(gestures, isAtTop, onGesture)

    override fun update(node: HomeGesturesNode) = node.update(gestures, isAtTop, onGesture)

    override fun InspectorInfo.inspectableProperties() {
        name = "homeGestures"
        properties["gestures"] = gestures
    }
}

private class HomeGesturesNode(
    private var gestures: Set<HomeGesture>,
    private var isAtTop: () -> Boolean,
    private var onGesture: (HomeGesture) -> Unit,
) : DelegatingNode(), CompositionLocalConsumerModifierNode {
    private var detectors: List<DelegatableNode> = emptyList()

    /** The pull the current drag may be, set when a finger goes down. */
    private var pull: PullDownTracker? = null

    private val pullConnection = object : NestedScrollConnection {
        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            val isPull = source == NestedScrollSource.UserInput && pull?.onScroll(consumed.y, available.y) == true
            if (isPull) fire(HomeGesture.PullDown)
            // Nothing is consumed, so the list still stretches under the finger as feedback.
            return Offset.Zero
        }
    }

    init {
        installDetectors()
    }

    fun update(gestures: Set<HomeGesture>, isAtTop: () -> Boolean, onGesture: (HomeGesture) -> Unit) {
        this.isAtTop = isAtTop
        this.onGesture = onGesture
        if (gestures == this.gestures) return
        this.gestures = gestures
        detectors.forEach(::undelegate)
        installDetectors()
    }

    private fun installDetectors() {
        val installed = mutableListOf<DelegatableNode>()
        if (HomeGesture.PullDown in gestures) {
            installed += delegate(SuspendingPointerInputModifierNode { trackPullStarts() })
            installed += delegate(nestedScrollModifierNode(pullConnection, dispatcher = null))
        }
        installed += delegate(SuspendingPointerInputModifierNode { detectSwipes() })
        if (HomeGesture.DoubleTap in gestures || HomeGesture.LongPress in gestures) {
            installed += delegate(SuspendingPointerInputModifierNode { detectEmptySpaceTaps() })
        }
        detectors = installed
    }

    /** Starts a new pull on every touch, noting whether the list was at its top. Consumes nothing. */
    private suspend fun PointerInputScope.trackPullStarts() {
        val thresholdPx = PullThreshold.toPx()
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            pull = PullDownTracker(thresholdPx).apply { onDown(isAtTop = isAtTop()) }
        }
    }

    /**
     * Claims a drag once it is clearly sideways and fires a named swipe when the finger lifts. Until then
     * it consumes nothing, so a row's tap and the list's scroll are untouched; once it claims, the
     * consumed moves cancel the row's press and keep the list from scrolling.
     */
    private suspend fun PointerInputScope.detectSwipes() {
        val thresholdPx = SwipeThreshold.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            if (!awaitSidewaysDrag(down)) return@awaitEachGesture
            // The list's drag picks a gesture back up on any move left unconsumed in its own pass, so
            // after the claim every move is consumed in the initial pass, before the children see it.
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.fastFirstOrNull { it.id == down.id } ?: break
                change.consume()
                if (!change.pressed) {
                    val travel = change.position - down.position
                    swipeFor(travel.x, thresholdPx)?.takeIf { it in gestures }?.let(::fire)
                    break
                }
            }
        }
    }

    /**
     * Follows the drag that started at [down] in the main pass, after the children, and consumes
     * the move that makes it clearly sideways. False when it ends, turns vertical, gains a second
     * finger, or a child consumed it first: the list's scroll, or a widget handling its own touch.
     */
    private suspend fun AwaitPointerEventScope.awaitSidewaysDrag(down: PointerInputChange): Boolean {
        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.fastFirstOrNull { it.id == down.id } ?: return false
            val isOtherGesture = event.changes.size > 1 || !change.pressed || change.isConsumed
            if (isOtherGesture) return false
            val travel = change.position - down.position
            when (classifyDrag(travel.x, travel.y, viewConfiguration.touchSlop)) {
                DragAxis.Undecided -> continue
                DragAxis.Other -> return false
                DragAxis.Horizontal -> {
                    change.consume()
                    return true
                }
            }
        }
    }

    /**
     * Double tap and long press on space no row covers. Rows and widgets consume their touch down
     * before this sees it, and this only starts on an unconsumed down, so a row's tap is never held
     * back waiting for a second tap.
     */
    private suspend fun PointerInputScope.detectEmptySpaceTaps() {
        detectTapGestures(
            onDoubleTap = if (HomeGesture.DoubleTap in gestures) { _ -> fire(HomeGesture.DoubleTap) } else null,
            onLongPress = if (HomeGesture.LongPress in gestures) { _ -> fire(HomeGesture.LongPress) } else null,
        )
    }

    private fun fire(gesture: HomeGesture) {
        val haptic = if (gesture == HomeGesture.LongPress) {
            HapticFeedbackType.LongPress
        } else {
            HapticFeedbackType.GestureThresholdActivate
        }
        currentValueOf(LocalHapticFeedback).performHapticFeedback(haptic)
        onGesture(gesture)
    }
}

internal fun gestureActionLabel(action: GestureAction): Int = when (action) {
    GestureAction.None -> R.string.gesture_action_none
    GestureAction.Notifications -> R.string.gesture_action_notifications
    GestureAction.QuickSettings -> R.string.gesture_action_quick_settings
    GestureAction.LauncherSettings -> R.string.gesture_action_launcher_settings
    GestureAction.LockScreen -> R.string.gesture_action_lock_screen
}
