package com.vijayabaskar.nlauncher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.semantics.text
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.uikit.R
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.V2Spacing
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private const val RailActiveScale = 1.25f
private const val BubbleEnterScale = 0.72f
private const val BubbleSwapDistanceDp = 10f
private val RailHitWidth = 48.dp

/**
 * Hoisted state for [V2AZRail]. Every animated value is read only in draw/layout lambdas, so
 * dragging the finger along the rail never recomposes; tests read the getters while stepping the
 * clock.
 */
@Stable
class V2AZRailState {
    internal val bubble = Animatable(0f)
    internal val bubbleScale = Animatable(1f)
    internal val letterSwap = Animatable(1f)
    internal val centerY = mutableFloatStateOf(0f)

    /** The letter currently shown in the bubble and the one sliding out, if any. */
    var displayedLetter by mutableStateOf<Char?>(null)
    var previousLetter by mutableStateOf<Char?>(null)
    internal var touching: Boolean = false

    val bubbleFraction: Float get() = bubble.value
    val bubbleScaleValue: Float get() = bubbleScale.value
    val bubbleCenterY: Float get() = centerY.value
    val swapFraction: Float get() = letterSwap.value
}

@Composable
fun rememberV2AZRailState(): V2AZRailState = remember { V2AZRailState() }

/**
 * The A-Z index rail with an optional 56 dp letter bubble beside the active letter. Touching the
 * rail reports the letter under the finger and, when [letterDescription] is given, every letter is
 * its own accessibility button.
 *
 * Motion: the bubble pops in with a spring and fades in, follows the finger 1:1 in the layout
 * offset, swaps letters with a quick slide/crossfade, and on release fades out faster than it
 * came in. The active letter scales up and turns accent with a spring while neighbours ease back;
 * each letter change ticks the haptic.
 */
