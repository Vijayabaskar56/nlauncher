package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.SuspendingPointerInputModifierNode
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.positionChangedIgnoreConsumed
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.settings.GestureAction
import com.vijayabaskar.nlauncher.settings.HomeGesture
import com.vijayabaskar.nlauncher.ui.components.V2HapticType
import com.vijayabaskar.nlauncher.ui.components.performV2Haptic

/**
 * Reports the home page gestures: swipes, two-finger swipes and pinches anywhere on the page
 * (read by [HomeGestureRecognizer]), and a double tap or long press on empty space. [gestures] are
 * the actions that do something; a gesture missing from it gets no detector. [accessibilityActions]
 * are put on the page for screen readers. [pagerRoom] says which way the pager could still turn,
 * so a sideways swipe is taken only where paging cannot.
 *
 * When Swipe up opens Search and [onSwipeUpFollow] is given, an upward drag is reported
 * continuously as a 0..1 progress (with rubber-band overshoot past 1) and its release to
 * [onSwipeUpRelease] as a commit/cancel decision with the finger's speed, in full transitions a
 * second and negative on the way down, instead of firing once at the threshold.
 *
 * The swipe detector runs in the Main pass before the enclosing pager. Until the recognizer claims
 * a touch it consumes nothing, so child taps, tile drags and the pager's own swipe are untouched;
 * a child that consumes first keeps the touch. A double tap or long press only starts on a down no
 * child consumed and that [isEmptySpace] accepts for that gesture, and it never consumes that down, so a hosted
 * widget (whose view sees touches after the page) still gets its own taps. While [allowed] is
 * false (an item is lifted or dragged, edit mode, the resize frame) nothing fires, and a swipe
 * that is already following lets go as a cancel. A swipe from a screen edge, while one is set,
 * keeps a band of each such edge from Android's back gesture ([edgeSwipeBands]); [pxPerDp] sizes it.
 */
internal fun Modifier.homePageGestures(
    gestures: Map<HomeGesture, GestureAction>,
    pxPerDp: Float,
    accessibilityActions: List<CustomAccessibilityAction>,
    onGesture: (HomeGesture, anchor: Offset?) -> Unit,
    onSwipeUpFollow: ((Float) -> Unit)? = null,
    onSwipeUpRelease: ((commit: Boolean, speed: Float) -> Unit)? = null,
    isEmptySpace: (HomeGesture, Offset) -> Boolean = { _, _ -> true },
    allowed: () -> Boolean = { true },
    pagerRoom: () -> PagerRoom = { PagerRoom.None },
): Modifier {
    // One exclusion per edge: the modifier takes a single rectangle.
    val withBands = EDGE_GESTURES.filter { edge -> edge in gestures }.fold(this) { modifier, edge ->
        modifier.systemGestureExclusion { coordinates ->
            val band = edgeSwipeBands(setOf(edge), coordinates.size.width.toFloat(), coordinates.size.height.toFloat(), pxPerDp)
                .firstOrNull() ?: return@systemGestureExclusion Rect.Zero
            Rect(band.left, band.top, band.right, band.bottom)
        }
    }
    return withBands
        .then(
            HomePageGesturesElement(
                gestures = gestures,
                onGesture = onGesture,
                onSwipeUpFollow = onSwipeUpFollow,
                onSwipeUpRelease = onSwipeUpRelease,
                isEmptySpace = isEmptySpace,
                allowed = allowed,
                pagerRoom = pagerRoom,
            ),
        )
        .semantics { customActions = accessibilityActions }
}

private val EDGE_GESTURES = listOf(HomeGesture.SwipeFromLeftEdge, HomeGesture.SwipeFromRightEdge)

/** The gestures a touch on the page can make; the others (the Home button) arrive elsewhere. */
private val SWIPE_GESTURES = setOf(
    HomeGesture.SwipeUp,
    HomeGesture.PullDown,
    HomeGesture.EdgeSwipeLeft,
    HomeGesture.EdgeSwipeRight,
    HomeGesture.SwipeFromLeftEdge,
    HomeGesture.SwipeFromRightEdge,
    HomeGesture.TwoFingerSwipeDown,
    HomeGesture.TwoFingerSwipeUp,
    HomeGesture.PinchIn,
)

