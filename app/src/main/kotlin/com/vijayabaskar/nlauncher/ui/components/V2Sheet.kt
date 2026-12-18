package com.vijayabaskar.nlauncher.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.glass
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * State for [V2BottomSheet]: a spring rise from the bottom edge (slight settle bounce), a faster
 * ease-out close, and a scrim that fades in and out on its own clock. Every animated value is
 * read only in graphics/layout lambdas; a drag or a close during the open continues from the
 * current position.
 */
@Stable
class V2SheetState {
    internal val visible = Animatable(0f)
    internal val scrim = Animatable(0f)
    internal val dragOffset = mutableFloatStateOf(0f)
    internal var closeRequester: (() -> Unit)? = null

    /** Current open fraction (0 hidden, 1 fully shown); for tests and layout offsets. */
    val visibleFraction: Float get() = visible.value

    /** Current scrim opacity fraction; for tests and draw lambdas. */
    val scrimFraction: Float get() = scrim.value

    /** Current extra downward drag offset in pixels; for layout offsets and tests. */
    val dragPx: Float get() = dragOffset.floatValue

    /** Requests the sheet to play its exit and then call the sheet's dismiss callback. */
    fun requestClose() {
        closeRequester?.invoke()
    }

    internal suspend fun animateIn(disabled: Boolean) {
        if (disabled) {
            visible.snapTo(1f)
            scrim.snapTo(1f)
            return
        }
        coroutineScope {
            launch {
                scrim.animateTo(1f, tween(V2Motion.scrimEnterMs, easing = V2Motion.surfaceEasing))
            }
            launch {
                visible.animateTo(
                    1f,
                    spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
                )
            }
        }
    }

    internal suspend fun animateOut(disabled: Boolean) {
        if (disabled) {
            visible.snapTo(0f)
            scrim.snapTo(0f)
            dragOffset.floatValue = 0f
            return
        }
        coroutineScope {
            launch {
                scrim.animateTo(0f, tween(V2Motion.scrimExitMs, easing = V2Motion.surfaceEasing))
            }
            launch {
                // Keep a pulled-down offset during the exit so the panel continues downward from
                // the finger instead of rising before it leaves.
                visible.animateTo(
                    0f,
                    tween(V2Motion.sheetExitMs, easing = V2Motion.sheetEasing),
                )
            }
        }
        dragOffset.floatValue = 0f
    }

    internal suspend fun settleDrag() {
        val start = dragOffset.floatValue
        if (start == 0f) return
        animate(
            initialValue = start,
            targetValue = 0f,
            animationSpec = V2Motion.dragSettleSpring,
        ) { value, _ ->
            dragOffset.floatValue = value
        }
    }
}

@Composable
fun rememberV2SheetState(): V2SheetState = remember { V2SheetState() }

/**
 * The launcher's modal bottom sheet: a scrim that fades, a panel that springs from the bottom
 * edge and leaves in [V2Motion.sheetExitMs], a drag handle that can be pulled down to dismiss,
 * and Back closing it. [onDismiss] runs once the exit has finished (immediately when animations
 * are disabled).
 */
@Composable
fun V2BottomSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    state: V2SheetState = rememberV2SheetState(),
    dragHandle: (@Composable () -> Unit)? = { V2SheetHandle() },
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LauncherTheme.colors
    val shape = LauncherTheme.shapes.sheet
    val disabled = rememberAnimationsDisabled()
    val scope = rememberCoroutineScope()
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val currentDisabled by rememberUpdatedState(disabled)
    val closing = remember { mutableStateOf(false) }
    val panelHeight = remember { mutableIntStateOf(0) }

    LaunchedEffect(state, currentDisabled) {
        state.animateIn(currentDisabled)
    }

    DisposableEffect(state) {
        state.closeRequester = {
            if (!closing.value) {
                closing.value = true
                scope.launch {
                    state.animateOut(currentDisabled)
                    currentOnDismiss()
                }
            }
        }
        onDispose { state.closeRequester = null }
    }

    BackHandler { state.requestClose() }

    val density = LocalDensity.current
    val windowHeight = LocalWindowInfo.current.containerSize.height
    val maxPanelHeight = with(density) { (windowHeight * MaxSheetFraction).toDp() }

    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = state.scrim.value }
                .background(colors.scrimGlass)
                .clickable(interactionSource = null, indication = null) { state.requestClose() },
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    // A cap from the window, not the parent: a sheet opened inside a scrolling
                    // page gets unbounded height, and a lazy list in it would crash measuring.
                    .heightIn(max = maxPanelHeight)
                    .onSizeChanged { panelHeight.intValue = it.height }
                    .offset {
                        val heightPx = panelHeight.intValue.toFloat()
                        val hidden = (1f - state.visible.value).coerceIn(0f, 1f)
                        IntOffset(0, (hidden * heightPx + state.dragOffset.floatValue).roundToInt())
                    }
                    .clip(shape)
                    .then(
                        if (LauncherTheme.isLauncher) {
                            Modifier.glass(shape)
                        } else {
                            Modifier.background(colors.tile)
                        },
                    )
                    .pointerInput(state) {
                        detectVerticalDragGestures(
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                state.dragOffset.floatValue =
                                    (state.dragOffset.floatValue + dragAmount).coerceAtLeast(0f)
                            },
                            onDragEnd = {
                                val threshold = panelHeight.intValue * 0.2f
                                if (state.dragOffset.floatValue > threshold) {
                                    state.requestClose()
                                } else {
                                    scope.launch { state.settleDrag() }
                                }
                            },
                            onDragCancel = {
                                scope.launch { state.settleDrag() }
                            },
                        )
                    },
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (dragHandle != null) {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            dragHandle()
                        }
                    }
                    content()
                }
            }
        }
    }
}

