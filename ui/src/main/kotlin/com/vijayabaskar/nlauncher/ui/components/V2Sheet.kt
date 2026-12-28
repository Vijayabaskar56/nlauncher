package com.vijayabaskar.nlauncher.ui.components

import android.view.WindowManager
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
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
import androidx.compose.runtime.SideEffect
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.translate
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
import androidx.compose.ui.window.DialogWindowProvider
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.V2BackdropCover
import com.vijayabaskar.nlauncher.theme.V2SheetTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.theme.inSheet
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * The two ways a sheet or dialog closes. A dismissal (Back, the scrim, a pull, Cancel) plays the
 * exit and then tells the owner. An answer (a pick, Confirm, Save) tells the owner and acts in one
 * call, with no exit. The first of them wins: a closing surface hears nothing more, so two quick
 * taps act once, even when the second lands after the owner has hidden it.
 */
@Stable
internal class V2SurfaceExit {
    private var playExit: (() -> Unit)? = null
    private var leaveAtOnce: (() -> Unit)? = null

    /** Whether the surface has begun to close; false again only when it is next shown. */
    var closing by mutableStateOf(false)
        private set

    fun attach(playExit: () -> Unit, leaveAtOnce: () -> Unit) {
        closing = false
        this.playExit = playExit
        this.leaveAtOnce = leaveAtOnce
    }

    fun detach() {
        playExit = null
        leaveAtOnce = null
    }

    fun dismiss() {
        val play = playExit ?: return
        if (closing) return
        closing = true
        play()
    }

    fun answer(action: () -> Unit) {
        if (closing) return
        closing = true
        // The owner hides the surface first, so the action may open the next one.
        leaveAtOnce?.invoke()
        action()
    }
}

/**
 * State for [V2BottomSheet]: one no-bounce spring up from the bottom edge and back down, with the
 * scrim on the same fraction. Every animated value is read only in graphics/layout lambdas; a drag or
 * a close during the open continues from the current position.
 */
@Stable
class V2SheetState internal constructor(internal val growth: V2SheetGrowth?) {
    constructor() : this(growth = null)

    internal var visible by mutableStateOf(hiddenSheet())
        private set
    internal val pull = V2PullDismissState(growth)
    internal var back by mutableStateOf(V2BackCard())
        private set
    internal val exit = V2SurfaceExit()

    /** Current open fraction (0 hidden, 1 fully shown); for tests and layout offsets. */
    val visibleFraction: Float get() = visible.value

    /** Current scrim opacity fraction: it follows the panel, and the finger pulling it or swiping Back. */
    val scrimFraction: Float get() = visible.value * (1f - pull.fraction) * (1f - backShare)

    /** Current extra downward drag offset in pixels; for layout offsets and tests. */
    val dragPx: Float get() = pull.offsetPx + backShare * pull.extentPx

    /** How far a Back swipe has drawn the sheet down, as a share of its own height. */
    private val backShare: Float get() = back.progress * BackSwipeFraction

    /** Whether the sheet is on its way out. A Back handler inside it gives way then, so Back reaches the page behind. */
    val isClosing: Boolean get() = exit.closing

    /** Requests the sheet to play its exit and then call the sheet's dismiss callback. */
    fun requestClose() {
        exit.dismiss()
    }

    /**
     * Answers the sheet, for a pick, a save or a button that leads somewhere else: calls the dismiss
     * callback and then [action], both now and with no exit. [action] may show the next surface, with
     * a state of its own. A sheet that is already closing ignores it.
     */
    fun closeThen(action: () -> Unit) {
        exit.answer(action)
    }

    /** Back to hidden once the sheet is gone, however far it had come in: an answer plays no exit. */
    internal fun reset() {
        visible = hiddenSheet()
        pull.reset()
        back = V2BackCard()
    }

    internal suspend fun animateIn(disabled: Boolean) {
        if (disabled) visible.snapTo(1f) else visible.animateTo(1f, V2Motion.settle())
    }

    internal suspend fun animateOut(disabled: Boolean) {
        pull.cancelSettle()
        if (disabled) {
            visible.snapTo(0f)
        } else {
            // A pulled-down offset stays during the exit so the panel continues downward from
            // the finger, and at its speed, instead of rising or stalling before it leaves.
            val downwardPx = pull.releaseVelocityPx.coerceAtLeast(0f)
            val perSecond = if (pull.extentPx > 0f) downwardPx / pull.extentPx else 0f
            // On top of the panel's own speed, so a close part way through the open turns it around.
            visible.animateTo(0f, V2Motion.settle(), initialVelocity = visible.velocity - perSecond)
        }
        pull.reset()
    }
}

/**
 * Bounded at closed: an exit that carries a fling ends as the panel reaches the edge, instead of
 * swinging past it while the sheet's owner waits.
 */
private fun hiddenSheet() = Animatable(0f).apply { updateBounds(lowerBound = 0f) }

