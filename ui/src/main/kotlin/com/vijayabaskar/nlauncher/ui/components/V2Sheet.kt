package com.vijayabaskar.nlauncher.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.dialog
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.V2BackdropCover
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.theme.glass
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * The close of a sheet or dialog: plays the exit once, tells the owner it has closed, then runs the
 * action that asked for the close. Closing again while the exit plays does nothing, so two quick
 * taps run one action. A surface taken out of composition part way through its exit still runs the
 * action, since the user has already made the choice.
 */
@Stable
internal class V2SurfaceExit {
    private var playExit: (() -> Unit)? = null
    private var pendingAction: (() -> Unit)? = null

    /** Whether the exit has started; false again when the surface is next shown. */
    var closing by mutableStateOf(false)
        private set

    fun attach(playExit: () -> Unit) {
        closing = false
        this.playExit = playExit
    }

    fun detach() {
        playExit = null
        takeAction()?.invoke()
    }

    fun close(action: (() -> Unit)? = null) {
        val play = playExit
        if (play == null) {
            // Nothing on screen to animate away.
            action?.invoke()
            return
        }
        if (closing) return
        closing = true
        pendingAction = action
        play()
    }

    /** The exit has played. The owner hides the surface first, so [close]'s action may open the next one. */
    fun finish(onDismiss: () -> Unit) {
        val action = takeAction()
        onDismiss()
        action?.invoke()
    }

    private fun takeAction(): (() -> Unit)? = pendingAction.also { pendingAction = null }
}

/**
 * State for [V2BottomSheet]: a no-bounce spring rise from the bottom edge, a stiffer close, and a
 * scrim that fades in and out on its own clock. Every animated value is read only in
 * graphics/layout lambdas; a drag or a close during the open continues from the current position.
 * A settle spring is cancelled by the next drag or exit so it can never fight the finger.
 */
@Stable
class V2SheetState {
    // Bounded at closed: an exit that carries a fling ends as the panel reaches the edge, instead of
    // swinging past it while the scrim's owner waits.
    internal val visible = Animatable(0f).apply { updateBounds(lowerBound = 0f) }
    internal val scrim = Animatable(0f)
    internal val pull = V2PullDismissState()
    internal val exit = V2SurfaceExit()

    /** Current open fraction (0 hidden, 1 fully shown); for tests and layout offsets. */
    val visibleFraction: Float get() = visible.value

    /** Current scrim opacity fraction; for tests and draw lambdas. */
    val scrimFraction: Float get() = scrim.value

    /** Current extra downward drag offset in pixels; for layout offsets and tests. */
    val dragPx: Float get() = pull.offsetPx

    /** Whether the exit has started. What acts on the tap itself, not through [closeThen], asks first. */
    val isClosing: Boolean get() = exit.closing

    /** Requests the sheet to play its exit and then call the sheet's dismiss callback. */
    fun requestClose() {
        exit.close()
    }

    /**
     * Closes the sheet the way Back does, then runs [action]: for a pick, a confirm or a button that
     * leads somewhere else. The dismiss callback runs first, so [action] may show the next surface,
     * with a state of its own. [action] runs once, even if the sheet leaves composition before its exit
     * ends; at once if the sheet is not showing; and not at all if it is already closing.
     */
    fun closeThen(action: () -> Unit) {
        exit.close(action)
    }

    /** Cancels any in-flight drag-settle spring so a new drag or exit owns the drag offset. */
    fun cancelSettle() {
        pull.cancelSettle()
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
            launch { visible.animateTo(1f, V2Motion.sheetEnterSpring) }
        }
    }

    internal suspend fun animateOut(disabled: Boolean) {
        cancelSettle()
        if (disabled) {
            visible.snapTo(0f)
            scrim.snapTo(0f)
            pull.reset()
            return
        }
        coroutineScope {
            launch {
                scrim.animateTo(0f, tween(V2Motion.scrimExitMs, easing = V2Motion.surfaceEasing))
            }
            // A pulled-down offset stays during the exit so the panel continues downward from
            // the finger, and at its speed, instead of rising or stalling before it leaves.
            launch {
                val downwardPx = pull.releaseVelocityPx.coerceAtLeast(0f)
                val perSecond = if (pull.extentPx > 0f) downwardPx / pull.extentPx else 0f
                // On top of the panel's own speed, so a close part way through the open turns it around.
                visible.animateTo(0f, V2Motion.sheetExitSpring, initialVelocity = visible.velocity - perSecond)
            }
        }
        pull.reset()
    }

    /**
     * Springs the panel back to rest after a below-threshold let-go. Cancelled by the next drag,
     * scrim tap, Back or close. Snaps immediately when animations are disabled.
     */
    fun settleDrag(scope: CoroutineScope, disabled: Boolean) {
        pull.settle(scope, disabled)
    }
}