/** The shared 32 x 4 drag handle at the top of a v2 sheet. */
@Composable
fun V2SheetHandle(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .padding(vertical = 12.dp)
            .size(width = 32.dp, height = 4.dp)
            .clip(LauncherTheme.shapes.pill)
            .background(LauncherTheme.colors.text3),
    )
}

/**
 * State for [V2Dialog]: scales and fades in from [V2Motion.menuInitialScale] over
 * [V2Motion.menuEnterMs] and leaves faster in [V2Motion.menuExitMs]; the scrim fades on its own
 * clock. Values are read only in graphics layers so the animation never recomposes.
 */
@Stable
class V2DialogState {
    internal val scaleProgress = Animatable(0f)
    internal val scrim = Animatable(0f)
    internal var closeRequester: (() -> Unit)? = null

    /** Current enter fraction (0 hidden, 1 shown); for tests and draw lambdas. */
    val progressFraction: Float get() = scaleProgress.value

    /** Current scrim opacity fraction; for tests and draw lambdas. */
    val scrimFraction: Float get() = scrim.value

    /** Current panel scale; read only in a graphics layer or tests. */
    val scale: Float get() = V2Motion.menuInitialScale + (1f - V2Motion.menuInitialScale) * scaleProgress.value

    /** Requests the dialog to play its exit and then call its dismiss callback. */
    fun requestClose() {
        closeRequester?.invoke()
    }

    internal suspend fun animateIn(disabled: Boolean) {
        if (disabled) {
            scaleProgress.snapTo(1f)
            scrim.snapTo(1f)
            return
        }
        coroutineScope {
            launch {
                scrim.animateTo(1f, tween(V2Motion.scrimEnterMs, easing = V2Motion.surfaceEasing))
            }
            launch {
                scaleProgress.animateTo(1f, tween(V2Motion.menuEnterMs, easing = V2Motion.menuEasing))
            }
        }
    }

    internal suspend fun animateOut(disabled: Boolean) {
        if (disabled) {
            scaleProgress.snapTo(0f)
            scrim.snapTo(0f)
            return
        }
        coroutineScope {
            launch {
                scrim.animateTo(0f, tween(V2Motion.scrimExitMs, easing = V2Motion.surfaceEasing))
            }
            launch {
                scaleProgress.animateTo(0f, tween(V2Motion.menuExitMs, easing = V2Motion.menuEasing))
            }
        }
    }
}

@Composable
fun rememberV2DialogState(): V2DialogState = remember { V2DialogState() }

/**
 * The shared v2 dialog: a glass-scrim scrim, and a v2-tile panel that scales in from 0.95 and
 * fades, leaving faster ([V2Motion.menuExitMs] against [V2Motion.menuEnterMs]). Back, a tap on the
 * scrim and [V2DialogState.requestClose] all close it; [onDismiss] runs after the exit.
 */
@Composable
fun V2Dialog(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    state: V2DialogState = rememberV2DialogState(),
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LauncherTheme.colors
    val shape = LauncherTheme.shapes.group
    val disabled = rememberAnimationsDisabled()
    val scope = rememberCoroutineScope()
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val currentDisabled by rememberUpdatedState(disabled)
    val closing = remember { mutableStateOf(false) }

    LaunchedEffect(state, currentDisabled) {
        state.animateIn(currentDisabled)
    }

    DisposableEffect(state) {
        state.closeRequester = {
            if (!closing.value) {
                closing.value = true
                scope.launch {
                    state.animateOut(currentDisabled)
                    currentOnDismiss()
                }
            }
        }
        onDispose { state.closeRequester = null }
    }

    BackHandler { state.requestClose() }

    val density = LocalDensity.current
    val windowHeight = LocalWindowInfo.current.containerSize.height
    val maxPanelHeight = with(density) { (windowHeight * MaxSheetFraction).toDp() }

    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = state.scrim.value }
                .background(colors.scrimGlass)
                .clickable(interactionSource = null, indication = null) { state.requestClose() },
        )
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 24.dp, vertical = 32.dp)
                .widthIn(max = 340.dp)
                .fillMaxWidth()
                .heightIn(max = maxPanelHeight)
                .graphicsLayer {
                    val progress = state.scaleProgress.value
                    alpha = progress
                    val scale = state.scale
                    scaleX = scale
                    scaleY = scale
                }
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) awaitPointerEvent()
                    }
                }
                .clip(shape)
                .background(colors.tile)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            content = content,
        )
    }
}

/** The tallest a bottom sheet's panel grows, as a share of the window height. */
private const val MaxSheetFraction = 0.9f
