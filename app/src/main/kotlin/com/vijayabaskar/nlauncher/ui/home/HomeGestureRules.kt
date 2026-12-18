package com.vijayabaskar.nlauncher.ui.home

import com.vijayabaskar.nlauncher.settings.GestureAction
import com.vijayabaskar.nlauncher.settings.HomeGesture
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.ui.Surface

/*
 * The decisions behind the home gestures, as plain functions of distances in pixels. No Android or
 * Compose imports, so they run in JVM tests; HomeGestures.kt feeds them touch events.
 */

/**
 * Follows one vertical drag on a home page and reports the gesture when it passes [threshold].
 * [enabled] names the gestures that do something; distances are in pixels, positive downward.
 * Movement against the current direction subtracts, and a drag reports at most one gesture.
 */
internal class VerticalSwipeTracker(
    private val threshold: Float,
    private val enabled: Set<HomeGesture>,
) {
    /** Positive is downward travel; negative is upward. */
    private var travel = 0f
    private var fired = false

    /** A finger went down; a new drag may fire once. */
    fun onDown() {
        travel = 0f
        fired = false
    }

    /** One move of [deltaY] pixels, positive downward. Returns the gesture to fire, or null. */
    fun onMove(deltaY: Float): HomeGesture? {
        if (fired) return null
        travel += deltaY
        val gesture = when {
            travel >= threshold && HomeGesture.PullDown in enabled -> HomeGesture.PullDown
            travel <= -threshold && HomeGesture.SwipeUp in enabled -> HomeGesture.SwipeUp
            else -> null
        }
        if (gesture != null) fired = true
        return gesture
    }
}

/**
 * The swipe-up-to-Search transition rules. A finger drag drives the transition 1:1 by the share
 * of the screen height it covers, rubber-banding past the end; on release it commits past
 * [CommitFraction] of the height or when the upward flick is faster than the minimum velocity.
 */
internal object SwipeUpRule {
    /** Share of the screen height a drag must cover to commit on release. */
    const val CommitFraction = 1f / 3f

    /** Upward release speed that commits regardless of distance. */
    const val CommitVelocityDpPerSec = 900f

    /** How far past the end the rubber band lets the progress go at most. */
    const val MaxOverdrag = 1f

    /**
     * Transition progress for an upward drag of [upwardPx] on a surface [heightPx] tall: 0 at the
     * start, 1 when the drag covers the whole height, and a damped rubber-band overshoot above 1.
     */
    fun progress(upwardPx: Float, heightPx: Float): Float {
        if (heightPx <= 0f || upwardPx <= 0f) return 0f
        val raw = upwardPx / heightPx
        if (raw <= 1f) return raw
        val overshoot = raw - 1f
        val factor = 0.35f
        return 1f + factor * overshoot / (1f + factor * overshoot)
    }

    /** Whether releasing after [upwardPx] of travel at [upwardVelocityPxPerSec] opens the target. */
    fun shouldCommit(
        upwardPx: Float,
        heightPx: Float,
        upwardVelocityPxPerSec: Float,
        minVelocityPxPerSec: Float,
    ): Boolean {
        if (heightPx <= 0f) return false
        return upwardPx >= heightPx * CommitFraction || upwardVelocityPxPerSec >= minVelocityPxPerSec
    }
}

/** Android 9, the first version that lets an accessibility service lock the screen. */
private const val LOCK_SCREEN_MIN_SDK = 28

/** The actions a gesture can be given on a phone running Android [sdkInt]. */
internal fun gestureActionsOn(sdkInt: Int): List<GestureAction> =
    GestureAction.entries.filter { action -> action != GestureAction.LockScreen || sdkInt >= LOCK_SCREEN_MIN_SDK }

/**
 * The gestures that do something on [surface], with what they do. A gesture missing here gets no
 * detector. Search has no home gestures: pages swipe sideways and the only way back is Back.
 */
internal fun HomeSettings.activeGestureActions(surface: Surface): Map<HomeGesture, GestureAction> {
    if (surface != Surface.Home) return emptyMap()
    return HomeGesture.entries
        .associateWith(::actionFor)
        .filterValues { action -> action != GestureAction.None }
}

/** [gesture] set to [action]. A gesture back on its default action is dropped from the stored map. */
internal fun HomeSettings.withGestureAction(gesture: HomeGesture, action: GestureAction): HomeSettings {
    val changed = if (action == gesture.defaultAction) gestures - gesture else gestures + (gesture to action)
    return copy(gestures = changed)
}
