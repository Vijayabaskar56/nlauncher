package com.vijayabaskar.nlauncher.theme

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * Draws status and navigation bar icons dark on a light theme and light on a dark one, following
 * [LauncherTheme.colors]. Call it inside [NLauncherTheme].
 */
@Composable
fun SystemBarsEffect() {
    val isDark = LauncherTheme.colors.isDark
    val window = LocalActivity.current?.window ?: return
    val view = LocalView.current
    if (view.isInEditMode) return

    SideEffect {
        val insetsController = WindowCompat.getInsetsController(window, view)
        insetsController.isAppearanceLightStatusBars = !isDark
        insetsController.isAppearanceLightNavigationBars = !isDark
    }
}
