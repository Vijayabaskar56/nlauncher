package com.vijayabaskar.nlauncher.ui.components

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isUnspecified
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChangedIgnoreConsumed
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.V2Motion
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * Reads whether the system asks for no motion: the system animator duration scale is 0
 * ("Remove animations") or Android 13+ reduce-motion is on. Callers use this to skip waiting on
 * animations (timers, transition gates) and to snap content to its final state.
 */
/** Android has no public AccessibilityManager reduce-motion accessor; the framework stores it here. */
private const val REDUCE_MOTION_SETTING = "reduce_motion"

fun animationsDisabled(context: Context): Boolean {
    val resolver = context.contentResolver
    val scale = Settings.Global.getFloat(
        resolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
    )
    val reduceMotion = Settings.Secure.getInt(resolver, REDUCE_MOTION_SETTING, 0) != 0
    return animationsDisabled(scale, reduceMotion)
}

/** The same rule without Android, for callers that already hold the values and for tests. */
fun animationsDisabled(animatorDurationScale: Float, reduceMotion: Boolean): Boolean =
    animatorDurationScale == 0f || reduceMotion

private class AnimationsDisabledHolder(initial: Boolean) {
    var value by mutableStateOf(initial)
}

/**
 * One reading of [animationsDisabled] per application, kept current by one [ContentObserver] on
 * both settings for as long as the process lives. Search rows compose and leave on every
 * keystroke; an observer per row cost three binder calls on the main thread each time.
 */
private object SharedAnimationsDisabled {
    private var application: Context? = null
    private var holder: AnimationsDisabledHolder? = null
    private var observer: ContentObserver? = null

    fun holderFor(context: Context): AnimationsDisabledHolder {
        val app = context.applicationContext ?: context
        val current = holder
        if (current != null && application === app) return current
        // A new application only happens under tests, which start one per test.
        observer?.let { old -> application?.contentResolver?.unregisterContentObserver(old) }
        val fresh = AnimationsDisabledHolder(animationsDisabled(app))
        val freshObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                fresh.value = animationsDisabled(app)
            }
        }
        val resolver = app.contentResolver
        resolver.registerContentObserver(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, freshObserver)
        resolver.registerContentObserver(Settings.Secure.getUriFor(REDUCE_MOTION_SETTING), false, freshObserver)
        application = app
        holder = fresh
        observer = freshObserver
        return fresh
    }
}

/**
 * [animationsDisabled] for composables, following the animator duration scale and reduce-motion
 * settings while the process lives.
 */
@Composable
fun rememberAnimationsDisabled(): Boolean {
    val context = LocalContext.current
    val holder = remember(context) { SharedAnimationsDisabled.holderFor(context) }
    return holder.value
}

/** The value of [rememberAnimationsDisabled] outside composition, for a modifier node about to animate. */
internal fun animationsDisabledNow(context: Context): Boolean = SharedAnimationsDisabled.holderFor(context).value

// ---------------------------------------------------------------------------------------------
// Surface transitions
// ---------------------------------------------------------------------------------------------

/**
 * How a whole surface (Settings, its pages, Search's panels) comes in and goes out: the no-bounce
 * springs Search itself opens and closes on, so a transition interrupted part way carries on from
 * where it is. With reduced motion everything snaps.
 */
object V2SurfaceSpecs {
    fun enter(animationsDisabled: Boolean): FiniteAnimationSpec<Float> =
        if (animationsDisabled) snap() else V2Motion.backdropSpring

    fun exit(animationsDisabled: Boolean): FiniteAnimationSpec<Float> =
        if (animationsDisabled) snap() else V2Motion.sheetExitSpring

    fun slide(animationsDisabled: Boolean): FiniteAnimationSpec<IntOffset> =
        if (animationsDisabled) snap() else V2Motion.contentSlideSpring
}

// ---------------------------------------------------------------------------------------------
// Small state changes
// ---------------------------------------------------------------------------------------------

/**
 * How far a small state (selected, focused, enabled, in error) has turned on: 0f off, 1f on, over
 * [V2Motion.smallStateDurationMs] with [V2Motion.smallStateEasing]. It starts at [on] without
 * animating, a change part way carries on from where it is, and it snaps with animations disabled.
 * Keep the [State] and read its value only in a draw or layout lambda, so a change never
 * recomposes per frame.
 */
