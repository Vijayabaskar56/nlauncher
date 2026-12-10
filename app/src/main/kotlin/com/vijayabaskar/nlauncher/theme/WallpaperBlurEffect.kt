package com.vijayabaskar.nlauncher.theme

import android.os.Build
import android.view.Window
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import java.util.function.Consumer

/**
 * Blurs what is behind the launcher window, which on the Home screen is the wallpaper, by
 * [radiusDp] (clamped to [ThemeSettings.MAX_WALLPAPER_BLUR_DP]). Does nothing before Android 12,
 * at radius 0, or while the device has cross-window blur turned off (unsupported GPU, battery
 * saver); it follows that switch while shown, and clears the blur when it leaves composition.
 */
@Composable
fun WallpaperBlurEffect(radiusDp: Int) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    val window = LocalActivity.current?.window ?: return
    val radiusPx = with(LocalDensity.current) {
        radiusDp.coerceIn(0, ThemeSettings.MAX_WALLPAPER_BLUR_DP).dp.roundToPx()
    }

    DisposableEffect(window, radiusPx) {
        // A previous non-zero radius was already cleared by its own onDispose.
        if (radiusPx == 0) return@DisposableEffect onDispose {}
        // Called at once with the current state, then on every change.
        val onBlurEnabledChange = Consumer<Boolean> { enabled -> window.setBlurBehind(if (enabled) radiusPx else 0) }
        window.windowManager.addCrossWindowBlurEnabledListener(onBlurEnabledChange)
        onDispose {
            window.windowManager.removeCrossWindowBlurEnabledListener(onBlurEnabledChange)
            window.setBlurBehind(0)
        }
    }
}

/**
 * Blur-behind covers the whole screen behind the window. Window background blur would only
 * cover the window's bounds and needs a translucent, floating window, which the launcher is not.
 */
@RequiresApi(Build.VERSION_CODES.S)
private fun Window.setBlurBehind(radiusPx: Int) {
    val params = attributes
    params.flags = if (radiusPx > 0) {
        params.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
    } else {
        params.flags and WindowManager.LayoutParams.FLAG_BLUR_BEHIND.inv()
    }
    params.blurBehindRadius = radiusPx
    attributes = params
}
