package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.vijayabaskar.nlauncher.theme.V2Motion

/**
 * Progress for a popover that grows from 0.95 at its anchor on [V2Motion.menuScaleSpring], so it
 * lands with the same small give as the three-dot menu, then exits faster on a tween. Read
 * [fraction] only in a graphicsLayer lambda so animating never recomposes.
 */
@Stable
internal class PopMotion(initialOpen: Boolean = false) {
    private val progress = Animatable(if (initialOpen) 1f else 0f)

    val fraction: Float get() = progress.value

    suspend fun open() {
        progress.animateTo(targetValue = 1f, animationSpec = V2Motion.menuScaleSpring)
    }

    suspend fun close() {
        progress.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = V2Motion.menuExitMs, easing = V2Motion.menuEasing),
        )
    }

    suspend fun snapTo(value: Float) {
        progress.snapTo(value)
    }
}

@Composable
internal fun rememberPopMotion(initialOpen: Boolean = false): PopMotion =
    remember { PopMotion(initialOpen) }

/** Scale of a popover at [fraction]: starts at V2Motion.menuInitialScale, never from zero. */
internal fun popScale(fraction: Float): Float =
    V2Motion.menuInitialScale + (1f - V2Motion.menuInitialScale) * fraction

/**
 * Alpha of a popover at [fraction]: fully opaque by [PopOpaqueAt] of the way in, so the spring's
 * slow tail never leaves it half transparent over Home.
 */
internal fun popAlpha(fraction: Float): Float =
    V2Motion.menuInitialAlpha + (1f - V2Motion.menuInitialAlpha) * (fraction / PopOpaqueAt).coerceIn(0f, 1f)

private const val PopOpaqueAt = 0.4f

/**
 * For something on its way out: still drawn where it is, but laid out off to the side, so that touches
 * and TalkBack go to what is under it.
 */
internal fun Modifier.drawnOnly(): Modifier = this
    .clearAndSetSemantics {}
    .drawWithContent { translate(left = -size.width) { this@drawWithContent.drawContent() } }
    .layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height) { placeable.place(placeable.width, 0) }
    }

/** Progress of edit mode's page scale and chrome fade; springs and is interruptible. */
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
        progress.animateTo(targetValue = target, animationSpec = V2Motion.editSpring)
    }
}

@Composable
internal fun rememberEditMotionState(): EditMotionState = remember { EditMotionState() }
