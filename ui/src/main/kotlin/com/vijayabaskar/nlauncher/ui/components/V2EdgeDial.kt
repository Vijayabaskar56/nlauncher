package com.vijayabaskar.nlauncher.ui.components

import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.uikit.R
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** How far in from the right edge a finger can bring the dial out. */
private val DialEdge = 24.dp

/** The outer part of [DialEdge] that is the page's margin, where resting a finger also brings it out. */
private val DialMargin = 12.dp

/** How far in a finger can take hold again while the dial is still out. */
private val DialReach = 88.dp

private const val DialHoldMs = 100L

/** How long the dial stays after the finger has gone, so a second go finds it. */
private const val DialLingerMs = 600L

private val DialMaxHeight = 640.dp
private val DialInset = 56.dp
private val DialMaxSlot = 30.dp

private val WaveGap = 12.dp

/** A line the wave has not reached. */
private val WaveRest = 7.dp

/** The line at the wave's crest, long enough to clear a thumb. */
private val WaveReach = 62.dp
private val WaveStroke = 2.dp
private val DialLetterGap = 12.dp
private val DialLetterPitch = 4.4.dp
private const val DialLetterFill = 0.86f

/**
 * What the edge dial is doing. Its position, its letter and how far it is out are read as things
 * draw, so a finger on the dial recomposes nothing.
 */
@Stable
class V2EdgeDialState {
    /** The letter under the finger, as a fraction. A finger can push it a little past an end. */
    internal var position by mutableFloatStateOf(0f)
    internal var letters: List<Char> = emptyList()
    internal var growing: Job? = null
    internal var leaving: Job? = null

    /** From the moment a finger brings the dial out until it starts back in. */
    var isShown by mutableStateOf(false)
        internal set

    /** How far the dial is out: 0 while it is hidden, 1 while it is in use. */
    var fraction by mutableFloatStateOf(0f)
        internal set

    /** The letter the dial reads, until it has gone. */
    var letter by mutableStateOf<Char?>(null)
        internal set

    internal fun clear() {
        growing?.cancel()
        leaving?.cancel()
        isShown = false
        fraction = 0f
        letter = null
    }
}

@Composable
fun rememberV2EdgeDialState(): V2EdgeDialState = remember { V2EdgeDialState() }

/**
 * An index for [content] that lives in the right edge: nothing shows until a finger takes hold there,
 * then thin lines grow out of the edge, longest beside the finger, with the one letter it is on.
 *
 * The finger's height picks the letter, the first of [letters] at the top and the last at the bottom,
 * so give them in the order the content has them: finger down is then always further down. It stops
 * at both ends, with a little give and one firmer haptic, and never comes round.
 *
 * Holding still in the page's margin, or dragging up or down from the edge, brings it out. A tap or a
 * sideways drag there still belongs to the [content] and to the system's Back. Let go, it settles on
 * the nearest letter, waits a moment and draws back in.
 *
 * [onSelect] runs for the letter it comes out on and for each one after. With no [letters] there is
 * only the content. While it is hidden every letter is still a button to a screen reader, named by
 * [letterDescription].
 */
@Composable
fun V2EdgeDial(
    letters: List<Char>,
    letterDescription: (Char) -> String,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    state: V2EdgeDialState = rememberV2EdgeDialState(),
    content: @Composable () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val animationsDisabled by rememberUpdatedState(rememberAnimationsDisabled())
    val currentOnSelect by rememberUpdatedState(onSelect)
    LaunchedEffect(letters) {
        // Another list: whatever the dial was reading is no longer there.
        if (state.letters != letters) state.clear()
        state.letters = letters
    }

    fun goTo(y: Float, scale: DialScale) {
        val last = scale.count - 1
        state.position = dialHeld(scale.positionAt(y), last.toFloat())
        val index = dialIndex(state.position, scale.count)
        val letter = state.letters[index]
        if (letter == state.letter) return
        // Coming out is not a step from one letter to the next.
        if (state.letter != null) haptic.performV2Haptic(if (index == 0 || index == last) V2HapticType.Threshold else V2HapticType.Tick)
        state.letter = letter
        currentOnSelect(index)
    }

    Box(
        modifier = modifier.pointerInput(state) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                if (state.letters.isEmpty()) return@awaitEachGesture
                val reach = if (state.isShown) DialReach else DialEdge
                if (down.position.x < size.width - reach.toPx()) return@awaitEachGesture
                val held = if (state.isShown) {
                    down
                } else {
                    awaitHold(down, inMargin = down.position.x >= size.width - DialMargin.toPx())
                }
                if (held == null || state.letters.isEmpty()) return@awaitEachGesture
                state.comeOut(scope, animationsDisabled)
                followFinger(held) { y ->
                    // The list can change under the finger, which puts the dial away.
                    if (state.isShown) goTo(y, dialScale(size.height.toFloat(), state.letters.size))
                }
                if (state.isShown) state.settleAndLeave(scope, animationsDisabled)
            }
        },
    ) {
        content()
        if (letters.isNotEmpty()) {
            EdgeDialDrawing(state, Modifier.matchParentSize())
            DialLetterButtons(
                letters = letters,
                letterDescription = letterDescription,
                onSelect = onSelect,
                modifier = Modifier.align(Alignment.CenterEnd),
            )
        }
    }
}

