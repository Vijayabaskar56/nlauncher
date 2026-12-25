package com.vijayabaskar.nlauncher.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.zIndex
import com.vijayabaskar.nlauncher.theme.LocalV2Backdrop
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.backdropBlur
import com.vijayabaskar.nlauncher.theme.rememberV2BackdropState
import com.vijayabaskar.nlauncher.ui.components.V2PullDismissState
import com.vijayabaskar.nlauncher.ui.components.v2PullToDismiss
import com.vijayabaskar.nlauncher.ui.components.v2FocusBoundary
import com.vijayabaskar.nlauncher.ui.components.v2FocusCoveredBy
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * State for the Home <-> Search transition. [progress] is 0 on Home and 1 on Search. A finger drives it
 * directly (with rubber-band overshoot past 1), and it settles from where the finger left it; opened or
 * closed any other way it is just there. It is an [Animatable] read only inside graphicsLayer lambdas,
 * so stepping it never recomposes the surfaces.
 *
 * [searchComposed] keeps the Search layer alive while it is visible (during a drag and any
 * transition). [focusReady] lets the field take the focus and raise the keyboard: from the moment
 * Search is chosen, never while a finger is still deciding, and only while [canType] allows it.
 */
@Stable
class V2SearchNavState(initialSearch: Boolean = false, private val canType: () -> Boolean = { true }) {
    /**
     * Stops at Home: a flick closes Search faster than its spring, and must not carry it past 0.
     * Setting the bound reads the value, which must not subscribe the composition that remembers this.
     */
    val progress = Animatable(if (initialSearch) 1f else 0f).apply {
        Snapshot.withoutReadObservation { updateBounds(lowerBound = 0f) }
    }
    var searchComposed by mutableStateOf(initialSearch)
        private set

    /** Search is what was last asked for, and no finger is moving it. */
    private var chosen by mutableStateOf(initialSearch)
    val focusReady: Boolean get() = chosen && canType()

    /** Search was let go of and is on its way out: from here on touches and TalkBack belong to Home. */
    var isLeaving by mutableStateOf(false)
        private set

    /**
     * Set when Search is pulled down to close: it then leaves downward whichever edge it came
     * from. Cleared when Search shows again.
     */
    var exitsDownward by mutableStateOf(false)
        private set

    /** Counts [cutToHome], so whoever drives the surface can look again at which one should show. */
    var homeCuts by mutableIntStateOf(0)
        private set

    /**
     * How fast progress was moving, in full transitions a second and up towards Search, when the finger
     * let go, so the settle carries on at that speed. 0 when no finger let go of it.
     */
    private var releaseSpeed = 0f

    /** Where a new swipe caught Search on its way out: the swipe goes on from there. */
    private var caughtAt = 0f

    /** The finger let go of a swipe or a pull at [speed]; [open] or [close] carries it on. */
    fun letGo(speed: Float) {
        // A swipe that caught Search part way moves it by that much less than the finger.
        releaseSpeed = speed * (1f - caughtAt)
    }

    /** Search will close: Home answers at once, while [close] takes the layer away. */
    fun leave() {
        chosen = false
        isLeaving = true
    }

    /** Hands a pull that closes Search over: from here it leaves downward, falling at [speed]. */
    fun leaveByPull(speed: Float) {
        leave()
        exitsDownward = true
        letGo(-speed.coerceAtLeast(0f))
    }

    /** Shows the Search layer from the current progress (a drag or a transition starting). */
    private fun reveal() {
        searchComposed = true
        exitsDownward = false
        isLeaving = false
        caughtAt = 0f
    }

    /** Finger follow setup, written once at drag start rather than on every pointer move. */
    fun prepareFollow() {
        if (!searchComposed) searchComposed = true
        if (chosen) chosen = false
        if (exitsDownward) exitsDownward = false
        if (isLeaving) {
            isLeaving = false
            caughtAt = progress.value.coerceAtMost(1f)
        }
    }

    /** Snaps progress to where a finger has it, without touching focus or composition flags. */
    suspend fun snapProgress(value: Float) {
        progress.snapTo(caughtAt + value * (1f - caughtAt))
    }

    /** Finger follow: snap progress to [value] without focus or keyboard. */
    suspend fun follow(value: Float) {
        prepareFollow()
        snapProgress(value)
    }

    /** Home, now: the Home button, or leaving for an app, whose exit would otherwise play on return. */
    suspend fun cutToHome() {
        homeCuts++
        chosen = false
        releaseSpeed = 0f
        dropSearch()
    }

    private suspend fun dropSearch() {
        progress.snapTo(0f)
        searchComposed = false
        isLeaving = false
        caughtAt = 0f
    }

    /**
     * Opens Search: at once when it is not on screen yet or [animationsDisabled], and otherwise from
     * where a swipe or a cancelled back gesture left it, at the finger's speed. The field and the
     * keyboard never wait for it.
     */
    suspend fun open(animationsDisabled: Boolean) {
        val movedByFinger = searchComposed
        val speed = takeReleaseSpeed()
        reveal()
        chosen = true
        if (movedByFinger && !animationsDisabled) settleTo(1f, speed) else progress.snapTo(1f)
    }

