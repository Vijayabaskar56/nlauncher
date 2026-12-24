package com.vijayabaskar.nlauncher.ui

import android.content.Context
import android.content.res.Resources
import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2HapticType
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.animationsDisabled
import com.vijayabaskar.nlauncher.ui.components.performV2Haptic
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.sign

/** Whether a row is a favourite right now. Asked as a swipe starts and for TalkBack's menu, never while composing a row. */
@Stable
fun interface RowFavorites {
    fun isFavorite(result: LauncherResult): Boolean
}

/** The default knows no favourites, for previews and screenshot fixtures. */
val LocalRowFavorites = staticCompositionLocalOf { RowFavorites { false } }

/** Between the plate's glyph and its word. */
private val PlateGap = 10.dp

/** A longer word wraps, so it stays beside its glyph in the space the row leaves. */
private val PlateWordWidth = 76.dp

/** Lines of [PlateWordWidth] that fit a row's height. */
private const val PlateWordLines = 3

/**
 * Lets a finger slide the row in [content] aside to run one of its actions (see [rowSwipes]):
 * behind it a plate shows what letting go does, solid once it would. The action runs through
 * [LocalResultRowActions]; a contact with several numbers and no default asks which first, in
 * place, when a [NumberChoice] is there to hold the question. A row with no swipes is [content] and
 * nothing else.
 *
 * [content] is one layout. While it is aside it is drawn on [ground], and both are cut to [shape]:
 * give them the row's own background and its place in its card. At rest neither is drawn, and the
 * row costs one plain layout more.
 */
@Composable
internal fun RowSwipe(result: LauncherResult, ground: Color, shape: Shape, content: @Composable () -> Unit) {
    if (rowSwipes(result) == null) {
        content()
        return
    }
    val state = remember { RowSwipeState() }
    // Plain fields, read by the gesture when it needs them: a new result restarts nothing.
    state.result = result
    state.actions = LocalResultRowActions.current
    state.favorites = LocalRowFavorites.current
    state.numberChoice = LocalNumberChoice.current
    state.haptics = LocalHapticFeedback.current
    state.context = LocalContext.current
    val swipe = state.swipe.value
    val asking = state.asking.value
    val contact = (result as? ContactResult)?.contact
    val isResting = swipe == null && asking == null
    Layout(
        content = {
            content()
            val choice = state.numberChoice
            if (asking != null && contact != null && choice != null) {
                NumberChoiceRow(name = result.title, contact = contact, action = asking, shape = shape, choice = choice, asker = state)
            } else if (swipe != null) {
                SwipePlate(swipe = swipe, shape = shape)
                Spacer(Modifier.background(ground, shape))
            }
        },
        // The clip comes and goes after the gesture, whose node has to outlive it.
        modifier = if (isResting) state.gesture else state.gesture.clip(shape),
        measurePolicy = state.measurePolicy,
    )
}

/** One row's swipe. At rest it holds nothing but this. */
@Stable
internal class RowSwipeState {
    lateinit var result: LauncherResult
    lateinit var actions: ResultRowActions
    lateinit var favorites: RowFavorites
    lateinit var haptics: HapticFeedback
    lateinit var context: Context
    var numberChoice: NumberChoice? = null

    /** The swipe under way or springing back; null at rest. */
    val swipe = mutableStateOf<ActiveSwipe?>(null)

    /** The action waiting for a number to be picked. */
    val asking = mutableStateOf<ResultAction?>(null)

    val gesture: Modifier = Modifier.pointerInput(this) { detectRowSwipes(this@RowSwipeState) }

    /** The row, then either the number choice in its place, or the plate and the ground it slides over on. */
    val measurePolicy = MeasurePolicy { measurables, constraints ->
        val row = measurables[0].measure(constraints)
        val size = Constraints.fixed(row.width, row.height)
        val others = if (measurables.size > 1) measurables.drop(1).map { it.measure(size) } else emptyList()
        layout(row.width, row.height) {
            when (others.size) {
                0 -> row.place(0, 0)
                // Not placed, the row is out of sight, touch and semantics, but still gives the height.
                1 -> others[0].place(0, 0)
                else -> {
                    val aside: GraphicsLayerScope.() -> Unit = { translationX = swipe.value?.offsetPx?.floatValue ?: 0f }
                    others[0].place(0, 0)
                    others[1].placeWithLayer(0, 0, layerBlock = aside)
                    // The row is the first child, so it has to be lifted over the other two.
                    row.placeWithLayer(0, 0, zIndex = 1f, layerBlock = aside)
                }
            }
        }
    }

