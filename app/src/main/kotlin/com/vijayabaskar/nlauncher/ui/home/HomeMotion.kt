package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.util.lerp
import com.vijayabaskar.nlauncher.theme.V2Motion

/**
 * Progress for a popover that fades in from a little small at its anchor, like the three-dot menu,
 * and leaves faster. Read [fraction] only in a graphicsLayer lambda so animating never recomposes.
 */
@Stable
internal class PopMotion(initialOpen: Boolean = false) {
    private val progress = Animatable(if (initialOpen) 1f else 0f)

    val fraction: Float get() = progress.value

    suspend fun open() {
        progress.animateTo(targetValue = 1f, animationSpec = V2Motion.enter())
    }

    suspend fun close() {
        progress.animateTo(targetValue = 0f, animationSpec = V2Motion.fast())
    }

    suspend fun snapTo(value: Float) {
        progress.snapTo(value)
    }
}

@Composable
internal fun rememberPopMotion(initialOpen: Boolean = false): PopMotion =
    remember { PopMotion(initialOpen) }

/** Scale of a popover at [fraction]: starts at V2Motion.startScale, never from zero. */
internal fun popScale(fraction: Float): Float = lerp(V2Motion.startScale, 1f, fraction)

/** For something on its way out: still drawn where it is, but touches and TalkBack go to what is under it. */
internal fun Modifier.drawnOnly(): Modifier = clearAndSetSemantics {}.touchedBeneath()

/** Drawn where it is, but laid out off to the side, so that touches go to what is under it. */
internal fun Modifier.touchedBeneath(): Modifier = this
    .drawWithContent { translate(left = -size.width) { this@drawWithContent.drawContent() } }
    .layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height) { placeable.place(placeable.width, 0) }
    }

/**
 * A frame or badge that edit mode lays on an item. It also calls the top-level [AnimatedVisibility]
 * from a scope with no Column or Row receiver, whose own extension would win by accident.
 */
@Composable
internal fun EditChromeVisibility(
    visible: Boolean,
    animationsDisabled: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = if (animationsDisabled) {
            EnterTransition.None
        } else {
            fadeIn(V2Motion.enter()) + scaleIn(V2Motion.enter(), initialScale = V2Motion.startScale)
        },
        exit = if (animationsDisabled) ExitTransition.None else fadeOut(V2Motion.fast()),
        modifier = modifier,
    ) {
        content()
    }
}

/** Progress of edit mode's page zoom; it has no bounce and is interruptible. */
@Stable
internal class EditMotionState {
    private val progress = Animatable(0f)

    val fraction: Float get() = progress.value

    suspend fun animateTo(editing: Boolean, animationsDisabled: Boolean = false) {
        val target = if (editing) 1f else 0f
        if (animationsDisabled) {
            progress.snapTo(target)
            return
        }
        progress.animateTo(targetValue = target, animationSpec = V2Motion.settle())
    }
}

@Composable
internal fun rememberEditMotionState(): EditMotionState = remember { EditMotionState() }
