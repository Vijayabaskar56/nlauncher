package com.vijayabaskar.nlauncher.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.vijayabaskar.nlauncher.theme.LocalV2Backdrop
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.backdropBlur
import com.vijayabaskar.nlauncher.theme.rememberV2BackdropState
import com.vijayabaskar.nlauncher.ui.components.V2PullDismissState
import com.vijayabaskar.nlauncher.ui.components.v2PullToDismiss
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * State for the Home <-> Search transition. [progress] is 0 on Home and 1 on Search, driven
 * directly by an upward finger drag (with rubber-band overshoot past 1), or by the shared-axis
 * animation for taps and Back. It is an [Animatable] read only inside graphicsLayer lambdas, so
 * stepping it never recomposes the surfaces.
 *
 * [searchComposed] keeps the Search layer alive while it is visible (during a drag and any
 * transition); [focusReady] gates the field's focus and keyboard request until a gesture's commit
 * has settled.
 */
@Stable
class V2SearchNavState(initialSearch: Boolean = false) {
    /**
     * Stops at Home: a flick closes Search faster than its spring, and must not carry it past 0.
     * Setting the bound reads the value, which must not subscribe the composition that remembers this.
     */
    val progress = Animatable(if (initialSearch) 1f else 0f).apply {
        Snapshot.withoutReadObservation { updateBounds(lowerBound = 0f) }
    }
    var searchComposed by mutableStateOf(initialSearch)
    var focusReady by mutableStateOf(initialSearch)

    /**
     * Set when Search is pulled down to close: it then leaves downward whichever edge it came
     * from. Cleared when Search shows again.
     */
    var exitsDownward by mutableStateOf(false)

    /**
     * How fast progress was falling, in full transitions a second, when the finger let go of the pull
     * that closes Search, so the close carries on at that speed. 0 for a close no pull started.
     */
    private var pullSpeed = 0f

    /** Hands a pull that closes Search over: from here it leaves downward, at [speed]. */
    fun leaveByPull(speed: Float) {
        exitsDownward = true
        pullSpeed = speed.coerceAtLeast(0f)
    }

    /** Shows the Search layer from the current progress (a drag or a transition starting). */
    fun reveal() {
        searchComposed = true
        exitsDownward = false
        pullSpeed = 0f
    }

    /** Finger follow setup, written once at drag start rather than on every pointer move. */
    fun prepareFollow() {
        if (!searchComposed) searchComposed = true
        if (focusReady) focusReady = false
        if (exitsDownward) exitsDownward = false
    }

    /** Snaps progress to [value] without touching focus or composition flags. */
    suspend fun snapProgress(value: Float) {
        progress.snapTo(value)
    }

    /** Finger follow: snap progress to [value] without focus or keyboard. */
    suspend fun follow(value: Float) {
        prepareFollow()
        snapProgress(value)
    }

    /** Drops a lost swipe back to Home and releases the Search layer. */
    suspend fun cancel() {
        focusReady = false
        progress.snapTo(0f)
        searchComposed = false
    }

    /**
     * Drives progress from wherever it is now to [target], at the speed it already has unless
     * [initialVelocity] says otherwise, then drops the layer if hidden.
     */
    suspend fun animateTo(target: Float, spec: AnimationSpec<Float>, initialVelocity: Float = progress.velocity) {
        if (target > 0f && !searchComposed) reveal()
        progress.animateTo(target, spec, initialVelocity)
        if (target <= 0f) {
            searchComposed = false
            focusReady = false
        }
    }

    suspend fun snapTo(value: Float) {
        if (value > 0f) searchComposed = true
        progress.snapTo(value)
    }

