package com.vijayabaskar.nlauncher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.V2Radii
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs

// ---------------------------------------------------------------------------------------------
// Enter once per open
// ---------------------------------------------------------------------------------------------

/**
 * Keeps one [V2ListEnterState] per item id for the life of a surface, so a list or grid entrance
 * runs once when the surface opens and never replays on recomposition, filtering or scrolling an
 * item out of a lazy list and back in. Once an item has settled the entrance is over, and an item
 * seen for the first time after that starts in place: rows scrolled to, or a section that loads
 * late, must not fade in under the reader. Read [fractionOf] only inside a draw/layout lambda or
 * in tests.
 */
@Stable
class V2EnterOnce {
    private val states = mutableMapOf<Any, V2ListEnterState>()
    private val indexes = mutableMapOf<Any, Int>()

    // The first item to settle ends the entrance, not the last: a row scrolled away part way
    // through never settles. Rows already on their way in still finish. Not snapshot state, since
    // it only decides how a later row starts and must not recompose the ones on screen.
    private var settled = false

    fun stateFor(key: Any): V2ListEnterState = states.getOrPut(key) {
        V2ListEnterState(initialProgress = if (settled) 1f else 0f, onSettled = { settled = true })
    }

    /** Stable stagger index assigned when the item first appears; capped by the motion token. */
    fun indexFor(key: Any): Int = indexes.getOrPut(key) { indexes.size }

    fun fractionOf(key: Any): Float = states[key]?.fraction ?: 0f
}

@Composable
fun rememberV2EnterOnce(): V2EnterOnce = remember { V2EnterOnce() }

// ---------------------------------------------------------------------------------------------
// Pop on change (keycap, Enter button)
// ---------------------------------------------------------------------------------------------

/**
 * Pops the element once when it first appears with a non-null [key] (null -> non-null), never on
 * every label change: keyboard-driven labels change on almost every keystroke, so they get no
 * per-key pop. The scale is read only in the graphics layer, and a disabled animation or a key
 * becoming null snaps straight to rest. Retargeting mid-pop continues from the current value.
 */
