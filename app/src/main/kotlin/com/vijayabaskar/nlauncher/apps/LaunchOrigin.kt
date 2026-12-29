package com.vijayabaskar.nlauncher.apps

import android.app.ActivityOptions
import android.graphics.Rect
import android.os.Bundle
import android.view.View

/**
 * The icon an app is opened from: its [bounds] on the screen, which the app is told, and the
 * [options] that make its window grow out of them, or null to leave the opening to the system.
 */
class LaunchOrigin(val bounds: Rect, val options: Bundle?)

/** The origin for an icon at [iconInWindow] in [view]'s window. With animations off it asks for none. */
fun launchOrigin(view: View, iconInWindow: Rect, animationsDisabled: Boolean = false): LaunchOrigin {
    val inWindow = IntArray(2).also(view::getLocationInWindow)
    val onScreen = IntArray(2).also(view::getLocationOnScreen)
    // The options count from the view, the bounds from the screen.
    val inView = Rect(iconInWindow).apply { offset(-inWindow[0], -inWindow[1]) }
    return LaunchOrigin(
        bounds = Rect(inView).apply { offset(onScreen[0], onScreen[1]) },
        options = if (animationsDisabled) {
            null
        } else {
            ActivityOptions.makeScaleUpAnimation(view, inView.left, inView.top, inView.width(), inView.height()).toBundle()
        },
    )
}
