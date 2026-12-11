package com.vijayabaskar.nlauncher.ui.home

import com.vijayabaskar.nlauncher.settings.GestureAction
import com.vijayabaskar.nlauncher.settings.HomeGesture
import com.vijayabaskar.nlauncher.settings.HomeSettings
import kotlin.math.abs
import kotlin.math.hypot

/*
 * The decisions behind the home gestures, as plain functions of distances in pixels. No Android or
 * Compose imports, so they run in JVM tests; HomeGestures.kt feeds them touch and scroll events.
 */

/** Which way a drag goes once it has moved past the touch slop. */
internal enum class DragAxis {
    /** Still inside the touch slop. */
    Undecided,

    /** Mostly sideways: a swipe. */
    Horizontal,

    /** Vertical or diagonal: the list's scroll. */
    Other,
}

/**
 * How many times longer the sideways travel must be than the vertical one for a swipe, about 27
 * degrees off horizontal. Anything steeper stays a scroll, so a sloppy diagonal scroll still scrolls.
 */
private const val HORIZONTAL_DOMINANCE = 2f

/** A list that moved less than this during a drag did not scroll; a lazy list rounds sub-pixel moves. */
private const val LIST_MOVED_PX = 1f

internal fun classifyDrag(dx: Float, dy: Float, touchSlop: Float): DragAxis {
    if (hypot(dx, dy) <= touchSlop) return DragAxis.Undecided
    val isMostlySideways = abs(dx) >= HORIZONTAL_DOMINANCE * abs(dy)
    return if (isMostlySideways) DragAxis.Horizontal else DragAxis.Other
}

/** The swipe a sideways drag of [dx] makes when it ends, or null when it is too short. */
internal fun swipeFor(dx: Float, threshold: Float): HomeGesture? = when {
    dx >= threshold -> HomeGesture.SwipeRight
    dx <= -threshold -> HomeGesture.SwipeLeft
    else -> null
}

/**
 * Follows one drag on the list and says when it has become a pull down. A pull starts with the list
 * already at its top and never scrolls it; a scroll that reaches the top and keeps going is not one.
 */
internal class PullDownTracker(private val threshold: Float) {
    private var pulled = 0f

    /** False until a touch starts at the top, and again once this drag fired or scrolled the list. */
    private var isPulling = false

    /** A finger went down; [isAtTop] is whether the list rested at its top at that moment. */
    fun onDown(isAtTop: Boolean) {
        isPulling = isAtTop
        pulled = 0f
    }

    /**
     * One step of the drag: [consumedY] is what the list scrolled, [availableY] what was left over,
     * positive downward. True exactly once per drag, on the step that passes the threshold.
     */
    fun onScroll(consumedY: Float, availableY: Float): Boolean {
        if (!isPulling) return false
        if (abs(consumedY) >= LIST_MOVED_PX) {
            isPulling = false
            return false
        }
        pulled = (pulled + availableY).coerceAtLeast(0f)
        if (pulled < threshold) return false
        isPulling = false
        return true
    }
}

/** Android 9, the first version that lets an accessibility service lock the screen. */
private const val LOCK_SCREEN_MIN_SDK = 28

/** The actions a gesture can be given on a phone running Android [sdkInt]. */
internal fun gestureActionsOn(sdkInt: Int): List<GestureAction> =
    GestureAction.entries.filter { action -> action != GestureAction.LockScreen || sdkInt >= LOCK_SCREEN_MIN_SDK }

/**
 * The gestures that do something, with what they do. A gesture missing here gets no detector.
 * Gestures belong to the resting home screen, like the clock and widgets: while [query] holds a
 * search, a pull at the top of the results only scrolls and a swipe across them does nothing.
 */
internal fun HomeSettings.activeGestureActions(query: String): Map<HomeGesture, GestureAction> {
    if (query.isNotBlank()) return emptyMap()
    return HomeGesture.entries
        .associateWith(::actionFor)
        .filterValues { action -> action != GestureAction.None }
}

/** [gesture] set to [action]. A gesture back on its default action is dropped from the stored map. */
internal fun HomeSettings.withGestureAction(gesture: HomeGesture, action: GestureAction): HomeSettings {
    val changed = if (action == gesture.defaultAction) gestures - gesture else gestures + (gesture to action)
    return copy(gestures = changed)
}
