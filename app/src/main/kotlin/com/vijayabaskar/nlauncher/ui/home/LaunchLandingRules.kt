package com.vijayabaskar.nlauncher.ui.home

import com.vijayabaskar.nlauncher.homegrid.HomeItemKey

/** How long after opening an app a return to Home still lands from the icon it opened from. */
internal const val LaunchLandingWindowMs = 3 * 60_000L

/** What Home lands from: the icon whose app was opened. */
internal data class LaunchLanding(val icon: HomeItemKey)

/**
 * Decides when Home plays its landing motion after an app was opened from an icon: on the first
 * return while Home shows, within [windowMs] of the launch and while motion is allowed. Home being
 * brought back by a Home button pressed on a surface inside the launcher is not a return from that
 * app, so it clears the pending launch.
 */
internal class LaunchLandingRules(private val windowMs: Long = LaunchLandingWindowMs) {
    private data class Launched(val icon: HomeItemKey, val atMs: Long)

    private var launched: Launched? = null
    private var stoppedSinceLaunch = false

    /** Records that [icon]'s app is opening at [nowMs]. */
    fun onLaunch(icon: HomeItemKey, nowMs: Long) {
        launched = Launched(icon, nowMs)
        stoppedSinceLaunch = false
    }

    /** The launcher went to the background; a window focus regain from here is a real return. */
    fun onStop() {
        stoppedSinceLaunch = true
    }

    /** A Home button pressed on a surface inside the launcher is not a return from the opened app. */
    fun onHomeButton() {
        launched = null
    }

    /** Drops a pending launch, such as one the user left by another route. */
    fun clear() {
        launched = null
    }

    /**
     * Home's window regained focus at [nowMs]. A transient focus loss while Home stays resumed (a
     * system dialog, a popup) is not a return from the opened app and leaves the launch pending.
     */
    fun onFocusGained(nowMs: Long, homeShowing: Boolean, motionAllowed: Boolean): LaunchLanding? {
        if (launched == null || !stoppedSinceLaunch) return null
        return onHomeReturned(nowMs, homeShowing, motionAllowed)
    }

    /**
     * Home has come back at [nowMs]. Returns the icon to pop when the motion should play, or null
     * when it should not. Either way the pending launch is consumed.
     */
    fun onHomeReturned(nowMs: Long, homeShowing: Boolean, motionAllowed: Boolean): LaunchLanding? {
        val pending = launched ?: return null
        launched = null
        if (!homeShowing || !motionAllowed) return null
        val elapsed = nowMs - pending.atMs
        if (elapsed < 0 || elapsed > windowMs) return null
        return LaunchLanding(pending.icon)
    }
}