    /** The swipe a finger has just started, picking up one still springing back. */
    fun begin(): ActiveSwipe? {
        val sides = rowSwipes(result, favorites.isFavorite(result)) ?: return null
        val caught = swipe.value ?: return ActiveSwipe(sides).also { swipe.value = it }
        caught.settling?.cancel()
        // Asked again: the swipe it was springing back from may have starred the app.
        caught.sides.value = sides
        caught.isArmed.value = false
        return caught
    }

    /** Runs [action], or puts the question first when it needs a number. True when it asked. */
    fun runOrAsk(action: ResultAction): Boolean {
        val choice = numberChoice
        val needsNumber = action == ResultAction.Call || action == ResultAction.Message
        if (choice != null && needsNumber && (result as? ContactResult)?.contact?.asksWhichNumber == true) {
            choice.open(this)
            swipe.value = null
            asking.value = action
            return true
        }
        actions.run(result, action, null)
        return false
    }

    fun answer(action: ResultAction, number: String) {
        numberChoice?.cancel()
        actions.run(result, action, number)
    }
}

/** A row on its way out or back. Its offset is read only while drawing, so a move recomposes nothing. */
@Stable
internal class ActiveSwipe(sides: RowSwipes) {
    val sides = mutableStateOf(sides)

    /** How far aside the row is, in pixels; positive is to the right in any layout direction. */
    val offsetPx = mutableFloatStateOf(0f)
    val isToRight = mutableStateOf(true)
    val isArmed = mutableStateOf(false)
    var settling: Job? = null
}

private suspend fun PointerInputScope.detectRowSwipes(state: RowSwipeState) = try {
    coroutineScope {
        awaitEachGesture {
            // Before the row's own click takes the down, to see whether something above already has:
            // a list caught in mid-fling, the letter ring, or an open number choice.
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (down.isConsumed || state.asking.value != null) return@awaitEachGesture
            val claim = awaitSidewaysDrag(down) ?: return@awaitEachGesture
            val swipe = state.begin() ?: return@awaitEachGesture
            follow(state, swipe, down, claim, this@coroutineScope)
        }
    }
} finally {
    // The gesture was torn down (the row left, or the display changed): nothing is left to spring it back.
    state.swipe.value = null
}

/**
 * The move that made this drag a swipe, taken from the row's click and the list; null when it
 * turned out to be anything else. A consumed move is one something else has: a hold that opened
 * the row's menu keeps every move after it.
 */
private suspend fun AwaitPointerEventScope.awaitSidewaysDrag(down: PointerInputChange): PointerInputChange? {
    while (true) {
        val event = awaitPointerEvent()
        val change = event.changes.firstOrNull { it.id == down.id } ?: return null
        // The down again, on its way back up: the row's click consumed it, which is no move.
        if (change.changedToDownIgnoreConsumed()) continue
        if (change.isConsumed || !change.pressed || event.changes.count { it.pressed } > 1) return null
        val moved = change.position - down.position
        when (rowDrag(moved.x, moved.y, viewConfiguration.touchSlop)) {
            RowDrag.Undecided -> Unit
            RowDrag.Scroll -> return null
            RowDrag.Swipe -> {
                change.consume()
                return change
            }
        }
    }
}

/** Keeps the row under the finger until it lifts, then lets it go; [scope] outlives the gesture for the spring. */
private suspend fun AwaitPointerEventScope.follow(
    state: RowSwipeState,
    swipe: ActiveSwipe,
    down: PointerInputChange,
    claim: PointerInputChange,
    scope: CoroutineScope,
) {
    val caughtAt = swipe.offsetPx.floatValue / density
    val caughtDrag = rowSwipeDragAt(caughtAt, hasAction = swipe.sides.value.toward(right = caughtAt > 0f) != null)
    // Measured from where slop ended, so the row starts from rest instead of jumping the slop.
    val originX = down.position.x + (claim.position.x - down.position.x).sign * viewConfiguration.touchSlop
    fun dragAt(x: Float) = (x - originX) / density + caughtDrag

    val tracker = VelocityTracker()
    tracker.addPointerInputChange(down)
    tracker.addPointerInputChange(claim)
    var drag = dragAt(claim.position.x)
    moveTo(state, swipe, drag)
    while (true) {
        val event = awaitPointerEvent()
        val change = event.changes.firstOrNull { it.id == down.id }
        // The system taking the gesture for itself (Back from the edge, a call) lifts a consumed finger.
        val isCancelled = change == null || change.isConsumed
        event.changes.forEach(PointerInputChange::consume)
        if (change == null || isCancelled) {
            swipe.isArmed.value = false
            settle(state, swipe, velocityPx = 0f, scope)
            return
        }
        tracker.addPointerInputChange(change)
        if (!change.pressed) break
        drag = dragAt(change.position.x)
        moveTo(state, swipe, drag)
    }
    val action = swipe.sides.value.toward(swipe.isToRight.value)
    if (swipe.isArmed.value && action != null && state.runOrAsk(action)) return
    // The row may lag behind the finger, so it leaves the finger as much slower.
    val follows = rowSwipeTravel(drag + drag.sign, action != null) - rowSwipeTravel(drag, action != null)
    settle(state, swipe, velocityPx = tracker.calculateVelocity().x * follows * drag.sign, scope)
}