@Composable
fun Modifier.v2PopOnChange(
    key: Any?,
    enabled: Boolean = true,
): Modifier {
    val disabled = rememberAnimationsDisabled()
    val active = enabled && !disabled
    val present = key != null
    val scale = remember { Animatable(1f) }
    LaunchedEffect(present, active) {
        if (!active || !present) {
            scale.snapTo(1f)
            return@LaunchedEffect
        }
        scale.animateTo(0.9f, tween(60, easing = V2Motion.smallStateEasing))
        scale.animateTo(1f, V2Motion.pressReleaseSpring)
    }
    return graphicsLayer {
        if (active && present) {
            scaleX = scale.value
            scaleY = scale.value
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Moving highlight plate
// ---------------------------------------------------------------------------------------------

/**
 * Position and opacity of the best-match highlight plate. All four edges animate in layout/draw
 * phase; a new target retargets the same [Animatable]s from their current values, so an
 * interrupted move never jumps.
 */
@Stable
class V2HighlightState {
    private val left = Animatable(0f)
    private val top = Animatable(0f)
    private val right = Animatable(0f)
    private val bottom = Animatable(0f)
    private val alpha = Animatable(0f)

    val leftValue: Float get() = left.value
    val topValue: Float get() = top.value
    val rightValue: Float get() = right.value
    val bottomValue: Float get() = bottom.value
    val alphaValue: Float get() = alpha.value

    val bounds: Rect get() = Rect(leftValue, topValue, rightValue, bottomValue)

    suspend fun show(
        target: Rect,
        animate: Boolean,
        springSpec: androidx.compose.animation.core.SpringSpec<Float> = highlightSpring,
    ) {
        if (!animate) {
            left.snapTo(target.left)
            top.snapTo(target.top)
            right.snapTo(target.right)
            bottom.snapTo(target.bottom)
            alpha.snapTo(1f)
            return
        }
        if (alpha.value == 0f) {
            left.snapTo(target.left)
            top.snapTo(target.top)
            right.snapTo(target.right)
            bottom.snapTo(target.bottom)
            alpha.animateTo(1f, tween(V2Motion.smallStateDurationMs, easing = V2Motion.smallStateEasing))
            return
        }
        coroutineScope {
            launch { left.animateTo(target.left, springSpec) }
            launch { top.animateTo(target.top, springSpec) }
            launch { right.animateTo(target.right, springSpec) }
            launch { bottom.animateTo(target.bottom, springSpec) }
        }
    }

    internal suspend fun hide(animate: Boolean = true) {
        if (!animate) {
            alpha.snapTo(0f)
            return
        }
        alpha.animateTo(0f, tween(V2Motion.pressDurationMs, easing = V2Motion.pressEasing))
    }

    companion object {
        val highlightSpring = spring<Float>(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium)
    }
}

@Composable
fun rememberV2HighlightState(): V2HighlightState = remember { V2HighlightState() }

/**
 * Draws the moving highlight plate behind the caller's children. The plate uses the glass fill
 * and hairline of a top-hit row; the corner radius is [V2Radii.row] unless overridden.
 */
@Composable
fun Modifier.v2HighlightPlate(
    state: V2HighlightState,
    cornerRadius: Dp = V2Radii.row,
): Modifier {
    val colors = LauncherTheme.colors
    val density = LocalDensity.current
    val stroke = remember(density) { Stroke(width = with(density) { 1.dp.toPx() }) }
    return drawBehind {
        val alpha = state.alphaValue
        if (alpha <= 0f) return@drawBehind
        val left = state.leftValue
        val top = state.topValue
        val width = state.rightValue - left
        val height = state.bottomValue - top
        if (width <= 0f || height <= 0f) return@drawBehind
        val radius = CornerRadius(cornerRadius.toPx())
        val topLeft = androidx.compose.ui.geometry.Offset(left, top)
        val size = Size(width, height)
        drawRoundRect(
            color = colors.glass,
            topLeft = topLeft,
            size = size,
            cornerRadius = radius,
            alpha = alpha,
        )
        drawRoundRect(
            color = colors.glassLine,
            topLeft = topLeft,
            size = size,
            cornerRadius = radius,
            alpha = alpha,
            style = stroke,
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Answer value settle
// ---------------------------------------------------------------------------------------------

/**
 * Settles an answer figure in once when it first appears: fade and a small rise + scale over
 * [V2Motion.surfaceEnterMs]. It runs only on first composition, never when the value changes while
 * the user keeps typing, so a long expression does not animate on each keystroke.
 */
@Composable
fun Modifier.v2AnswerSettle(enabled: Boolean = true): Modifier {
    val disabled = rememberAnimationsDisabled()
    val active = enabled && !disabled
    val progress = remember { Animatable(if (active) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (!active) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        progress.animateTo(1f, tween(V2Motion.surfaceEnterMs, easing = V2Motion.surfaceEasing))
    }
    return graphicsLayer {
        val p = if (active) progress.value else 1f
        alpha = p
        scaleX = 0.96f + 0.04f * p
        scaleY = 0.96f + 0.04f * p
        translationY = (1f - p) * 8.dp.toPx()
    }
}

/** Wraps content in a box that carries a moving highlight plate; used by tests and screens. */
@Composable
fun V2HighlightPlateBox(
    state: V2HighlightState,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = V2Radii.row,
    content: @Composable () -> Unit,
) {
    Box(modifier = modifier.v2HighlightPlate(state, cornerRadius), content = { content() })
}

// ---------------------------------------------------------------------------------------------
// Rise in (sheet content such as the tag editor)
// ---------------------------------------------------------------------------------------------

/**
 * Springs content up into place from [distance] below with a fast fade. Used for content that
 * replaces the inside of a sheet (the tag editor), so the switch reads as coming from below.
 */
@Composable
fun Modifier.v2RiseIn(
    enabled: Boolean = true,
    distance: Dp = 24.dp,
    springSpec: SpringSpec<Float> = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
): Modifier {
    val disabled = rememberAnimationsDisabled()
    val active = enabled && !disabled
    val progress = remember { Animatable(if (active) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (!active) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        progress.animateTo(1f, springSpec)
    }
    return graphicsLayer {
        val p = if (active) progress.value else 1f
        alpha = p.coerceIn(0f, 1f)
        translationY = (1f - p) * distance.toPx()
    }
}

// ---------------------------------------------------------------------------------------------
// Re-rank placement (non-lazy results column)
// ---------------------------------------------------------------------------------------------

/**
 * Placement animation for a column of re-ranked rows: remembers each row's last layout y and
 * briefly translates a row from its old y to its new one with a spring. The translation is read
 * only in a graphics layer, so a re-rank animates without recomposing the list, and a second
 * re-rank mid-flight retargets the same [Animatable] from its current offset.
 */
@Stable
class V2PlacementState {
    private val lastY = HashMap<Any, Float>()
    private val shifts = HashMap<Any, Animatable<Float, *>>()
    private val fallback = Animatable(0f)

    internal fun shiftFor(key: Any): Animatable<Float, *> = shifts.getOrPut(key) { Animatable(0f) }

    fun shiftOf(key: Any): Float = shifts[key]?.value ?: 0f

    internal fun onPlaced(key: Any, y: Float, scope: CoroutineScope, disabled: Boolean) {
        val shift = shiftFor(key)
        val previous = lastY.put(key, y)
        if (previous == null) {
            scope.launch(start = CoroutineStart.UNDISPATCHED) { shift.snapTo(0f) }
            return
        }
        if (previous == y) return
        if (disabled) {
            scope.launch(start = CoroutineStart.UNDISPATCHED) { shift.snapTo(0f) }
            return
        }
        val start = previous - y + shift.value
        if (abs(start) < 0.5f) {
            scope.launch(start = CoroutineStart.UNDISPATCHED) { shift.snapTo(0f) }
            return
        }
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            shift.snapTo(start)
            shift.animateTo(0f, V2Motion.placementSpring)
        }
    }
}

@Composable
fun rememberV2PlacementState(): V2PlacementState = remember { V2PlacementState() }

/**
 * Animates a row's visual position when its layout y changes (re-rank or filter) on the next
 * composition; place outside the row's own graphics modifiers so row content stays put.
 *
 * Set [anchorBottom] for a column drawn up from the bottom of the screen: a row is then measured
 * from the column's bottom edge, so rows that stay put on screen while rows above them come and
 * go do not slide. Measured from the top, every keystroke moved the whole list.
 */
@Composable
fun Modifier.v2AnimatePlacement(
    key: Any,
    state: V2PlacementState,
    enabled: Boolean = true,
    anchorBottom: Boolean = false,
): Modifier {
    val disabled = rememberAnimationsDisabled()
    val active = enabled && !disabled
    val scope = rememberCoroutineScope()
    val shift = state.shiftFor(key)
    return this
        .onGloballyPositioned { coordinates ->
            val top = coordinates.positionInParent().y
            val parentHeight = coordinates.parentLayoutCoordinates?.size?.height
            val y = if (anchorBottom && parentHeight != null) top - parentHeight else top
            state.onPlaced(key, y, scope, !active)
        }
        .graphicsLayer {
            if (active) translationY = shift.value
        }
}
