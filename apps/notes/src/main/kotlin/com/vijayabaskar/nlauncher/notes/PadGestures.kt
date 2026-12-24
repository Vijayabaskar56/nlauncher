package com.vijayabaskar.nlauncher.notes

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import com.vijayabaskar.nlauncher.notes.pad.PadMove
import com.vijayabaskar.nlauncher.notes.pad.PadState
import com.vijayabaskar.nlauncher.notes.pad.Spot
import com.vijayabaskar.nlauncher.notes.pad.TEAR_DISTANCE
import com.vijayabaskar.nlauncher.notes.pad.Touch
import com.vijayabaskar.nlauncher.notes.pad.Turn
import com.vijayabaskar.nlauncher.notes.pad.draggedByCorner
import com.vijayabaskar.nlauncher.notes.pad.draggedSideways
import com.vijayabaskar.nlauncher.notes.pad.padMove
import com.vijayabaskar.nlauncher.notes.pad.pinched
import com.vijayabaskar.nlauncher.notes.pad.startsAnother
import com.vijayabaskar.nlauncher.notes.pad.turnsWhenCaught
import com.vijayabaskar.nlauncher.notes.pad.turnsWhenLetGo
import com.vijayabaskar.nlauncher.ui.components.V2HapticType
import com.vijayabaskar.nlauncher.ui.components.performV2Haptic

/** What a finger may do to the pad now. */
internal class PadRules(
    val canPull: Boolean,
    val canTurn: Boolean,
    val canPinch: Boolean,
    val hasNext: Boolean,
    val hasPrevious: Boolean,
    val scale: Float,
)

/**
 * One finger, one job: it pulls, turns, or is left to the words, and two always change the text size. It looks at
 * a finger before the words do, and takes it from them once it knows it is the pad's. A move may land another page
 * first, so [rules] are asked for anew each time. A finger that [isTaken] is left alone from the start.
 */