private fun AwaitPointerEventScope.moveTo(state: RowSwipeState, swipe: ActiveSwipe, drag: Float) {
    val isToRight = drag > 0f
    val hasAction = swipe.sides.value.toward(isToRight) != null
    val travel = rowSwipeTravel(drag, hasAction)
    val isArmed = isRowSwipeArmed(travel, hasAction)
    swipe.offsetPx.floatValue = travel * density
    swipe.isToRight.value = isToRight
    if (isArmed != swipe.isArmed.value) {
        swipe.isArmed.value = isArmed
        state.haptics.performV2Haptic(if (isArmed) V2HapticType.Threshold else V2HapticType.Tick)
    }
}

/** Springs the row back from where it is at the finger's speed; the next swipe may catch it on the way. */
private fun settle(state: RowSwipeState, swipe: ActiveSwipe, velocityPx: Float, scope: CoroutineScope) {
    val start = swipe.offsetPx.floatValue
    if (start == 0f || animationsDisabled(state.context)) {
        state.swipe.value = null
        return
    }
    swipe.settling = scope.launch {
        animate(
            initialValue = start,
            targetValue = 0f,
            initialVelocity = velocityPx,
            animationSpec = V2Motion.settle(visibilityThreshold = 1f),
        ) { value, _ ->
            // A flick back would carry it past rest and flash the other side's plate.
            swipe.offsetPx.floatValue = if (start > 0f) value.coerceAtLeast(0f) else value.coerceAtMost(0f)
        }
        state.swipe.value = null
    }
}

/** What letting go does, on the side the row leaves free: outlined on the way there, solid with its word once it is. */
@Composable
private fun SwipePlate(swipe: ActiveSwipe, shape: Shape) {
    val colors = LauncherTheme.colors
    val isToRight = swipe.isToRight.value
    val isArmed = swipe.isArmed.value
    val action = swipe.sides.value.toward(isToRight)
    val ink = if (isArmed) colors.onInverse else colors.text2
    Row(
        modifier = Modifier
            // The row's own menu offers the same action to TalkBack.
            .clearAndSetSemantics {}
            .background(if (isArmed) colors.inverse else colors.bg, shape)
            .then(if (isArmed) Modifier else Modifier.border(V2Spacing.hairline, colors.line, shape))
            .padding(horizontal = V2Spacing.pageRowPadding),
        // Physical sides: the plate shows where the row left, whichever way the text runs.
        horizontalArrangement = Arrangement.Absolute.spacedBy(PlateGap, if (isToRight) AbsoluteAlignment.Left else AbsoluteAlignment.Right),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (action == null) return@Row
        val word: @Composable () -> Unit = {
            Text(
                text = stringResource(action.label()),
                style = LauncherTheme.typography.chipLabelSelected,
                color = ink,
                textAlign = if (isToRight) TextAlign.Left else TextAlign.Right,
                maxLines = PlateWordLines,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = PlateWordWidth),
            )
        }
        if (isArmed && !isToRight) word()
        V2Icon(action.glyph(), V2Spacing.leadingGlyph, ink)
        if (isArmed && isToRight) word()
    }
}

/** The swipes on [result]'s row as entries for TalkBack's actions menu, one per number for a contact with several. */
internal fun rowSwipeAccessibilityActions(
    result: LauncherResult,
    favorites: RowFavorites,
    actions: ResultRowActions,
    resources: Resources,
): List<CustomAccessibilityAction> =
    rowSwipes(result, favorites.isFavorite(result))?.actions.orEmpty().entriesFor(result).map { entry ->
        CustomAccessibilityAction(entry.spokenTitle(resources)) {
            actions.run(result, entry.action, entry.number?.number)
            true
        }
    }