@Composable
fun V2AZRail(
    activeLetter: Char?,
    modifier: Modifier = Modifier,
    showBubble: Boolean = false,
    letters: List<Char> = ('A'..'Z').toList(),
    letterDescription: ((Char) -> String)? = null,
    onSelect: (Char) -> Unit = {},
    onTouchChange: ((Boolean) -> Unit)? = null,
    state: V2AZRailState = rememberV2AZRailState(),
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val density = LocalDensity.current
    val disabled = rememberAnimationsDisabled()
    val railDescription = stringResource(R.string.launcher_alphabet_rail_label)
    val haptic = LocalHapticFeedback.current
    val bubbleSize = 56.dp
    val active = activeLetter?.uppercaseChar()
    val activeIndex = letters.indexOfFirst { letter -> letter.uppercaseChar() == active }
    val bubbleSizePx = with(density) { bubbleSize.toPx() }
    val letterStyle = remember(typography.railLetter) { typography.railLetter.merge(TextStyle(textAlign = TextAlign.Center)) }
    val textLayouts = currentV2TextLayouts(cacheSize = letters.size)

    BoxWithConstraints(modifier = modifier.width(90.dp)) {
    val preferredGap = 1.dp
    val count = letters.size.coerceAtLeast(1)
    val preferredItemHeight = 13.dp * density.fontScale.coerceIn(1f, 2f)
    val maxItemHeight = (maxHeight - preferredGap * (letters.size - 1).coerceAtLeast(0)) / count.toFloat()
    val itemHeight = if (maxItemHeight >= preferredItemHeight) preferredItemHeight else maxItemHeight.coerceAtLeast(8.dp)
    val gap = if (itemHeight < preferredItemHeight) 0.dp else preferredGap
    val railHeight = itemHeight * letters.size + gap * (letters.size - 1).coerceAtLeast(0)
    val slotPx = with(density) { (itemHeight + gap).toPx() }
    val itemHeightPx = with(density) { itemHeight.toPx() }

    val bubbleVisible = showBubble && active != null

    LaunchedEffect(bubbleVisible, disabled) {
        if (bubbleVisible) {
            if (disabled) {
                state.bubble.snapTo(1f)
                state.bubbleScale.snapTo(1f)
            } else {
                val enteringFresh = state.bubble.value <= 0.02f
                if (enteringFresh) state.bubbleScale.snapTo(BubbleEnterScale)
                coroutineScope {
                    launch {
                        state.bubbleScale.animateTo(
                            1f,
                            spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
                        )
                    }
                    launch {
                        state.bubble.animateTo(
                            1f,
                            tween(V2Motion.menuEnterMs, easing = V2Motion.smallStateEasing),
                        )
                    }
                }
            }
        } else if (!disabled) {
            // Exit fades faster than the enter (120 ms vs 180 ms).
            coroutineScope {
                launch {
                    state.bubble.animateTo(
                        0f,
                        tween(V2Motion.scrimExitMs, easing = V2Motion.smallStateEasing),
                    )
                }
                launch {
                    state.bubbleScale.animateTo(0.92f, tween(V2Motion.scrimExitMs, easing = V2Motion.smallStateEasing))
                }
            }
        } else {
            state.bubble.snapTo(0f)
            state.bubbleScale.snapTo(1f)
        }
    }

    LaunchedEffect(active, activeIndex) {
        if (active == null) return@LaunchedEffect
        if (!state.touching) {
            val slotCenter = itemHeightPx / 2f + slotPx * activeIndex.coerceAtLeast(0)
            state.centerY.floatValue = slotCenter
        }
        val shown = state.displayedLetter
        if (shown == null) {
            state.displayedLetter = active
            state.previousLetter = null
            state.letterSwap.snapTo(1f)
        } else if (shown != active) {
            val fraction = state.letterSwap.value
            when {
                disabled -> {
                    state.previousLetter = shown
                    state.displayedLetter = active
                    state.letterSwap.snapTo(1f)
                }
                // Settled: start the usual outgoing/incoming slide.
                fraction >= 0.999f -> {
                    state.previousLetter = shown
                    state.displayedLetter = active
                    state.letterSwap.snapTo(0f)
                    state.letterSwap.animateTo(
                        1f,
                        tween(V2Motion.pressDurationMs, easing = V2Motion.smallStateEasing),
                    )
                }
                // Still swapping: keep the letter the eye already sees and retarget from here.
                fraction < 0.5f -> {
                    state.displayedLetter = active
                    state.letterSwap.animateTo(
                        1f,
                        tween(V2Motion.pressDurationMs, easing = V2Motion.smallStateEasing),
                    )
                }
                else -> {
                    state.previousLetter = shown
                    state.displayedLetter = active
                    state.letterSwap.snapTo(1f - fraction)
                    state.letterSwap.animateTo(
                        1f,
                        tween(V2Motion.pressDurationMs, easing = V2Motion.smallStateEasing),
                    )
                }
            }
        } else if (!disabled && state.letterSwap.value < 0.999f) {
            state.letterSwap.animateTo(
                1f,
                tween(V2Motion.pressDurationMs, easing = V2Motion.smallStateEasing),
            )
        }
    }

    // Per-letter active progress, read only in graphics layers.
    val letterProgress = remember(letters) { List(letters.size) { Animatable(0f) } }
    LaunchedEffect(activeIndex, letters, disabled) {
        if (disabled) {
            letterProgress.forEachIndexed { index, progress ->
                progress.snapTo(if (index == activeIndex) 1f else 0f)
            }
        } else {
            coroutineScope {
                letterProgress.forEachIndexed { index, progress ->
                    val target = if (index == activeIndex) 1f else 0f
                    launch {
                        progress.animateTo(
                            target,
                            spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMedium),
                        )
                    }
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(railHeight)
            .semantics { contentDescription = railDescription },
    ) {
        if (state.displayedLetter != null) {
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(0, (state.centerY.floatValue - bubbleSizePx / 2f).roundToInt())
                    }
                    .size(bubbleSize)
                    .graphicsLayer {
                        alpha = state.bubble.value.coerceIn(0f, 1f)
                        val s = state.bubbleScale.value
                        scaleX = s
                        scaleY = s
                    }
                    // Opaque: it floats over the list's rows, which must not show through the letter.
                    .background(colors.tile2, LauncherTheme.shapes.pill)
                    .clearAndSetSemantics {},
                contentAlignment = Alignment.Center,
            ) {
                val swapDistancePx = with(density) { BubbleSwapDistanceDp.dp.toPx() }
                state.previousLetter?.let { previous ->
                    Text(
                        text = previous.toString(),
                        style = typography.compactFigure,
                        color = colors.text,
                        maxLines = 1,
                        modifier = Modifier.graphicsLayer {
                            val p = state.letterSwap.value
                            alpha = 1f - p
                            translationY = -swapDistancePx * p
                        },
                    )
                }
                state.displayedLetter?.let { current ->
                    Text(
                        text = current.toString(),
                        style = typography.compactFigure,
                        color = colors.text,
                        maxLines = 1,
                        modifier = Modifier.graphicsLayer {
                            val p = state.letterSwap.value
                            alpha = p
                            translationY = swapDistancePx * (1f - p)
                        },
                    )
                }
            }
        }
        var railHeightPx by remember { androidx.compose.runtime.mutableIntStateOf(0) }
        val currentOnSelect by rememberUpdatedState(onSelect)
        val currentOnTouchChange by rememberUpdatedState(onTouchChange)
        val currentHaptic by rememberUpdatedState(haptic)
        var columnModifier = Modifier
            .align(Alignment.TopEnd)
            .width(RailHitWidth)
            .height(railHeight)
            .selectableGroup()
        if (onTouchChange != null) {
            columnModifier = columnModifier
                .onSizeChanged { size -> railHeightPx = size.height }
                .pointerInput(letters) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var lastPicked = -1
                        state.touching = true
                        state.centerY.floatValue = down.position.y
                        fun pickAt(y: Float) {
                            if (railHeightPx <= 0 || letters.isEmpty()) return
                            val index = ((y / railHeightPx) * letters.size).toInt().coerceIn(0, letters.size - 1)
                            state.centerY.floatValue = y
                            if (index == lastPicked) return
                            lastPicked = index
                            currentHaptic.performV2Haptic(V2HapticType.Tick)
                            currentOnSelect(letters[index])
                        }
                        currentOnTouchChange?.invoke(true)
                        pickAt(down.position.y)
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { pointer -> pointer.id == down.id } ?: break
                                if (!change.pressed) break
                                pickAt(change.position.y)
                                change.consume()
                            }
                        } finally {
                            state.touching = false
                            currentOnTouchChange?.invoke(false)
                        }
                    }
                }
        }
        Column(
            modifier = columnModifier,
            verticalArrangement = Arrangement.spacedBy(gap),
        ) {
            letters.forEachIndexed { index, letter ->
                val isActive = active != null && letter.uppercaseChar() == active
                val description = letterDescription?.invoke(letter)
                val progress = letterProgress[index]
                var itemModifier = Modifier.size(width = RailHitWidth, height = itemHeight)
                itemModifier = if (description != null) {
                    itemModifier.clearAndSetSemantics {
                        contentDescription = description
                        selected = isActive
                        role = Role.Button
                        onClick(label = description) {
                            currentOnSelect(letter)
                            true
                        }
                    }
                } else {
                    itemModifier.selectable(
                        selected = isActive,
                        interactionSource = null,
                        indication = V2FocusRing,
                        role = Role.Button,
                        onClick = { currentOnSelect(letter) },
                    )
                }
                val letterText = letter.uppercase()
                Box(
                    modifier = itemModifier,
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = V2Spacing.alphabetRailWidth, height = itemHeight)
                            .graphicsLayer {
                                val p = progress.value
                                val scale = 1f + (RailActiveScale - 1f) * p
                                scaleX = scale
                                scaleY = scale
                            }
                            .then(if (description == null) Modifier.semantics { text = AnnotatedString(letterText) } else Modifier)
                            .railLetter(letterText, letterStyle, colors.text2, colors.text, { progress.value }, textLayouts),
                    )
                }
            }
        }
    }
    }
}

/**
 * One rail letter: [dim] always, and [full] over it at [progress], centred like a one-line Text in
 * the box. Drawn from one cached layout rather than two Text nodes and a fade layer, so the rail's
 * twenty-odd letters cost a lookup each time the browse view returns; [progress] is read only
 * while drawing.
 */
private fun Modifier.railLetter(
    letter: String,
    style: TextStyle,
    dim: Color,
    full: Color,
    progress: () -> Float,
    layouts: TextMeasurer,
): Modifier = drawWithCache {
    val box = IntSize(size.width.roundToInt(), size.height.roundToInt())
    val laidOut = layouts.measure(
        text = letter,
        style = style,
        maxLines = 1,
        constraints = Constraints(maxWidth = box.width, maxHeight = box.height),
    )
    val topLeft = Alignment.Center.align(laidOut.size, box, layoutDirection)
    val at = Offset(topLeft.x.toFloat(), topLeft.y.toFloat())
    onDrawBehind {
        drawText(laidOut, dim, at)
        val shown = progress()
        if (shown > 0f) drawText(laidOut, full, at, alpha = shown)
    }
}
