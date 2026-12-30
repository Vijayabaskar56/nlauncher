package com.vijayabaskar.nlauncher.ui.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback

/**
 * Runs [onHold], with the haptic of a long press, when a finger rests here: for a row that has no click
 * of its own to carry a long click. Letting go afterwards taps nothing.
 *
 * A control inside keeps the touches it takes, such as a button or a drag handle. With [overControls] a
 * hold on one counts too, for a row that is mostly its control, such as a segmented one; its taps and
 * drags still reach it.
 *
 * It is a gesture only. Give a screen reader its own way to do the same.
 */
@Composable
fun Modifier.v2Hold(overControls: Boolean = false, onHold: () -> Unit): Modifier {
    val haptic = LocalHapticFeedback.current
    val latestOnHold by rememberUpdatedState(onHold)
    return pointerInput(overControls, haptic) {
        // The initial pass reaches a row before what is inside it.
        val pass = if (overControls) PointerEventPass.Initial else PointerEventPass.Main
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = !overControls, pass = pass)
            val endedEarly = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) { awaitHoldEnd(down, pass) }
            if (endedEarly != null) return@awaitEachGesture
            haptic.performV2Haptic(V2HapticType.Lift)
            latestOnHold()
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                event.changes.forEach { change -> change.consume() }
            } while (event.changes.any { change -> change.pressed })
        }
    }
}

/** Returns once the touch that began with [down] is no longer a finger at rest: lifted, moved, taken or joined by another. */
private suspend fun AwaitPointerEventScope.awaitHoldEnd(down: PointerInputChange, pass: PointerEventPass) {
    while (true) {
        val event = awaitPointerEvent(pass)
        val change = event.changes.singleOrNull()?.takeIf { it.id == down.id } ?: return
        val hasMoved = (change.position - down.position).getDistance() > viewConfiguration.touchSlop
        if (change.isConsumed || change.changedToUp() || !change.pressed || hasMoved) return
    }
}
