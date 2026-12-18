package com.vijayabaskar.nlauncher.theme

import android.os.Build
import android.view.Window
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import java.util.function.Consumer

/**
 * The blur radius the Search backdrop asks for: the design's [V2Blur.backdrop] while the
 * wallpaper-blur setting is at its default 0, otherwise the user's chosen strength (clamped to
 * [ThemeSettings.MAX_WALLPAPER_BLUR_DP]).
 */
fun searchBackdropBlurDp(configuredDp: Int): Int =
    if (configuredDp <= 0) V2Blur.backdrop else configuredDp.coerceIn(1, ThemeSettings.MAX_WALLPAPER_BLUR_DP)

/**
 * Blurs what is behind the launcher window, which on the Home screen is the wallpaper, by
 * [radiusDp] (clamped to [ThemeSettings.MAX_WALLPAPER_BLUR_DP]). Does nothing before Android 12,
 * at radius 0, or while the device has cross-window blur turned off (unsupported GPU, battery
 * saver); it follows that switch while shown, and clears the blur when it leaves composition.
 * Returns whether the blur is on, so glass drawn over it can be lighter.
 */
@Composable
fun WallpaperBlurEffect(radiusDp: Int): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
    val window = LocalActivity.current?.window ?: return false
    val radiusPx = with(LocalDensity.current) {
        radiusDp.coerceIn(0, ThemeSettings.MAX_WALLPAPER_BLUR_DP).dp.roundToPx()
    }
    var blurEnabled by remember(window) { mutableStateOf(false) }

    // Kept apart from the radius so dragging a blur slider does not re-register on every step.
    DisposableEffect(window) {
        // Called at once with the current state, then on every change.
        val onBlurEnabledChange = Consumer<Boolean> { enabled -> blurEnabled = enabled }
        window.windowManager.addCrossWindowBlurEnabledListener(onBlurEnabledChange)
        onDispose {
            window.windowManager.removeCrossWindowBlurEnabledListener(onBlurEnabledChange)
            window.setBlurBehind(0)
        }
    }
    // Read here, not inside the effect: a state read in a SideEffect does not recompose this
    // function, and the listener reports the switch only after the first composition.
    val appliedRadiusPx = if (blurEnabled) radiusPx else 0
    SideEffect { window.setBlurBehind(appliedRadiusPx) }
    return appliedRadiusPx > 0
}

/**
 * Blur-behind covers the whole screen behind the window. Window background blur would only
 * cover the window's bounds and needs a translucent, floating window, which the launcher is not.
 */
@RequiresApi(Build.VERSION_CODES.S)
private fun Window.setBlurBehind(radiusPx: Int) {
    val params = attributes
    val flags = if (radiusPx > 0) {
        params.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
    } else {
        params.flags and WindowManager.LayoutParams.FLAG_BLUR_BEHIND.inv()
    }
    // Each attributes write relayouts the window, so skip writes that change nothing.
    if (flags == params.flags && params.blurBehindRadius == radiusPx) return
    params.flags = flags
    params.blurBehindRadius = radiusPx
    attributes = params
}