    /**
     * Opens Search from wherever it is on a no-bounce spring ([V2Motion.backdropSpring], which
     * also ramps Home's blur), or at once when [animationsDisabled]; focus and the keyboard wait
     * until it has settled.
     */
    suspend fun open(animationsDisabled: Boolean) {
        reveal()
        // Either side of 1: a swipe released past the end rubber-bands back down to it.
        if (abs(progress.value - 1f) > OpenSettledDistance) {
            if (animationsDisabled) snapTo(1f) else animateTo(1f, V2Motion.backdropSpring)
        }
        focusReady = true
    }

    /**
     * Closes Search on a stiffer no-bounce spring ([V2Motion.sheetExitSpring]) from wherever it is,
     * so after a pull it continues down from where the finger let go, at the finger's speed; at once
     * when [animationsDisabled]. The layer is dropped once it reaches Home.
     */
    suspend fun close(animationsDisabled: Boolean) {
        focusReady = false
        val speed = pullSpeed
        pullSpeed = 0f
        if (!searchComposed) return
        if (animationsDisabled) {
            progress.snapTo(0f)
            searchComposed = false
        } else {
            animateTo(0f, V2Motion.sheetExitSpring, initialVelocity = if (speed > 0f) -speed else progress.velocity)
        }
    }

    /**
     * Settles a swipe up that did not go far enough: back to Home with no bounce, then drops the
     * Search layer; at once when [animationsDisabled]. A swipe that did goes on through [open].
     */
    suspend fun release(animationsDisabled: Boolean) {
        if (animationsDisabled) progress.snapTo(0f) else progress.animateTo(0f, V2Motion.dragSettleSpring)
        focusReady = false
        searchComposed = false
    }

    /**
     * A cancelled predictive back gesture: takes the surface back to full Search from wherever the
     * finger left it, with no bounce past it, and readies the field again once it settles; at once
     * when [animationsDisabled].
     */
    suspend fun resumeAfterBackCancel(animationsDisabled: Boolean) {
        if (abs(progress.value - 1f) > OpenSettledDistance) {
            if (animationsDisabled) snapTo(1f) else animateTo(1f, V2Motion.dragSettleSpring)
        }
        focusReady = true
    }
}

/** Scale of the Home layer under an incoming Search surface: settles to 0.96 at full progress. */
fun v2SearchHomeScale(progress: Float): Float = 1f - 0.04f * progress.coerceIn(0f, 1f)

/** Alpha of the Home layer: fades out across the transition so the Search scrim shows wallpaper. */
fun v2SearchHomeAlpha(progress: Float): Float = 1f - progress.coerceIn(0f, 1f)

/** Alpha of the Search layer: fades in across the transition. */
fun v2SearchLayerAlpha(progress: Float): Float = progress.coerceIn(0f, 1f)

/** Vertical translation of the Search layer: offscreen at 0, in place at 1. */
fun v2SearchTranslationY(progress: Float, height: Float, fromTop: Boolean): Float =
    (1f - progress) * height * (if (fromTop) -1f else 1f)

/** Share of the height a target surface still travels at progress 0 when following a swipe. */
const val V2SearchOffscreenFraction = 1f

/**
 * Lays Home under Search for the continuous swipe transition. Progress only changes the two
 * graphicsLayer lambdas, so a finger drag or spring settling costs no recomposition: Home scales
 * back slightly, fades and blurs, while Search translates in from the swipe direction and fades in.
 *
 * With [onPullDismiss], a downward pull on Search (on the field, or on results scrolled to their
 * top) moves Search down and brings Home back with the finger; a far enough pull or a flick calls
 * [onPullDismiss] and Search continues down from where the finger left it. The pull is off while
 * a sheet or menu is open over Search.
 *
 * The Search slot gets a [LocalV2Backdrop], so a sheet or menu composed beside a Search
 * surface's [com.vijayabaskar.nlauncher.theme.V2BackdropLayer] blurs that surface. The Home slot
 * gets none: Home's own menus and folders are composed inside it and must not blur themselves.
 */
