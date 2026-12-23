package com.vijayabaskar.nlauncher.apps

import android.graphics.Rect
import android.view.View

/** Where on the screen the icon at [iconInWindow] in [view]'s window is, which the app opened from it is told. */
fun launchOrigin(view: View, iconInWindow: Rect): Rect {
    val inWindow = IntArray(2).also(view::getLocationInWindow)
    val onScreen = IntArray(2).also(view::getLocationOnScreen)
    return Rect(iconInWindow).apply { offset(onScreen[0] - inWindow[0], onScreen[1] - inWindow[1]) }
}