private data class HomePageGesturesElement(
    val gestures: Map<HomeGesture, GestureAction>,
    val onGesture: (HomeGesture, anchor: Offset?) -> Unit,
    val onSwipeUpFollow: ((Float) -> Unit)?,
    val onSwipeUpRelease: ((commit: Boolean, speed: Float) -> Unit)?,
    val isEmptySpace: (HomeGesture, Offset) -> Boolean,
    val allowed: () -> Boolean,
    val pagerRoom: () -> PagerRoom,
) : ModifierNodeElement<HomePageGesturesNode>() {
    override fun create() =
        HomePageGesturesNode(gestures, onGesture, onSwipeUpFollow, onSwipeUpRelease, isEmptySpace, allowed, pagerRoom)

    override fun update(node: HomePageGesturesNode) =
        node.update(gestures, onGesture, onSwipeUpFollow, onSwipeUpRelease, isEmptySpace, allowed, pagerRoom)

    override fun InspectorInfo.inspectableProperties() {
        name = "homePageGestures"
        properties["gestures"] = gestures.keys
    }
}

private class HomePageGesturesNode(
    gestures: Map<HomeGesture, GestureAction>,
    private var onGesture: (HomeGesture, anchor: Offset?) -> Unit,
    private var onSwipeUpFollow: ((Float) -> Unit)?,
    private var onSwipeUpRelease: ((commit: Boolean, speed: Float) -> Unit)?,
    private var isEmptySpace: (HomeGesture, Offset) -> Boolean,
    private var allowed: () -> Boolean,
    private var pagerRoom: () -> PagerRoom,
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
        onSwipeUpRelease: ((commit: Boolean, speed: Float) -> Unit)?,
        isEmptySpace: (HomeGesture, Offset) -> Boolean,
        allowed: () -> Boolean,
        pagerRoom: () -> PagerRoom,
    ) {
        this.onGesture = onGesture
        this.pagerRoom = pagerRoom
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
        val swipes = enabled.filterTo(mutableSetOf()) { gesture -> gesture in SWIPE_GESTURES }
        if (swipes.isNotEmpty()) {
            dragDetector = delegate(SuspendingPointerInputModifierNode {
                detectPageSwipes(
                    enabled = swipes,
                    followSwipeUp = followsSwipeUp,
                    // Search rises over the whole window, so the follow is measured against it,
                    // not against this node: the dock is far shorter than the transition.
                    followHeightPx = { currentValueOf(LocalWindowInfo).containerSize.height.toFloat() },
                    pagerRoom = { pagerRoom() },
                    allowed = { allowed() },
                    onGesture = { gesture, anchor -> fire(gesture, anchor) },
                    onFollow = { progress -> onSwipeUpFollow?.invoke(progress) },
                    onCommitPoint = { currentValueOf(LocalHapticFeedback).performV2Haptic(V2HapticType.Threshold) },
                    onRelease = { commit, speed -> onSwipeUpRelease?.invoke(commit, speed) },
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
                    startsHere = { gesture, position -> allowed() && isEmptySpace(gesture, position) },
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
            HomeGesture.LongPress -> currentValueOf(LocalHapticFeedback).performV2Haptic(V2HapticType.Lift)
            HomeGesture.DoubleTap, HomeGesture.HomeButton -> Unit
            else -> currentValueOf(LocalHapticFeedback).performV2Haptic(V2HapticType.Threshold)
        }
        onGesture(gesture, anchor)
    }

    private companion object {
        fun activeGestureActions(gestures: Map<HomeGesture, GestureAction>): Map<HomeGesture, GestureAction> =
            gestures.filterValues { action -> action != GestureAction.None }
    }
}

private suspend fun PointerInputScope.detectPageSwipes(
    enabled: Set<HomeGesture>,
    followSwipeUp: Boolean,
    followHeightPx: () -> Float,
    pagerRoom: () -> PagerRoom,
    allowed: () -> Boolean,
    onGesture: (HomeGesture, anchor: Offset?) -> Unit,
    onFollow: (Float) -> Unit,
    onCommitPoint: () -> Unit,
    onRelease: (commit: Boolean, speed: Float) -> Unit,
) {
    awaitEachGesture {
        val heightPx = followHeightPx().takeIf { height -> height > 0f } ?: size.height.toFloat()
        val recognizer = HomeGestureRecognizer(
            enabled = enabled,
            followsSwipeUp = followSwipeUp,
            pxPerDp = density,
            touchSlopPx = viewConfiguration.touchSlop,
            widthPx = size.width.toFloat(),
            heightPx = heightPx,
            pagerRoom = pagerRoom,
        )
        awaitPageSwipe(recognizer, heightPx, allowed, onGesture, onFollow, onCommitPoint, onRelease)
    }
}

/**
 * Feeds one touch to [recognizer] and does what each step asks. The anchor of a fired gesture is
 * where the first finger went down. [onCommitPoint] is told each time a followed swipe goes past the
 * height where letting go opens its target.
 */
private suspend fun AwaitPointerEventScope.awaitPageSwipe(
    recognizer: HomeGestureRecognizer,
    heightPx: Float,
    allowed: () -> Boolean,
    onGesture: (HomeGesture, anchor: Offset?) -> Unit,
    onFollow: (Float) -> Unit,
    onCommitPoint: () -> Unit,
    onRelease: (commit: Boolean, speed: Float) -> Unit,
) {
    var pastCommitPoint = false
    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
    recognizer.down(down.id.value, down.position.x, down.position.y, down.uptimeMillis)
    try {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Main)
            // A long press lifted an item under this finger: the drag owns it from here on.
            if (!allowed()) break
            // Until a Home gesture owns the touch, a child that consumed a move (a scrolling
            // widget, a tile drag) keeps it. A consumed down is only a tile noting a press: a
            // second finger landing on one must still reach a pinch or two-finger swipe.
            val childTookIt = event.changes.any { change -> change.isConsumed && !change.changedToDownIgnoreConsumed() }
            if (recognizer.isWatching && childTookIt) break
            var owned = false
            var letGo = false
            for (change in event.changes) {
                val id = change.id.value
                val x = change.position.x
                val y = change.position.y
                val step = when {
                    change.changedToDownIgnoreConsumed() -> recognizer.down(id, x, y, change.uptimeMillis)
                    change.changedToUpIgnoreConsumed() -> recognizer.up(id, x, y, change.uptimeMillis)
                    change.positionChangedIgnoreConsumed() -> recognizer.move(id, x, y, change.uptimeMillis)
                    else -> continue
                }
                when (step) {
                    GestureStep.Watch -> Unit
                    GestureStep.LetGo -> letGo = true
                    GestureStep.Own -> owned = true
                    is GestureStep.Fire -> {
                        owned = true
                        onGesture(step.gesture, down.position)
                    }
                    is GestureStep.Follow -> {
                        owned = true
                        val past = SwipeUpRule.isPastCommitPoint(step.upwardPx, heightPx)
                        if (past && !pastCommitPoint) onCommitPoint()
                        pastCommitPoint = past
                        onFollow(SwipeUpRule.progress(step.upwardPx, heightPx))
                    }
                    is GestureStep.EndFollow -> {
                        owned = true
                        onRelease(step.commit, step.upwardVelocityPx / heightPx)
                    }
                }
            }
            if (owned) event.changes.forEach { change -> change.consume() }
            if (letGo || event.changes.none { change -> change.pressed }) break
        }
    } finally {
        // A consumed stream, lost pointer, Home press or node uninstall must never leave the
        // Search layer stuck half-open: a cancelled follow releases as a cancel.
        if (recognizer.isFollowing) onRelease(false, 0f)
    }
}

