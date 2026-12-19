package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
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
 * The scale origin for a popover whose anchor sits at [anchor] in the same coordinate space as
 * its top-left ([left], [top]) and its [width] x [height], clamped to the popover's bounds.
 */
internal fun popOrigin(
    anchor: Offset?,
    left: Float,
    top: Float,
    width: Float,
    height: Float,
): TransformOrigin {
    if (anchor == null || width <= 0f || height <= 0f) return TransformOrigin.Center
    return TransformOrigin(
        pivotFractionX = ((anchor.x - left) / width).coerceIn(0f, 1f),
        pivotFractionY = ((anchor.y - top) / height).coerceIn(0f, 1f),
    )
}

/** Progress of the folder card's open/close animation; 0f is the tile bounds, 1f is the card. */
@Stable
internal class FolderMotionState {
    private val progress = Animatable(0f)

    val fraction: Float get() = progress.value

    internal suspend fun animateTo(target: Float, durationMillis: Int) {
        progress.animateTo(
            targetValue = target,
            animationSpec = tween(durationMillis = durationMillis, easing = V2Motion.folderEasing),
        )
    }

    internal suspend fun snapTo(value: Float) {
        progress.snapTo(value)
    }
}

@Composable
internal fun rememberFolderMotionState(): FolderMotionState = remember { FolderMotionState() }

/** The graphics-layer transform that grows a folder card from its tile bounds to its final rect. */
internal data class FolderCardTransform(
    val scaleX: Float,
    val scaleY: Float,
    val translationX: Float,
    val translationY: Float,
    val alpha: Float,
)

internal fun folderCardTransform(origin: Rect?, final: Rect?, progress: Float): FolderCardTransform {
    if (origin == null || final == null || final.width <= 0f || final.height <= 0f) {
        return FolderCardTransform(1f, 1f, 0f, 0f, 1f)
    }
    val remaining = (1f - progress).coerceIn(0f, 1f)
    return FolderCardTransform(
        scaleX = 1f + (origin.width / final.width - 1f) * remaining,
        scaleY = 1f + (origin.height / final.height - 1f) * remaining,
        translationX = (origin.left - final.left) * remaining,
        translationY = (origin.top - final.top) * remaining,
        alpha = (progress * V2Motion.folderAlphaRamp).coerceIn(0f, 1f),
    )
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

internal fun editDockAlpha(fraction: Float): Float =
    1f - (1f - V2Motion.editDockAlpha) * fraction