@Composable
fun V2SearchSurfaceStack(
    state: V2SearchNavState,
    fromTop: Boolean,
    modifier: Modifier = Modifier,
    onPullDismiss: (() -> Unit)? = null,
    home: @Composable () -> Unit,
    search: @Composable () -> Unit,
) {
    val searchBackdrop = rememberV2BackdropState()
    val pull = remember { V2PullDismissState() }
    val scope = rememberCoroutineScope()
    val currentOnPullDismiss by rememberUpdatedState(onPullDismiss)
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val homeHidden = state.searchComposed
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (homeHidden) Modifier.clearAndSetSemantics {} else Modifier)
                .graphicsLayer {
                    val progress = v2SearchPulledProgress(state.progress.value, pull.fraction)
                    scaleX = v2SearchHomeScale(progress)
                    scaleY = v2SearchHomeScale(progress)
                    // Fully transparent at progress 1 so Search's translucent scrim shows the
                    // wallpaper, not the Home grid underneath.
                    alpha = v2SearchHomeAlpha(progress)
                }
                .backdropBlur { v2SearchPulledProgress(state.progress.value, pull.fraction) },
        ) {
            home()
        }
        if (state.searchComposed) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .blockPassThroughPointerInput()
                    .then(
                        if (onPullDismiss != null) {
                            Modifier.v2PullToDismiss(
                                state = pull,
                                // The field sits at the bottom edge, with little room to pull below it.
                                shortPullNearBottom = true,
                                canPull = {
                                    !searchBackdrop.isCovered && state.progress.value >= FullyShownProgress
                                },
                                onDismiss = {
                                    val leftAt = v2SearchPulledProgress(state.progress.value, pull.fraction)
                                    // Read before the pull is reset, which clears it.
                                    state.leaveByPull(if (pull.extentPx > 0f) pull.releaseVelocityPx / pull.extentPx else 0f)
                                    scope.launch {
                                        state.snapProgress(leftAt)
                                        pull.reset()
                                        currentOnPullDismiss?.invoke()
                                    }
                                },
                            )
                        } else {
                            Modifier
                        },
                    )
                    .onSizeChanged { size -> pull.extentPx = size.height.toFloat() }
                    .graphicsLayer {
                        val progress = v2SearchPulledProgress(state.progress.value, pull.fraction)
                        alpha = v2SearchLayerAlpha(progress)
                        val downward = state.exitsDownward || pull.offsetPx > 0f
                        translationY = v2SearchTranslationY(progress, size.height, fromTop = fromTop && !downward)
                    },
            ) {
                val presence = remember(state, pull) { { v2SearchPulledProgress(state.progress.value, pull.fraction) } }
                CompositionLocalProvider(LocalV2Backdrop provides searchBackdrop, LocalV2SearchPresence provides presence) { search() }
            }
        }
    }
}

/**
 * How far Search is in, 0 to 1, including a pull down to close, for what follows it outside the
 * graphics layers: the wallpaper blur. Read it in an effect or draw lambda, not in composition.
 */
val LocalV2SearchPresence = staticCompositionLocalOf<() -> Float> { { 1f } }

/** Progress at or above which Search counts as fully shown, so a pull may start. */
private const val FullyShownProgress = 0.99f

/** How close to 1 progress must be for an open to have nothing left to animate. */
private const val OpenSettledDistance = 0.001f

/** The transition progress while Search is pulled down by [pullFraction] of its height. */
fun v2SearchPulledProgress(progress: Float, pullFraction: Float): Float =
    progress * (1f - pullFraction.coerceIn(0f, 1f))

/**
 * Blocks pointer input from passing through a covering surface to the surface below. Having a
 * pointer input that covers the surface is what blocks: a touch that hits it is not offered to
 * the sibling underneath. It reads events without consuming them, because this node sees each
 * event after the content inside it, and a consumed move cancels the content's own taps.
 */
fun Modifier.blockPassThroughPointerInput(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) awaitPointerEvent()
    }
}
