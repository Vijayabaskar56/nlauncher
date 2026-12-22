package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Rect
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

/**
 * The graphics-layer transform, about the card's top-left corner, that grows a folder card out of its
 * icon. One scale for both axes: the header and the icons keep their shape at every size.
 */
internal data class FolderCardTransform(
    val scale: Float,
    val translationX: Float,
    val translationY: Float,
    val alpha: Float,
)

/**
 * Starts as wide as [origin], the folder's icon, and centred on it; ends at [final], the open card.
 * With no icon to come from the card is simply there; not laid out yet, it stays unseen, so it never
 * flashes at full size before it starts to grow.
 */
internal fun folderCardTransform(origin: Rect?, final: Rect?, progress: Float): FolderCardTransform {
    if (origin == null) return FolderCardTransform(1f, 0f, 0f, 1f)
    if (final == null || final.width <= 0f || final.height <= 0f) return FolderCardTransform(1f, 0f, 0f, 0f)
    val remaining = (1f - progress).coerceIn(0f, 1f)
    val closedScale = origin.width / final.width
    val closedLeft = origin.center.x - final.width * closedScale / 2f
    val closedTop = origin.center.y - final.height * closedScale / 2f
    return FolderCardTransform(
        scale = 1f + (closedScale - 1f) * remaining,
        translationX = (closedLeft - final.left) * remaining,
        translationY = (closedTop - final.top) * remaining,
        alpha = (progress * V2Motion.folderAlphaRamp).coerceIn(0f, 1f),
    )
}

/** How far the folder has opened by [V2Motion.menuFadeInMs]. */
private val FolderContentShownBy =
    V2Motion.folderEasing.transform(V2Motion.menuFadeInMs.toFloat() / V2Motion.folderOpenMs)

/**
 * How much of the folder's title and apps shows at [progress]: all of it within
 * [V2Motion.menuFadeInMs] of opening, long before the card stops growing. Taken from the card's own
 * progress, so a close, or a tap that turns the opening round, takes them away again.
 */
internal fun folderContentAlpha(progress: Float): Float = (progress / FolderContentShownBy).coerceIn(0f, 1f)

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
