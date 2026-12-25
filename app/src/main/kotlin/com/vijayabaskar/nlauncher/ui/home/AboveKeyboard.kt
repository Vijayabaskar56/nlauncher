package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import com.vijayabaskar.nlauncher.ui.home.builtin.LocalBuiltinWidgets
import com.vijayabaskar.nlauncher.ui.home.builtin.NotesSource
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import com.vijayabaskar.nlauncher.theme.V2Spacing

/**
 * A touch on Home that lands outside the Notes pad takes the caret out of it, as a tap outside a
 * field does anywhere else. The pad's cell marks its own touches with [marksNotePad].
 */
@Composable
internal fun Modifier.endsNoteWriting(): Modifier {
    val notes = LocalBuiltinWidgets.current?.notes ?: return this
    return pointerInput(notes) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            notes.touchIsOnPad = false
            // The cell is a child, so it has seen this down by the time the Final pass comes here.
            awaitPointerEvent(PointerEventPass.Final)
            if (!notes.touchIsOnPad) notes.stopWriting?.invoke()
        }
    }
}

/** Says a touch landed on the Notes pad; see [endsNoteWriting]. */
internal fun Modifier.marksNotePad(notes: NotesSource): Modifier = pointerInput(notes) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        notes.touchIsOnPad = true
    }
}

/**
 * Slides this up clear of the keyboard while [isWriting], and back as the keyboard leaves.
 *
 * Home does not move for the keyboard, so a widget low on the page would be typed into unseen.
 * The slide follows the keyboard's own inset, so it moves with the keyboard and can be caught
 * part way.
 */
@Composable
internal fun Modifier.aboveKeyboard(isWriting: () -> Boolean): Modifier {
    val density = LocalDensity.current
    val view = LocalView.current
    val keyboard = WindowInsets.ime
    // Where the bottom edge rests, measured outside the slide so that sliding does not move it.
    var bottom by remember { mutableFloatStateOf(0f) }
    // Writing ends as the keyboard starts to leave, so the slide is kept until the keyboard is gone
    // and comes down with it. Not snapshot state: only this block reads it.
    val raised = remember { booleanArrayOf(false) }
    return onGloballyPositioned { bottom = it.boundsInWindow().bottom }
        .graphicsLayer {
            val keyboardHeight = keyboard.getBottom(density)
            if (isWriting()) raised[0] = true else if (keyboardHeight == 0) raised[0] = false
            if (!raised[0]) return@graphicsLayer
            val keyboardTop = view.rootView.height - keyboardHeight
            translationY = -(bottom + V2Spacing.stackGap.toPx() - keyboardTop).coerceAtLeast(0f)
        }
}