private suspend fun PointerInputScope.detectEmptySpaceTaps(
    doubleTap: Boolean,
    longPress: Boolean,
    startsHere: (HomeGesture, Offset) -> Boolean,
    allowed: () -> Boolean,
    onGesture: (HomeGesture, anchor: Offset?) -> Unit,
) {
    val longPressTimeout = viewConfiguration.longPressTimeoutMillis
    val doubleTapTimeout = viewConfiguration.doubleTapTimeoutMillis
    awaitEachGesture {
        // Never consume this down: a hosted widget only sees touches after the page does.
        val down = awaitFirstDown(requireUnconsumed = true)
        val mayLongPress = longPress && startsHere(HomeGesture.LongPress, down.position)
        val mayDoubleTap = doubleTap && startsHere(HomeGesture.DoubleTap, down.position)
        if (!mayLongPress && !mayDoubleTap) return@awaitEachGesture
        var cancelled = false
        val up = withTimeoutOrNull(longPressTimeout) {
            waitForUpOrCancellation().also { lifted -> if (lifted == null) cancelled = true }
        }
        if (cancelled) return@awaitEachGesture
        if (up == null) {
            if (mayLongPress && allowed()) {
                onGesture(HomeGesture.LongPress, down.position)
                // The press is spent; swallow the rest so the release taps nothing below it.
                do {
                    val event = awaitPointerEvent()
                    event.changes.forEach { change -> change.consume() }
                } while (event.changes.any { change -> change.pressed })
            }
            return@awaitEachGesture
        }
        if (!mayDoubleTap) return@awaitEachGesture
        val second = withTimeoutOrNull(doubleTapTimeout) { awaitFirstDown(requireUnconsumed = true) }
            ?: return@awaitEachGesture
        if (!startsHere(HomeGesture.DoubleTap, second.position)) return@awaitEachGesture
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
    GestureAction.OpenSearchKeyboardHidden -> R.string.gesture_action_open_search_keyboard_hidden
    GestureAction.TagManager -> R.string.gesture_action_tag_manager
    GestureAction.WidgetPicker -> R.string.gesture_action_widget_picker
}