/**
 * Waits for [down] to become a hold of the dial: an up or down drag, or, [inMargin], a finger that
 * rests. Returns the change that made it one, or null when it was a tap or a sideways drag.
 */
private suspend fun AwaitPointerEventScope.awaitHold(down: PointerInputChange, inMargin: Boolean): PointerInputChange? {
    // Sooner than a list's scroll, which would otherwise take the drag.
    val slop = viewConfiguration.touchSlop / 2f
    var last = down
    var decided = false
    suspend fun AwaitPointerEventScope.watch(): PointerInputChange? {
        while (true) {
            val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) break
            last = change
            val moved = change.position - down.position
            if (abs(moved.x) <= slop && abs(moved.y) <= slop) continue
            decided = true
            return change.takeIf { abs(moved.y) > abs(moved.x) }
        }
        decided = true
        return null
    }
    val result = if (inMargin) withTimeoutOrNull(DialHoldMs) { watch() } else watch()
    return if (decided) result else last
}

/** Reports the finger's height from [held] until it lifts or the system takes the touch. */
private suspend fun AwaitPointerEventScope.followFinger(held: PointerInputChange, onMove: (y: Float) -> Unit) {
    held.consume()
    onMove(held.position.y)
    while (true) {
        val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == held.id } ?: return
        // Consumed before we saw it: the system took the touch.
        if (change.isConsumed) return
        change.consume()
        if (!change.pressed) return
        onMove(change.position.y)
    }
}

private fun V2EdgeDialState.comeOut(scope: CoroutineScope, animationsDisabled: Boolean) {
    leaving?.cancel()
    isShown = true
    if (animationsDisabled) {
        fraction = 1f
    } else if (growing?.isActive != true) {
        growing = scope.launch {
            animate(fraction, 1f, animationSpec = V2Motion.settle()) { value, _ -> fraction = value }
        }
    }
}

private fun V2EdgeDialState.settleAndLeave(scope: CoroutineScope, animationsDisabled: Boolean) {
    leaving = scope.launch {
        // The nearest letter is the one it reads already, so this moves only the wave.
        val landing = dialIndex(position, letters.size).toFloat()
        if (animationsDisabled) {
            position = landing
        } else {
            animate(position, landing, animationSpec = V2Motion.settle(visibilityThreshold = 0.01f)) { value, _ -> position = value }
        }
        delay(DialLingerMs)
        growing?.cancel()
        isShown = false
        if (!animationsDisabled) animate(fraction, 0f, animationSpec = V2Motion.fast()) { value, _ -> fraction = value }
        fraction = 0f
        letter = null
    }
}

private fun Density.dialScale(height: Float, count: Int): DialScale =
    dialScale(height, count, DialMaxHeight.toPx(), DialInset.toPx(), DialMaxSlot.toPx())

