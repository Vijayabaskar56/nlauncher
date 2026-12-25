package com.vijayabaskar.nlauncher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.uikit.R
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.V2Spacing
import kotlin.math.roundToInt

private const val RailActiveScale = 1.25f
private val RailHitWidth = 48.dp

/**
 * Hoisted state for [V2AZRail]: where its bubble is and what it says. The finger's place and the
 * bubble's fade are read only in draw/layout lambdas, so dragging along one letter never recomposes.
 */
@Stable
class V2AZRailState {
    /** Runs only as the bubble leaves; while it shows, it is simply there. */
    internal val leaving = Animatable(0f)
    internal val centerY = mutableFloatStateOf(0f)
    internal var touching: Boolean = false

    /** The letter in the bubble: the active one, or on its way out the last one it showed. */
    var bubbleLetter by mutableStateOf<Char?>(null)
        internal set
    var isBubbleShown by mutableStateOf(false)
        internal set

    val bubbleFraction: Float get() = if (isBubbleShown) 1f else leaving.value
    val bubbleCenterY: Float get() = centerY.value
}

@Composable
fun rememberV2AZRailState(): V2AZRailState = remember { V2AZRailState() }

/**
 * The A-Z index rail with an optional 56 dp letter bubble beside the active letter. Touching the
 * rail reports the letter under the finger and, when [letterDescription] is given, every letter is
 * its own accessibility button.
 *
 * The bubble, its letter and the marked letter change in the frame the finger reaches them, and the
 * bubble follows the finger 1:1. Only its leaving is a fade, on [V2Motion.fast]. Each letter change
 * ticks the haptic.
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

    // The letter stays as it was last shown while the bubble leaves.
    SideEffect {
        if (bubbleVisible) state.bubbleLetter = active
        state.isBubbleShown = bubbleVisible
    }

    LaunchedEffect(bubbleVisible, disabled) {
        when {
            bubbleVisible -> state.leaving.snapTo(1f)
            disabled -> state.leaving.snapTo(0f)
            else -> state.leaving.animateTo(0f, V2Motion.fast())
        }
    }

    // A letter marked with no finger on the rail puts the bubble beside it, before the frame draws.
    DisposableEffect(active, activeIndex, itemHeightPx, slotPx) {
        if (active != null && !state.touching) {
            state.centerY.floatValue = itemHeightPx / 2f + slotPx * activeIndex.coerceAtLeast(0)
        }
        onDispose {}
    }

    val shownLetter = if (bubbleVisible) active else state.bubbleLetter

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(railHeight)
            .semantics { contentDescription = railDescription },
    ) {
        shownLetter?.let { letter ->
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(0, (state.centerY.floatValue - bubbleSizePx / 2f).roundToInt())
                    }
                    .size(bubbleSize)
                    .graphicsLayer { alpha = if (bubbleVisible) 1f else state.leaving.value }
                    // Opaque: it floats over the list's rows, which must not show through the letter.
                    .background(colors.tile2, LauncherTheme.shapes.pill)
                    .clearAndSetSemantics {},
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = letter.toString(),
                    style = typography.compactFigure,
                    color = colors.text,
                    maxLines = 1,
                )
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
            letters.forEach { letter ->
                val isActive = active != null && letter.uppercaseChar() == active
                val description = letterDescription?.invoke(letter)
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
                            .then(if (isActive) Modifier.scale(RailActiveScale) else Modifier)
                            .then(if (description == null) Modifier.semantics { text = AnnotatedString(letterText) } else Modifier)
                            .railLetter(letterText, letterStyle, colors.text2, if (isActive) colors.text else null, textLayouts),
                    )
                }
            }
        }
    }
    }
}

/**
 * One rail letter: [dim], and [marked] over it on the active one, centred like a one-line Text in
 * the box. Drawn from one cached layout rather than a Text node, so the rail's twenty-odd letters
 * cost a lookup each time the browse view returns.
 */
private fun Modifier.railLetter(
    letter: String,
    style: TextStyle,
    dim: Color,
    marked: Color?,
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
        if (marked != null) drawText(laidOut, marked, at)
    }
}