/**
 * [opensPartway] is for a long list to pick from: the sheet opens over [OpeningSheetFraction] of the
 * screen, in reach of a thumb, and grows to its full height as the list is dragged up.
 */
@Composable
fun rememberV2SheetState(opensPartway: Boolean = false): V2SheetState =
    remember { V2SheetState(growth = if (opensPartway) V2SheetGrowth() else null) }

/**
 * Leaves what is under it in view but out of reach once [leaving], so a touch there goes to the page
 * behind. Compose finds what a touch hits by where things are laid out, so this lays the panel out far
 * below the screen and draws it back in its place. Goes before the panel's own graphics layer.
 */
private fun Modifier.outOfReach(leaving: Boolean): Modifier {
    val away = if (leaving) OutOfReachPx else 0
    return this
        .offset { IntOffset(0, away) }
        .drawWithContent { translate(top = -away.toFloat()) { this@drawWithContent.drawContent() } }
}

/** Taller than any screen. */
private const val OutOfReachPx = 20_000

/**
 * Lets touches past the window a sheet or dialog has to itself, as in Settings, once it is [leaving].
 * That window covers the page and would hold every touch, whatever is under it. It keeps the focus,
 * so Back still comes to it.
 */
@Composable
private fun OwnWindowOutOfReach(leaving: Boolean) {
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window ?: return
    SideEffect {
        val untouchable = WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        window.setFlags(if (leaving) untouchable else 0, untouchable)
    }
}

/**
 * The launcher's modal bottom sheet: a scrim that fades with the drag, an opaque panel with
 * rounded top corners drawn edge to edge under the navigation bar, rising on a no-bounce spring.
 * Its contents are a [V2SheetLayout], in the colours of [V2SheetTheme].
 * A downward pull started anywhere on the panel follows the finger and closes on distance or a
 * fling; a scrolling list inside hands over once it is at its top. Back, which draws the panel down
 * and smaller as the finger swipes, and a scrim tap close it
 * too, and the surface behind blurs while it is open (see [V2BackdropCover]). [onDismiss] must hide
 * the sheet; it runs once the exit has finished, or at once for an answer ([V2SheetState.closeThen]).
 * While it leaves, Back and every touch go to the page behind.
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

    DisposableEffect(state) {
        // Drop focus/IME before the panel moves so the keyboard does not resize it mid-exit.
        val lowerKeyboard = {
            focusManager.clearFocus()
            keyboard?.hide()
        }
        state.exit.attach(
            playExit = {
                lowerKeyboard()
                scope.launch {
                    state.animateOut(currentDisabled)
                    currentOnDismiss()
                }
            },
            leaveAtOnce = {
                lowerKeyboard()
                currentOnDismiss()
            },
        )
        onDispose {
            state.exit.detach()
            state.reset()
        }
    }

    // After the effect above, which clears the last showing's exit from a state that is shown again.
    // Turning animations off part way through an exit must not bring the sheet back.
    LaunchedEffect(state, currentDisabled) {
        if (!state.exit.closing) state.animateIn(currentDisabled)
    }

    // Once it is leaving, Back and touches belong to the page behind it.
    val leaving = state.exit.closing
    V2BackCardHandler(
        card = state.back,
        enabled = !leaving,
        canReturn = { !state.exit.closing },
        onBack = state::requestClose,
    )
    OwnWindowOutOfReach(leaving)
    V2BackdropCover { state.scrimFraction }

    val density = LocalDensity.current
    val windowHeight = LocalWindowInfo.current.containerSize.height
    val maxPanelHeight = with(density) { (windowHeight * MaxSheetFraction).toDp() }
    val ground = LauncherTheme.colors.inSheet().bg

    Box(modifier = modifier.fillMaxSize()) {
        V2Scrim(
            onDismiss = if (leaving) null else state::requestClose,
            alpha = { state.scrimFraction },
        )
        // The panel reaches the bottom edge: the navigation bar inset is padding inside it, so no
        // strip of scrim shows below a square edge. Above the keyboard the IME inset already
        // covers the navigation bar, and the inner padding drops to zero.
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = V2Spacing.sheetMaxWidth)
                .fillMaxWidth()
                .outOfReach(leaving)
                .imePadding(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    // A cap from the window, not the parent: a sheet opened inside a scrolling
                    // page gets unbounded height, and a lazy list in it would crash measuring.
                    .heightIn(max = maxPanelHeight)
                    .then(state.growth?.height(openingPx = windowHeight * OpeningSheetFraction) ?: Modifier)
                    .onSizeChanged { if (!state.exit.closing) state.pull.extentPx = it.height.toFloat() }
                    .offset {
                        val heightPx = state.pull.extentPx
                        val hidden = (1f - state.visible.value).coerceIn(0f, 1f)
                        IntOffset(0, (hidden * heightPx + state.dragPx).roundToInt())
                    }
                    // From its foot, which stays on the bottom edge or below it.
                    .graphicsLayer {
                        val scale = v2BackScale(state.back.progress)
                        scaleX = scale
                        scaleY = scale
                        transformOrigin = TransformOrigin(0.5f, 1f)
                    }
                    .clip(shape)
                    .background(ground)
                    .semantics {
                        if (title != null) paneTitle = title
                        isTraversalGroup = true
                    }
                    .v2ModalFocus()
                    .v2PullToDismiss(
                        state = state.pull,
                        onDismiss = { state.requestClose() },
                        enabled = !leaving,
                    ),
            ) {
                V2SheetTheme {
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
 * State for [V2Dialog]: it and its scrim fade in on [V2Motion.enter] as it grows from
 * [V2Motion.startScale], and leave on [V2Motion.fast]. Read only in graphics layers, so the animation
 * never recomposes.
 */