@Composable
fun rememberV2SheetState(): V2SheetState = remember { V2SheetState() }

/**
 * The launcher's modal bottom sheet: a scrim that fades with the drag, an opaque panel with
 * rounded top corners drawn edge to edge under the navigation bar, rising on a no-bounce spring.
 * A downward pull started anywhere on the panel follows the finger and closes on distance or a
 * fling; a scrolling list inside hands over once it is at its top. Back and a scrim tap close it
 * too, and the surface behind blurs while it is open (see [V2BackdropCover]). [onDismiss] runs
 * once the exit has finished (immediately when animations are disabled).
 */
@Composable
fun V2BottomSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    state: V2SheetState = rememberV2SheetState(),
    title: String? = null,
    dragHandle: (@Composable () -> Unit)? = { V2SheetHandle() },
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = LauncherTheme.shapes.sheet
    val disabled = rememberAnimationsDisabled()
    val scope = rememberCoroutineScope()
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val currentDisabled by rememberUpdatedState(disabled)
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }

    DisposableEffect(state) {
        state.exit.attach {
            // Drop focus/IME before the panel moves so the keyboard does not resize it mid-exit.
            focusManager.clearFocus()
            keyboard?.hide()
            scope.launch {
                state.animateOut(currentDisabled)
                state.exit.finish(currentOnDismiss)
            }
        }
        onDispose { state.exit.detach() }
    }

    // After the effect above, which clears the last showing's exit from a state that is shown again.
    // Turning animations off part way through an exit must not bring the sheet back.
    LaunchedEffect(state, currentDisabled) {
        if (!state.exit.closing) state.animateIn(currentDisabled)
    }

    LaunchedEffect(focusRequester) {
        runCatching { focusRequester.requestFocus() }
    }

    // Once it is leaving, Back belongs to the page behind it.
    BackHandler(enabled = !state.exit.closing) { state.requestClose() }
    V2BackdropCover { state.scrim.value * (1f - state.pull.fraction) }

    val density = LocalDensity.current
    val windowHeight = LocalWindowInfo.current.containerSize.height
    val maxPanelHeight = with(density) { (windowHeight * MaxSheetFraction).toDp() }

    Box(modifier = modifier.fillMaxSize()) {
        V2Scrim(
            onDismiss = { state.requestClose() },
            alpha = { state.scrim.value * (1f - state.pull.fraction) },
        )
        // The panel reaches the bottom edge: the navigation bar inset is padding inside it, so no
        // strip of scrim shows below a square edge. Above the keyboard the IME inset already
        // covers the navigation bar, and the inner padding drops to zero.
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .imePadding(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    // A cap from the window, not the parent: a sheet opened inside a scrolling
                    // page gets unbounded height, and a lazy list in it would crash measuring.
                    .heightIn(max = maxPanelHeight)
                    .onSizeChanged { if (!state.exit.closing) state.pull.extentPx = it.height.toFloat() }
                    .offset {
                        val heightPx = state.pull.extentPx
                        val hidden = (1f - state.visible.value).coerceIn(0f, 1f)
                        IntOffset(0, (hidden * heightPx + state.pull.offsetPx).roundToInt())
                    }
                    .clip(shape)
                    .glass(shape, solid = true)
                    .semantics {
                        if (title != null) paneTitle = title
                        isTraversalGroup = true
                    }
                    .focusRequester(focusRequester)
                    .focusable()
                    .v2PullToDismiss(
                        state = state.pull,
                        onDismiss = { state.requestClose() },
                        enabled = !state.exit.closing,
                    ),
            ) {
                Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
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
            .padding(vertical = V2Spacing.sheetHandleVerticalPadding)
            .size(V2Spacing.sheetHandleWidth, V2Spacing.sheetHandleHeight)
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
    internal val exit = V2SurfaceExit()

    /** Current enter fraction (0 hidden, 1 shown); for tests and draw lambdas. */
    val progressFraction: Float get() = scaleProgress.value

    /** Current scrim opacity fraction; for tests and draw lambdas. */
    val scrimFraction: Float get() = scrim.value

    /** Current panel scale; read only in a graphics layer or tests. */
    val scale: Float get() = V2Motion.menuInitialScale + (1f - V2Motion.menuInitialScale) * scaleProgress.value

    /** Requests the dialog to play its exit and then call its dismiss callback. */
    fun requestClose() {
        exit.close()
    }

    /**
     * Closes the dialog the way Back does, then runs [action]: for a pick, a confirm or a button that
     * leads somewhere else. The dismiss callback runs first, so [action] may show the next surface,
     * with a state of its own. [action] runs once, even if the dialog leaves composition before its exit
     * ends; at once if the dialog is not showing; and not at all if it is already closing.
     */
    fun closeThen(action: () -> Unit) {
        exit.close(action)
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
 * The shared v2 dialog: a scrim, and an opaque hairlined panel that scales in from 0.95 and
 * fades, leaving faster ([V2Motion.menuExitMs] against [V2Motion.menuEnterMs]). The panel caps its
 * height to the space on screen and scrolls, so long messages and buttons stay reachable in
 * landscape and at large font scales. Back, a tap on the scrim and [V2DialogState.requestClose]
 * all close it; [onDismiss] runs after the exit, and [V2DialogState.closeThen] runs an action
 * after that.
 */
@Composable
fun V2Dialog(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    state: V2DialogState = rememberV2DialogState(),
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = LauncherTheme.shapes.dialog
    val disabled = rememberAnimationsDisabled()
    val scope = rememberCoroutineScope()
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val currentDisabled by rememberUpdatedState(disabled)
    val focusRequester = remember { FocusRequester() }

    DisposableEffect(state) {
        state.exit.attach {
            scope.launch {
                state.animateOut(currentDisabled)
                state.exit.finish(currentOnDismiss)
            }
        }
        onDispose { state.exit.detach() }
    }

    // In this order for the reason given in [V2BottomSheet].
    LaunchedEffect(state, currentDisabled) {
        if (!state.exit.closing) state.animateIn(currentDisabled)
    }

    LaunchedEffect(focusRequester) {
        runCatching { focusRequester.requestFocus() }
    }

    // Once it is leaving, Back belongs to the page behind it.
    BackHandler(enabled = !state.exit.closing) { state.requestClose() }
    V2BackdropCover { state.scrim.value }

    // The dialog is composed inside scrolling settings pages, where parent constraints have no
    // maximum height. Size the panel cap from the window, not the parent.
    val density = LocalDensity.current
    val windowHeight = LocalWindowInfo.current.containerSize.height
    val maxPanelHeight = with(density) {
        (windowHeight.toDp() - V2Spacing.dialogPaddingVertical * 2).coerceAtLeast(0.dp)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        V2Scrim(onDismiss = { state.requestClose() }, alpha = { state.scrim.value })
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(
                    horizontal = V2Spacing.dialogPaddingHorizontal,
                    vertical = V2Spacing.dialogPaddingVertical,
                )
                .widthIn(max = V2Spacing.dialogMaxWidth)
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
                .glass(shape, solid = true)
                .semantics {
                    dialog()
                    if (title != null) paneTitle = title
                    isTraversalGroup = true
                }
                .focusRequester(focusRequester)
                .focusable()
                .verticalScroll(rememberScrollState())
                .padding(V2Spacing.dialogPadding),
            verticalArrangement = Arrangement.spacedBy(V2Spacing.dialogSpacing),
            content = content,
        )
    }
}

/** The tallest a bottom sheet's panel grows, as a share of the window height. */
private const val MaxSheetFraction = 0.9f
