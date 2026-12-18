package com.vijayabaskar.nlauncher.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.vijayabaskar.nlauncher.theme.V2Motion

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
    val progress = Animatable(if (initialSearch) 1f else 0f)
    var searchComposed by mutableStateOf(initialSearch)
    var focusReady by mutableStateOf(initialSearch)

    /** Shows the Search layer from the current progress (a drag or a transition starting). */
    fun reveal() {
        searchComposed = true
    }

    /** Finger follow setup, written once at drag start rather than on every pointer move. */
    fun prepareFollow() {
        if (!searchComposed) searchComposed = true
        if (focusReady) focusReady = false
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

    /** Drives progress from wherever it is now to [target], then drops the layer if hidden. */
    suspend fun animateTo(target: Float, spec: AnimationSpec<Float>) {
        if (target > 0f) searchComposed = true
        progress.animateTo(target, spec)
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
     * Settles a released swipe: a commit springs to the full target and only then marks the field
     * ready for focus and the keyboard; a cancel springs back to Home and drops the Search layer.
     */
    suspend fun release(commit: Boolean) {
        if (commit) {
            progress.animateTo(1f, V2Motion.flingSpring)
            focusReady = true
        } else {
            progress.animateTo(0f, V2Motion.rubberBandSpring)
            focusReady = false
            searchComposed = false
        }
    }

    /**
     * A cancelled predictive back gesture: springs the surface back to full Search from wherever
     * the finger left it and readies the field again once it settles.
     */
    suspend fun resumeAfterBackCancel() {
        if (progress.value < 0.999f) {
            animateTo(1f, V2Motion.flingSpring)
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
 * back slightly and fades, while Search translates in from the swipe direction and fades in.
 */
@Composable
fun V2SearchSurfaceStack(
    state: V2SearchNavState,
    fromTop: Boolean,
    modifier: Modifier = Modifier,
    home: @Composable () -> Unit,
    search: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val homeHidden = state.searchComposed
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (homeHidden) Modifier.clearAndSetSemantics {} else Modifier)
                .graphicsLayer {
                    val progress = state.progress.value
                    scaleX = v2SearchHomeScale(progress)
                    scaleY = v2SearchHomeScale(progress)
                    // Fully transparent at progress 1 so Search's translucent scrim shows the
                    // wallpaper, not the Home grid underneath.
                    alpha = v2SearchHomeAlpha(progress)
                },
        ) {
            home()
        }
        if (state.searchComposed) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .blockPassThroughPointerInput()
                    .graphicsLayer {
                        val progress = state.progress.value
                        alpha = v2SearchLayerAlpha(progress)
                        translationY = v2SearchTranslationY(progress, size.height, fromTop)
                    },
            ) {
                search()
            }
        }
    }
}

/**
 * Blocks pointer input from passing through a covering surface to the surface below. It sits
 * behind the covering content, so only touches the content itself does not take reach it.
 */
fun Modifier.blockPassThroughPointerInput(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            awaitPointerEvent().changes.forEach { it.consume() }
        }
    }
}