@Composable
internal fun Modifier.padGestures(
    state: PadState,
    haptic: HapticFeedback,
    rules: () -> PadRules,
    isTaken: (Offset) -> Boolean,
    strip: Dp,
    tearZone: Dp,
    corner: Size,
    onPinch: (Float) -> Unit,
    onPinched: (Float) -> Unit,
): Modifier {
    val currentRules by rememberUpdatedState(rules)
    val currentIsTaken by rememberUpdatedState(isTaken)
    val currentOnPinch by rememberUpdatedState(onPinch)
    val currentOnPinched by rememberUpdatedState(onPinched)
    return pointerInput(state, haptic) {
        awaitEachGesture {
            fun spot(offset: Offset) = Spot(offset.x.toDp().value, offset.y.toDp().value)
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (currentIsTaken(down.position)) return@awaitEachGesture
            val start = spot(down.position)
            val height = size.height.toDp().value
            val slop = viewConfiguration.touchSlop.toDp().value
            var touch = when {
                start.y < strip.value -> Touch.Strip
                start.y < tearZone.value -> Touch.Edge
                currentRules().hasNext && start.x > size.width.toDp().value - corner.width && start.y > height - corner.height -> Touch.Corner
                else -> Touch.Page
            }
            // The foot's buttons land a page that is still turning, so they are left alone.
            var isCaught = (touch == Touch.Corner || start.y < height - corner.height) && state.catch()
            // Until the finger shows whether it came for the caught page or for the next one.
            var mayStartAnother = isCaught && state.isGoingOn
            if (isCaught && touch != Touch.Corner) touch = Touch.Page
            var move = if (isCaught) PadMove.Turn else PadMove.Undecided
            var byCorner = isCaught || touch == Touch.Corner
            val from = state.corner
            val turnedTo = state.turn
            if (isCaught) down.consume()
            val speed = VelocityTracker()
            speed.addPointerInputChange(down)
            // The page starts lower than the pad.
            val top = height - state.paper.height
            var holes = 0
            var isOver = false
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (event.changes.count { it.pressed } > 1 && currentRules().canPinch) {
                        when (move) {
                            PadMove.Turn -> state.settle(goesOn = false)
                            PadMove.Pull -> state.release(tears = false)
                            else -> Unit
                        }
                        pinch(event, state, currentRules().scale, currentOnPinch, currentOnPinched)
                        break
                    }
                    val change = event.changes.find { it.id == down.id } ?: event.changes.first()
                    val moved = spot(change.position) - start
                    if (change.changedToUpIgnoreConsumed() || change.id != down.id) {
                        if (move == PadMove.Stopped) change.consume()
                        if (move != PadMove.Turn && move != PadMove.Pull) break
                        // A touch the system took away comes as one already used.
                        val isLost = change.isConsumed
                        change.consume()
                        val pace = speed.calculateVelocity().let { velocity: Velocity -> spot(Offset(velocity.x, velocity.y)) }
                        when {
                            move == PadMove.Pull -> {
                                val tears = !isLost && moved.y >= TEAR_DISTANCE
                                state.release(tears)
                            }
                            isCaught -> {
                                val isTap = moved.length < slop
                                val goesOver = if (isTap) turnedTo != Turn.Previous else state.paper.turnsWhenCaught(state.corner, pace)
                                // A page coming back is there when it does not go over.
                                state.settle(goesOn = if (state.turn == Turn.Previous) !goesOver else goesOver && state.turn == Turn.Next)
                                // Another tap on the corner is for the next page.
                                if (isTap && mayStartAnother && touch == Touch.Corner && turnedTo == Turn.Next) state.turn(Turn.Next)
                            }
                            else -> state.settle(goesOn = !isLost && turnsWhenLetGo(state.turn ?: Turn.Last, byCorner, moved, pace))
                        }
                        break
                    }
                    speed.addPointerInputChange(change)
                    val isHeld = change.uptimeMillis - down.uptimeMillis >= viewConfiguration.longPressTimeoutMillis
                    if (mayStartAnother && moved.length >= slop) {
                        mayStartAnother = false
                        if (!isHeld && turnedTo != null && startsAnother(turnedTo, touch, moved)) {
                            state.land()
                            isCaught = false
                            move = PadMove.Undecided
                        }
                    }
                    if (move == PadMove.Undecided) {
                        move = currentRules().let { rules -> padMove(touch, moved, slop, isHeld, rules.canPull, rules.canTurn) }
                        if (move == PadMove.Pull || move == PadMove.Turn) state.finish()
                        if (move == PadMove.Turn) {
                            val isBack = touch != Touch.Corner && moved.x > 0
                            val turn = if (isBack) Turn.Previous else if (currentRules().hasNext) Turn.Next else Turn.Last
                            byCorner = touch == Touch.Corner && turn == Turn.Next
                            // With no page before it the finger does nothing. The words would take it for a cursor drag, and start writing.
                            if (isBack && !currentRules().hasPrevious) move = PadMove.Stopped else state.drag(turn, state.restOf(turn))
                        }
                        // The words have it now. A second finger may still come to zoom, unless the first is selecting.
                        if (move == PadMove.Other && isHeld) break
                    }
                    when (move) {
                        PadMove.Pull -> {
                            val wasReady = state.isReady
                            state.pullTo(moved.y)
                            val torn = state.tornHoles
                            if (state.isReady && !wasReady) haptic.performV2Haptic(V2HapticType.Threshold) else if (torn > holes) haptic.performV2Haptic(V2HapticType.Tick)
                            holes = torn
                            change.consume()
                        }
                        PadMove.Turn -> state.turn?.let { turn ->
                            val rest = if (isCaught) from else state.restOf(turn)
                            val under = start - Spot(0f, top)
                            state.drag(turn, if (byCorner) state.paper.draggedByCorner(rest, under, moved) else state.paper.draggedSideways(turn, moved.x))
                            change.consume()
                        }
                        PadMove.Stopped -> change.consume()
                        else -> Unit
                    }
                }
                isOver = true
            } finally {
                // The screen went away under the finger.
                if (!isOver) state.reset()
            }
        }
    }
}

/** Two fingers change the text size until one of them lifts. */
private suspend fun AwaitPointerEventScope.pinch(first: PointerEvent, state: PadState, scale: Float, onPinch: (Float) -> Unit, onPinched: (Float) -> Unit) {
    val (one, other) = first.changes.filter { it.pressed }.map { it.id }
    val from = (first.changes.first { it.id == one }.position - first.changes.first { it.id == other }.position).getDistance()
    first.changes.forEach { it.consume() }
    state.pinch = scale
    try {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            event.changes.forEach { it.consume() }
            val a = event.changes.find { it.id == one && it.pressed } ?: break
            val b = event.changes.find { it.id == other && it.pressed } ?: break
            val next = pinched(scale, from, (a.position - b.position).getDistance())
            if (next != state.pinch) {
                state.pinch = next
                onPinch(next)
            }
        }
    } finally {
        state.pinch?.let(onPinched)
        state.pinch = null
    }
}