@Stable
class V2DialogState {
    private var progress by mutableStateOf(Animatable(0f))
    internal var back by mutableStateOf(V2BackCard())
        private set
    internal val exit = V2SurfaceExit()

    /** Current enter fraction (0 hidden, 1 shown), which is also the scrim's; for tests and draw lambdas. */
    val progressFraction: Float get() = progress.value

    /** Current panel scale, which a Back swipe takes down with it; read only in a graphics layer or tests. */
    val scale: Float get() = (V2Motion.startScale + (1f - V2Motion.startScale) * progress.value) * v2BackScale(back.progress)

    /** Requests the dialog to play its exit and then call its dismiss callback. */
    fun requestClose() {
        exit.dismiss()
    }

    /** Answers the dialog, as [V2SheetState.closeThen] does a sheet: dismisses it, then runs [action], both now. */
    fun closeThen(action: () -> Unit) {
        exit.answer(action)
    }

    /** Back to hidden once the dialog is gone, however far it had come in: an answer plays no exit. */
    internal fun reset() {
        progress = Animatable(0f)
        back = V2BackCard()
    }

    internal suspend fun animateIn(disabled: Boolean) {
        if (disabled) progress.snapTo(1f) else progress.animateTo(1f, V2Motion.enter())
    }

    internal suspend fun animateOut(disabled: Boolean) {
        if (disabled) progress.snapTo(0f) else progress.animateTo(0f, V2Motion.fast())
    }
}

@Composable
fun rememberV2DialogState(): V2DialogState = remember { V2DialogState() }

/**
 * The shared v2 dialog: a scrim, and an opaque panel in a sheet's colours that moves as [V2DialogState]
 * says and takes no touch while it leaves, like [V2BottomSheet]. The panel caps its height to the space on
 * screen and scrolls, so long messages and buttons stay reachable in landscape and at large font
 * scales. Back, which shrinks the panel as the finger swipes, a tap on the scrim and [V2DialogState.requestClose] dismiss it. [onDismiss] must hide
 * it; it runs once the exit has finished, or at once for an answer ([V2DialogState.closeThen]).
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

    DisposableEffect(state) {
        state.exit.attach(
            playExit = {
                scope.launch {
                    state.animateOut(currentDisabled)
                    currentOnDismiss()
                }
            },
            leaveAtOnce = { currentOnDismiss() },
        )
        onDispose {
            state.exit.detach()
            state.reset()
        }
    }

    // In this order for the reason given in [V2BottomSheet].
    LaunchedEffect(state, currentDisabled) {
        if (!state.exit.closing) state.animateIn(currentDisabled)
    }

    // Once it is leaving, Back and touches belong to the page behind it.
    val leaving = state.exit.closing
    V2BackCardHandler(
        card = state.back,
        enabled = !leaving,
        canReturn = { !state.exit.closing },
        onBack = state::requestClose,
    )
    OwnWindowOutOfReach(leaving)
    V2BackdropCover { state.progressFraction }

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
        V2Scrim(onDismiss = if (leaving) null else state::requestClose, alpha = { state.progressFraction })
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .outOfReach(leaving)
                .padding(
                    horizontal = V2Spacing.dialogPaddingHorizontal,
                    vertical = V2Spacing.dialogPaddingVertical,
                )
                .widthIn(max = V2Spacing.dialogMaxWidth)
                .fillMaxWidth()
                .heightIn(max = maxPanelHeight)
                .graphicsLayer {
                    alpha = state.progressFraction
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
                .background(LauncherTheme.colors.inSheet().bg)
                .semantics {
                    dialog()
                    if (title != null) paneTitle = title
                    isTraversalGroup = true
                }
                .v2ModalFocus()
                .verticalScroll(rememberScrollState())
                .padding(V2Spacing.dialogPadding),
            verticalArrangement = Arrangement.spacedBy(V2Spacing.dialogSpacing),
        ) {
            V2SheetTheme { content() }
        }
    }
}

/** The tallest a bottom sheet's panel grows, as a share of the window height. */
private const val MaxSheetFraction = 0.9f

/** The height a sheet that opens partway opens at, as a share of the window height. */
private const val OpeningSheetFraction = 0.6f

/** How far down a whole Back swipe draws a sheet, as a share of its own height. */
private const val BackSwipeFraction = 0.2f