@Composable
fun rememberV2StateFraction(on: Boolean): State<Float> = animateFloatAsState(
    targetValue = if (on) 1f else 0f,
    animationSpec = if (rememberAnimationsDisabled()) {
        snap()
    } else {
        tween(V2Motion.smallStateDurationMs, easing = V2Motion.smallStateEasing)
    },
    label = "v2StateFraction",
)

// ---------------------------------------------------------------------------------------------
// Press feedback
// ---------------------------------------------------------------------------------------------

/**
 * State for [v2PressScale]. Progress is an [Animatable] read only in the graphicsLayer draw
 * lambda, so animating it never recomposes the caller. A new press during release retargets the
 * same [Animatable] from its current value; it never jumps or restarts.
 */
@Stable
class V2PressState internal constructor() {
    private val progress = Animatable(0f)

    /** 0f at rest, 1f fully pressed; read only inside a graphics layer or draw lambda. */
    val fraction: Float get() = progress.value

    /** Current alpha; read only inside a graphics layer or draw lambda. */
    val alpha: Float get() = 1f + (V2Motion.pressAlpha - 1f) * progress.value

    /**
     * Current scale of a surface of [size] pixels, from [V2Motion.pressScaleFor] its longest side;
     * read only inside a graphics layer or draw lambda, which knows both.
     */
    fun scaleFor(size: Size, density: Density): Float {
        val pressed = progress.value
        if (pressed == 0f) return 1f
        val longestSide = with(density) { size.maxDimension.toDp() }
        return 1f + (V2Motion.pressScaleFor(longestSide) - 1f) * pressed
    }

    suspend fun press(animationsDisabled: Boolean = false) {
        if (animationsDisabled) {
            progress.snapTo(1f)
            return
        }
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = V2Motion.pressDurationMs, easing = V2Motion.pressEasing),
        )
    }

    suspend fun release(animationsDisabled: Boolean = false) {
        if (animationsDisabled) {
            progress.snapTo(0f)
            return
        }
        progress.animateTo(
            targetValue = 0f,
            animationSpec = V2Motion.pressReleaseSpring,
        )
    }
}

@Composable
fun rememberV2PressState(): V2PressState = remember { V2PressState() }

/**
 * Press feedback for a thing that stands alone (a button, chip, tile or card): on touch down it
 * shrinks by [V2Motion.pressTravel] and fades to [V2Motion.pressAlpha] over
 * [V2Motion.pressDurationMs] with [V2Motion.pressEasing]; on touch up, cancel or the start of a
 * scroll it springs back with [V2Motion.pressReleaseSpring]. Only transform and opacity change,
 * evaluated in the draw phase via graphicsLayer, so pointer moves and animation frames never
 * recompose. Does not consume pointer events, so it composes with `clickable`/gesture handlers.
 *
 * Put it first in the chain, so the plate shrinks with its contents, and give the `clickable`
 * after it `interactionSource = null, indication = V2FocusRing`: the default indication fills.
 */
@Composable
fun Modifier.v2PressScale(enabled: Boolean = true): Modifier {
    val state = rememberV2PressState()
    return v2PressScale(state, enabled)
}

/** [v2PressScale] with a hoisted state, for tests or coordinated press feedback. */
@Composable
fun Modifier.v2PressScale(
    state: V2PressState,
    enabled: Boolean = true,
): Modifier {
    val animationsDisabled = rememberAnimationsDisabled()
    if (!enabled) {
        // A button that disables itself on its own tap (Save) loses its touches while the release is
        // still playing, which would leave it shrunk for good.
        LaunchedEffect(state, animationsDisabled) { state.release(animationsDisabled) }
        return v2PressLayer(state)
    }
    return this.v2PressLayer(state).v2PressTracking(state, animationsDisabled)
}

/** The visual half of [v2PressScale]: scale and fade from [state], applied in the draw phase. */
fun Modifier.v2PressLayer(state: V2PressState): Modifier = graphicsLayer {
    val scale = state.scaleFor(size, this)
    scaleX = scale
    scaleY = scale
    alpha = state.alpha
}

/**
 * The touch half of [v2PressScale]: drives [state] from presses on this node without consuming
 * them. Split from [v2PressLayer] when the surface that scales is not the one that takes the tap.
 */
fun Modifier.v2PressTracking(state: V2PressState, animationsDisabled: Boolean = false): Modifier {
    return this
        .pointerInput(state, animationsDisabled) {
            coroutineScope {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    launch { state.press(animationsDisabled) }
                    try {
                        awaitV2PressEnd(down)
                    } finally {
                        launch { state.release(animationsDisabled) }
                    }
                }
            }
        }
}

