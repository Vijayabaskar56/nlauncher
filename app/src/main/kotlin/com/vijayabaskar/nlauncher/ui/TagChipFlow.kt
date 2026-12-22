package com.vijayabaskar.nlauncher.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector2D
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2Chip
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Where each chip goes when chips of [sizes] fill lines of [maxWidth] from the start, [gap] apart.
 * Lines touch: a chip's 48 dp target already leaves air around the pill drawn in it. A chip wider
 * than a line gets one of its own.
 */
internal fun chipFlowOffsets(sizes: List<IntSize>, maxWidth: Int, gap: Int): List<IntOffset> {
    var x = 0
    var y = 0
    var lineHeight = 0
    return sizes.map { size ->
        if (x > 0 && x + size.width > maxWidth) {
            x = 0
            y += lineHeight
            lineHeight = 0
        }
        val offset = IntOffset(x, y)
        x += size.width + gap
        lineHeight = maxOf(lineHeight, size.height)
        offset
    }
}

/** One chip's place and presence. Both are read only while placing and drawing. */
@Stable
private class TagChipMotion(initialPresence: Float) {
    val presence = Animatable(initialPresence)
    private var target: IntOffset? = null
    private var position: Animatable<IntOffset, AnimationVector2D>? = null

    /** Where the chip is now, on its way to the last [moveTo]. */
    val offset: IntOffset get() = position?.value ?: IntOffset.Zero

    /** Heads for [target] from wherever the chip is; it starts in place, and jumps with animations off. */
    fun moveTo(target: IntOffset, scope: CoroutineScope, animationsDisabled: Boolean) {
        if (target == this.target) return
        this.target = target
        val moving = position
        if (moving == null || animationsDisabled) {
            position = Animatable(target, IntOffset.VectorConverter)
        } else {
            scope.launch { moving.animateTo(target, V2Motion.itemPlacementSpring) }
        }
    }
}

private class TagChipSlot(val motion: TagChipMotion, val isLeaving: Boolean)

@Stable
private class TagChipFlowState {
    /** Removed tags whose chips are still fading; they take no room, so the others close up at once. */
    val leaving = mutableStateListOf<String>()

    /** False for the first composition, whose chips were there before the editor and do not enter. */
    var hasShown = false
}

/**
 * The tags as removable chips. A removed chip fades where it was while the others slide into the
 * gap; a new one grows in at the end; the area's height follows. Past [V2Spacing.chipAreaMaxHeight]
 * it scrolls, so many tags never push what is below it under the keyboard. With no tags it says so
 * in the space of one line of chips.
 */
@Composable
internal fun TagChipFlow(tags: List<String>, onRemove: (String) -> Unit, modifier: Modifier = Modifier) {
    val animationsDisabled = rememberAnimationsDisabled()
    val state = remember { TagChipFlowState() }
    LaunchedEffect(state) { state.hasShown = true }
    val leaving = state.leaving.filter { tag -> tag !in tags }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(if (animationsDisabled) snap() else ChipAreaSpring)
            .heightIn(min = V2Spacing.touchTarget, max = V2Spacing.chipAreaMaxHeight)
            .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (tags.isEmpty() && leaving.isEmpty()) {
            Text(
                text = stringResource(R.string.tags_empty),
                style = LauncherTheme.typography.body,
                color = LauncherTheme.colors.text2,
            )
        } else {
            ChipFlowLayout {
                (tags + leaving).forEach { tag ->
                    key(tag) {
                        val isLeaving = tag !in tags
                        TagChip(
                            tag = tag,
                            isLeaving = isLeaving,
                            entersOnShow = state.hasShown && !animationsDisabled,
                            onGone = { state.leaving.remove(tag) },
                            onRemove = {
                                if (!isLeaving) {
                                    if (!animationsDisabled && tag !in state.leaving) state.leaving += tag
                                    onRemove(tag)
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChipFlowLayout(content: @Composable () -> Unit) {
    val animationsDisabled = rememberAnimationsDisabled()
    val scope = rememberCoroutineScope()
    Layout(content = content) { measurables, constraints ->
        val chipConstraints = Constraints(maxWidth = constraints.maxWidth)
        val chips = measurables.map { measurable -> (measurable.layoutId as TagChipSlot) to measurable.measure(chipConstraints) }
        val staying = chips.filterNot { (slot, _) -> slot.isLeaving }
        val offsets = chipFlowOffsets(
            sizes = staying.map { (_, chip) -> IntSize(chip.width, chip.height) },
            maxWidth = constraints.maxWidth,
            gap = V2Spacing.stackGap.roundToPx(),
        )
        staying.forEachIndexed { index, (slot, _) -> slot.motion.moveTo(offsets[index], scope, animationsDisabled) }
        val height = staying.indices.maxOfOrNull { index -> offsets[index].y + staying[index].second.height } ?: 0
        layout(constraints.maxWidth, height) {
            chips.forEach { (slot, chip) ->
                // A chip on its way out passes beneath the ones that take its place.
                chip.placeRelative(slot.motion.offset, zIndex = if (slot.isLeaving) -1f else 0f)
            }
        }
    }
}

@Composable
private fun TagChip(tag: String, isLeaving: Boolean, entersOnShow: Boolean, onGone: () -> Unit, onRemove: () -> Unit) {
    val animationsDisabled = rememberAnimationsDisabled()
    val motion = remember { TagChipMotion(initialPresence = if (entersOnShow) 0f else 1f) }
    LaunchedEffect(isLeaving, animationsDisabled) {
        val target = if (isLeaving) 0f else 1f
        val durationMs = if (isLeaving) V2Motion.removeMs else V2Motion.addMs
        if (animationsDisabled) {
            motion.presence.snapTo(target)
        } else {
            motion.presence.animateTo(target, tween(durationMs, easing = V2Motion.smallStateEasing))
        }
        if (isLeaving) onGone()
    }
    Box(
        modifier = Modifier
            .layoutId(TagChipSlot(motion, isLeaving))
            .graphicsLayer {
                val presence = motion.presence.value
                alpha = presence
                val scale = V2Motion.addInitialScale + (1f - V2Motion.addInitialScale) * presence
                scaleX = scale
                scaleY = scale
            }
            // Gone for a screen reader from the tap, as it is from the tags.
            .then(if (isLeaving) Modifier.clearAndSetSemantics {} else Modifier),
    ) {
        V2Chip(label = tag, onRemove = onRemove, removeDescription = stringResource(R.string.tags_remove, tag))
    }
}

/** [V2Motion.itemPlacementSpring] for a size, so the area grows and shrinks with the chips it holds. */
private val ChipAreaSpring = spring(
    dampingRatio = V2Motion.itemPlacementSpring.dampingRatio,
    stiffness = V2Motion.itemPlacementSpring.stiffness,
    visibilityThreshold = IntSize.VisibilityThreshold,
)