@Composable
private fun EdgeDialDrawing(state: V2EdgeDialState, modifier: Modifier) {
    val colors = LauncherTheme.colors
    val figure = LauncherTheme.typography.compactFigure
    val textLayouts = currentV2TextLayouts(cacheSize = 1)
    Box(
        modifier.drawBehind {
            val letter = state.letter ?: return@drawBehind
            val out = state.fraction
            val count = state.letters.size
            if (out <= 0f || count == 0) return@drawBehind
            val y = dialScale(size.height, count).yOf(state.position)
            clipRect {
                drawWave(y, count, state.position, out, line = colors.text, active = colors.dialMark)
                val end = Offset(size.width - WaveReach.toPx() * out - DialLetterGap.toPx(), y)
                drawLetter(letter, end, colors.text, out.coerceIn(0f, 1f), figure, textLayouts)
            }
        },
    )
}

/** A line per letter out of the right edge, swelling around the finger at [y] and as long as the dial is [out]. */
private fun DrawScope.drawWave(y: Float, count: Int, position: Float, out: Float, line: Color, active: Color) {
    val now = dialIndex(position, count)
    val rest = WaveRest.toPx()
    val swell = WaveReach.toPx() - rest
    val stroke = WaveStroke.toPx()
    for (index in 0 until count) {
        val lines = index - position
        val isActive = index == now
        val alpha = if (isActive) 1f else waveAlpha(lines)
        if (alpha <= 0f) continue
        val lineY = y + lines * WaveGap.toPx()
        drawLine(
            color = if (isActive) active else line,
            // From past the edge, so its round end is out of sight.
            start = Offset(size.width + stroke, lineY),
            end = Offset(size.width - (rest + swell * waveSwell(lines)) * out, lineY),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
            alpha = alpha,
        )
    }
}

/** [letter] in dots, or in type for a script the dots do not draw, up to [end] and centred on its height. */
private fun DrawScope.drawLetter(letter: Char, end: Offset, color: Color, alpha: Float, style: TextStyle, layouts: TextMeasurer) {
    val rows = dotLetter(letter)
    if (rows == null) {
        val laidOut = layouts.measure(letter.toString(), style, maxLines = 1)
        drawText(laidOut, color, Offset(end.x - laidOut.size.width, end.y - laidOut.size.height / 2f), alpha = alpha)
        return
    }
    val pitch = DialLetterPitch.toPx()
    val start = end.x - pitch * DotLetterColumns
    val top = end.y - pitch * DotLetterRows / 2f
    rows.forEachIndexed { row, bits ->
        for (column in 0 until DotLetterColumns) {
            if (bits shr (DotLetterColumns - 1 - column) and 1 == 0) continue
            val dot = Offset(start + (column + 0.5f) * pitch, top + (row + 0.5f) * pitch)
            drawCircle(color, pitch * DialLetterFill / 2f, dot, alpha = alpha)
        }
    }
}

/**
 * The letters as a screen reader finds them: down the page's margin, each where the dial has it, and
 * taking no touches of their own. They keep to the margin, without the usual widening to a 48 dp
 * target, because a screen reader would then find them over the end of every row.
 */
@Composable
private fun DialLetterButtons(
    letters: List<Char>,
    letterDescription: (Char) -> String,
    onSelect: (Int) -> Unit,
    modifier: Modifier,
) {
    val label = stringResource(R.string.launcher_alphabet_rail_label)
    val viewConfiguration = LocalViewConfiguration.current
    val asDrawn = remember(viewConfiguration) {
        object : ViewConfiguration by viewConfiguration {
            override val minimumTouchTargetSize = DpSize.Zero
        }
    }
    CompositionLocalProvider(LocalViewConfiguration provides asDrawn) {
        Column(
            modifier
                .width(DialMargin)
                .fillMaxHeight()
                .layout { measurable, constraints ->
                    val scale = dialScale(constraints.maxHeight.toFloat(), letters.size)
                    val height = (scale.slot * letters.size).roundToInt().coerceAtMost(constraints.maxHeight)
                    val placeable = measurable.measure(Constraints.fixed(constraints.maxWidth, height))
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        placeable.place(0, (constraints.maxHeight - height) / 2)
                    }
                }
                .selectableGroup()
                .semantics { contentDescription = label },
        ) {
            letters.forEachIndexed { index, letter ->
                val description = letterDescription(letter)
                Box(
                    Modifier.weight(1f).width(DialMargin).semantics {
                        contentDescription = description
                        role = Role.Button
                        onClick {
                            onSelect(index)
                            true
                        }
                    },
                )
            }
        }
    }
}