/**
 * Waits until the press that began with [down] is over: the finger lifted, or it set off to scroll
 * or drag. Returns true for the second, which is a move past touch slop, or a shorter one that a
 * scroller already took (a list caught in mid-fling moves at once).
 */
suspend fun AwaitPointerEventScope.awaitV2PressEnd(down: PointerInputChange): Boolean {
    while (true) {
        // The Final pass: a scrolling parent consumes a move only after its children have seen it.
        val change = awaitPointerEvent(PointerEventPass.Final).changes.firstOrNull { it.id == down.id } ?: return false
        if (!change.pressed) return false
        val isPastSlop = (change.position - down.position).getDistance() > viewConfiguration.touchSlop
        // `clickable` consumes the down itself, so only a consumed move counts.
        val isTakenMove = change.isConsumed && change.positionChangedIgnoreConsumed()
        if (isPastSlop || isTakenMove) return true
    }
}

// ---------------------------------------------------------------------------------------------
// Lift (held drag item)
// ---------------------------------------------------------------------------------------------

/**
 * State for [v2Lift]. Progress is read only in the graphicsLayer draw lambda, so lifting a tile
 * or widget during a drag never recomposes the page. Retargeting the boolean mid-animation
 * continues from the current progress.
 */
@Stable
class V2LiftState internal constructor(initialLifted: Boolean = false) {
    private val progress = Animatable(if (initialLifted) 1f else 0f)

    /** 0f resting, 1f fully lifted; read only inside a graphics layer or draw lambda. */
    val fraction: Float get() = progress.value

    /** Current lift scale of a small item; read only inside a graphics layer or draw lambda. */
    val scale: Float get() = 1f + (V2Motion.dragLiftScale - 1f) * progress.value

    /** Current lift scale of the item [layer] draws, smaller for a wide one; see [V2Motion.dragLiftScaleFor]. */
    fun scaleIn(layer: GraphicsLayerScope): Float = with(layer) {
        val longestSide = maxOf(size.width, size.height)
        // A layer without a size yet has nothing to lift.
        if (longestSide <= 0f || size.isUnspecified) 1f else 1f + (V2Motion.dragLiftScaleFor(longestSide.toDp()) - 1f) * progress.value
    }

    suspend fun animateLifted(lifted: Boolean, animationsDisabled: Boolean = false) {
        if (animationsDisabled) {
            progress.snapTo(if (lifted) 1f else 0f)
            return
        }
        if (lifted) {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = V2Motion.dragLiftMs, easing = V2Motion.dragLiftEasing),
            )
        } else {
            progress.animateTo(
                targetValue = 0f,
                animationSpec = V2Motion.dragSettleSpring,
            )
        }
    }
}

@Composable
fun rememberV2LiftState(initialLifted: Boolean = false): V2LiftState =
    remember(initialLifted) { V2LiftState(initialLifted) }

/**
 * Lift feedback for a held item: scales to [V2Motion.dragLiftScaleFor] its size and raises a
 * [V2Motion.dragLiftElevation] shadow/elevation, animated over [V2Motion.dragLiftMs] with
 * [V2Motion.dragLiftEasing] and settled with [V2Motion.dragSettleSpring]. Everything is written
 * in the graphicsLayer draw lambda (no layout, no per-frame recomposition).
 */
@Composable
fun Modifier.v2Lift(
    lifted: Boolean,
    shape: Shape = RectangleShape,
    state: V2LiftState? = null,
): Modifier {
    val liftState = state ?: rememberV2LiftState(initialLifted = lifted)
    val disabled = rememberAnimationsDisabled()
    LaunchedEffect(liftState, lifted, disabled) { liftState.animateLifted(lifted, disabled) }
    return v2Lift(liftState, shape)
}

/** [v2Lift] drawing only, for callers that drive [V2LiftState] from their own gesture loop. */
fun Modifier.v2Lift(
    state: V2LiftState,
    shape: Shape = RectangleShape,
    elevation: Dp = V2Motion.dragLiftElevation,
): Modifier = this.graphicsLayer {
    val fraction = state.fraction
    val scale = state.scaleIn(this)
    scaleX = scale
    scaleY = scale
    shadowElevation = elevation.toPx() * fraction
    this.shape = shape
    clip = false
}

private const val NanosPerMilli = 1_000_000L

// ---------------------------------------------------------------------------------------------
// Staggered list appearance
// ---------------------------------------------------------------------------------------------