    /**
     * Closes Search: at once when it is fully shown and no finger was moving it, or when
     * [animationsDisabled]; otherwise from where a pull, a back gesture or a swipe too short to open
     * it left it, at the finger's speed.
     */
    suspend fun close(animationsDisabled: Boolean) {
        val movedByFinger = progress.value < 1f - SettledDistance || releaseSpeed != 0f
        val speed = takeReleaseSpeed()
        chosen = false
        if (!searchComposed) return
        if (movedByFinger && !animationsDisabled) {
            leave()
            settleTo(0f, speed)
        }
        dropSearch()
    }

    /** The speed the finger let go at, once, or the speed progress already has. */
    private fun takeReleaseSpeed(): Float {
        val speed = if (releaseSpeed != 0f) releaseSpeed else progress.velocity
        releaseSpeed = 0f
        return speed
    }

    private suspend fun settleTo(target: Float, speed: Float) {
        if (abs(progress.value - target) <= SettledDistance) return
        progress.animateTo(target, V2Motion.settle(), settleSpeed(speed, remaining = target - progress.value))
    }
}

/**
 * [speed] held to what [V2Motion.settle] can stop within [remaining]: a no-bounce spring still runs past
 * its target when it starts faster than its natural frequency times the distance left.
 */
internal fun settleSpeed(speed: Float, remaining: Float): Float {
    val most = SettleFrequency * remaining
    return if (remaining >= 0f) speed.coerceAtMost(most) else speed.coerceAtLeast(most)
}

/** The natural frequency of [V2Motion.settle], about 38.7 a second. */
private val SettleFrequency = sqrt(V2Motion.settle().stiffness)

/** Scale of the Home layer under an incoming Search surface: settles to 0.96 at full progress. */
fun v2SearchHomeScale(progress: Float): Float = 1f - 0.04f * progress.coerceIn(0f, 1f)

/** Alpha of the Home layer: fades out across the transition so the Search scrim shows wallpaper. */
fun v2SearchHomeAlpha(progress: Float): Float = 1f - progress.coerceIn(0f, 1f)

/** Alpha of the Search layer: fades in across the transition. */
fun v2SearchLayerAlpha(progress: Float): Float = progress.coerceIn(0f, 1f)

/** Vertical translation of the Search layer: offscreen at 0, in place at 1. */
fun v2SearchTranslationY(progress: Float, height: Float, fromTop: Boolean): Float =
    (1f - progress) * height * (if (fromTop) -1f else 1f)

/**
 * Lays Home under Search for the continuous swipe transition. Progress only changes the two
 * graphicsLayer lambdas, so a finger drag or spring settling costs no recomposition: Home scales
 * back slightly, fades and blurs, while Search translates in from the swipe direction and fades in.
 *
 * With [onPullDismiss], a downward pull on Search (on the field, or on results scrolled to their
 * top) moves Search down and brings Home back with the finger; a far enough pull or a flick calls
 * [onPullDismiss] and Search continues down from where the finger left it. The pull is off while
 * a sheet is open over Search, and an open menu takes the pull for itself.
 *
 * Once let go of, Search only leaves ([V2SearchNavState.isLeaving]): Home lies above it and takes
 * every touch, and a screen reader finds Home alone.
 *
 * The Search slot gets a [LocalV2Backdrop], so a sheet or dialog composed beside a Search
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
    val searchFocus = remember { FocusRequester() }
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val leaving = state.isLeaving
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    when {
                        // Above the rows that are leaving, and covering them where Home itself is empty.
                        leaving -> Modifier.zIndex(1f).blockPassThroughPointerInput()
                        state.searchComposed -> Modifier.clearAndSetSemantics {}
                        else -> Modifier
                    },
                )
                .graphicsLayer {
                    val progress = v2SearchPulledProgress(state.progress.value, pull.fraction)
                    scaleX = v2SearchHomeScale(progress)
                    scaleY = v2SearchHomeScale(progress)
                    // Fully transparent at progress 1 so Search's translucent scrim shows the
                    // wallpaper, not the Home grid underneath.
                    alpha = v2SearchHomeAlpha(progress)
                }
                .backdropBlur { v2SearchPulledProgress(state.progress.value, pull.fraction) }
                .v2FocusCoveredBy(searchFocus.takeIf { state.searchComposed && !leaving }),
        ) {
            home()
        }
        if (state.searchComposed) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (leaving) Modifier.clearAndSetSemantics {} else Modifier.blockPassThroughPointerInput())
                    .then(
                        if (onPullDismiss != null && !leaving) {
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
                    }
                    .focusRequester(searchFocus)
                    .v2FocusBoundary(holds = !leaving),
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

/** How close progress must be to where it is going to have nothing left to animate. */
private const val SettledDistance = 0.001f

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

/** Takes every touch before anything inside or under it does. */
internal fun Modifier.takesEveryTouch(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { change -> change.consume() }
    }
}

/** Drawn where it is, but laid out off to the side, so that touches go to what is under it. */
internal fun Modifier.touchedBeneath(): Modifier = this
    .drawWithContent { translate(left = -size.width) { this@drawWithContent.drawContent() } }
    .layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height) { placeable.place(placeable.width, 0) }
    }
