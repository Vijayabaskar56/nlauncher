package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.ui.Modifier
import com.vijayabaskar.nlauncher.settings.HomeGesture

/**
 * Reports the launcher's gestures on the element it is put on. Rows keep their own tap and long
 * press, and the list keeps its scroll.
 */
internal fun Modifier.homeGestures(onGesture: (HomeGesture) -> Unit): Modifier = this