/**
 * State for [v2ListEnter]. The animation advances only in the graphics layer; progress is never
 * read during composition. [enter] uses the capped stagger delay from
 * [V2Motion.listStaggerDelayMs] and is safe to retarget if the index changes mid-flight.
 * [onSettled] runs when an entrance has played to its end.
 */
@Stable
class V2ListEnterState internal constructor(
    initialProgress: Float = 0f,
    private val onSettled: () -> Unit = {},
) {
    private val progress = Animatable(initialProgress)

    /** 0f fully hidden, 1f in place; read only inside a graphics layer or draw lambda. */
    val fraction: Float get() = progress.value

    internal suspend fun enter(index: Int) {
        // Already in place: a row scrolled back in must not wait out its stagger frame by frame.
        if (progress.value == 1f) return
        // A spring has no delay, so the stagger is laid on the same frame-clock timeline a
        // delayed tween uses: the clock starts on the first frame and the spring runs after it.
        val delayNanos = V2Motion.listStaggerDelayMs(index) * NanosPerMilli
        val rise = TargetBasedAnimation(
            animationSpec = V2Motion.listEnterSpring,
            typeConverter = Float.VectorConverter,
            initialValue = progress.value,
            targetValue = 1f,
        )
        val startNanos = withFrameNanos { frameNanos -> frameNanos }
        while (true) {
            val playNanos = withFrameNanos { frameNanos -> frameNanos } - startNanos - delayNanos
            if (playNanos < 0L) continue
            if (rise.isFinishedFromNanos(playNanos)) {
                progress.snapTo(1f)
                onSettled()
                return
            }
            progress.snapTo(rise.getValueFromNanos(playNanos))
        }
    }

    internal suspend fun snapVisible() {
        progress.snapTo(1f)
    }
}

/**
 * Enter transition for list rows/cards: fade from 0 to 1 and rise [V2Motion.listEnterOffset] on
 * [V2Motion.listEnterSpring], staggered by [V2Motion.listStaggerDelayMs] (capped so long lists
 * never wait). The delay runs on the composition's frame clock and can be stepped by tests. When
 * [enabled] is false or [rememberAnimationsDisabled] is true the item is drawn in its final
 * state and the animation is skipped. Reads happen only in graphicsLayer, so per-frame
 * recomposition is zero.
 */
@Composable
fun Modifier.v2ListEnter(
    index: Int,
    enabled: Boolean = true,
    state: V2ListEnterState? = null,
): Modifier {
    val disabled = rememberAnimationsDisabled()
    val active = enabled && !disabled
    val enterState = state ?: remember(active) {
        V2ListEnterState(initialProgress = if (active) 0f else 1f)
    }
    LaunchedEffect(enterState, index, active) {
        if (active) enterState.enter(index) else enterState.snapVisible()
    }
    return this.graphicsLayer {
        val fraction = if (active) enterState.fraction else 1f
        alpha = fraction
        translationY = (1f - fraction) * V2Motion.listEnterOffset.toPx()
    }
}

// ---------------------------------------------------------------------------------------------
// Haptics
// ---------------------------------------------------------------------------------------------

/**
 * The platform haptic feedback types for the launcher's gesture moments:
 *
 * - [Lift]: a long press starts a drag ([HapticFeedbackType.LongPress]).
 * - [Drop]: a successful drop/placement ([HapticFeedbackType.Confirm]).
 * - [Threshold]: crossing a drag threshold such as the remove target or an edge flip
 *   ([HapticFeedbackType.GestureThresholdActivate]).
 * - [Tick]: a step change such as the A-Z rail letter changing
 *   ([HapticFeedbackType.SegmentTick]).
 * - [ToggleOn], [ToggleOff]: the user flips a switch, never a value that changes from outside
 *   ([HapticFeedbackType.ToggleOn], [HapticFeedbackType.ToggleOff]).
 * - [Reject]: the action was refused, such as a drop with no room ([HapticFeedbackType.Reject]).
 */
enum class V2HapticType(val platformType: HapticFeedbackType) {
    Lift(HapticFeedbackType.LongPress),
    Drop(HapticFeedbackType.Confirm),
    Threshold(HapticFeedbackType.GestureThresholdActivate),
    Tick(HapticFeedbackType.SegmentTick),
    ToggleOn(HapticFeedbackType.ToggleOn),
    ToggleOff(HapticFeedbackType.ToggleOff),
    Reject(HapticFeedbackType.Reject),
}

/** Performs the platform haptic for [kind]; call sparingly for meaningful moments only. */
fun HapticFeedback.performV2Haptic(kind: V2HapticType) {
    performHapticFeedback(kind.platformType)
}
