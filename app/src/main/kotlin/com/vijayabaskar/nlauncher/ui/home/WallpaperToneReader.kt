package com.vijayabaskar.nlauncher.ui.home

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.LocalActivity
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.WallpaperTone
import com.vijayabaskar.nlauncher.theme.wallpaperToneFor

/**
 * The home wallpaper's tone, renewed when the system reports new wallpaper colours. Reads only
 * the colours Android publishes for the wallpaper, never the wallpaper itself, so it needs no
 * permission. Before Android 8.1 there are no colours, and the wallpaper counts as dark.
 *
 * [dimPercent] is the "Dim wallpaper" setting: a strong enough dim makes a light wallpaper dark.
 */
@Composable
fun rememberWallpaperTone(dimPercent: Int): WallpaperTone {
    val context = LocalContext.current
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) return WallpaperTone.Dark
    val reading = remember(context) { mutableStateOf(readWallpaperColors(context)) }
    DisposableEffect(context) {
        val manager = WallpaperManager.getInstance(context)
        val listener = WallpaperManager.OnColorsChangedListener { colors, which ->
            if (which and WallpaperManager.FLAG_SYSTEM != 0) reading.value = colorsReadingOf(colors)
        }
        val registered = runCatching { manager.addOnColorsChangedListener(listener, Handler(Looper.getMainLooper())) }.isSuccess
        // The wallpaper may have changed while Home was away.
        reading.value = readWallpaperColors(context)
        onDispose { if (registered) runCatching { manager.removeOnColorsChangedListener(listener) } }
    }
    val colors = reading.value ?: return WallpaperTone.Dark
    return wallpaperToneFor(colors.hints, colors.primaryLuminance, wallpaperDimAlpha(dimPercent))
}

/** What the tone is worked out from, kept so a change of dim needs no new read. */
private data class WallpaperColorsReading(val hints: Int?, val primaryLuminance: Float)

@RequiresApi(Build.VERSION_CODES.O_MR1)
private fun readWallpaperColors(context: Context): WallpaperColorsReading? {
    val colors = runCatching { WallpaperManager.getInstance(context).getWallpaperColors(WallpaperManager.FLAG_SYSTEM) }.getOrNull()
    return colorsReadingOf(colors)
}

@RequiresApi(Build.VERSION_CODES.O_MR1)
private fun colorsReadingOf(colors: WallpaperColors?): WallpaperColorsReading? {
    if (colors == null) return null
    val hints = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) colors.colorHints else null
    return WallpaperColorsReading(hints, Color(colors.primaryColor.toArgb()).luminance())
}

/**
 * While Home shows, draws the status and navigation bar icons dark on a light wallpaper and light
 * on a dark one, whatever the app theme. Call it inside [com.vijayabaskar.nlauncher.theme.NLauncherHomeTheme],
 * after the activity's own bars effect, so it runs last on every Home recomposition.
 */
@Composable
fun HomeSystemBarsEffect() {
    val lightWallpaper = LauncherTheme.homeInk.isLightWallpaper
    val window = LocalActivity.current?.window ?: return
    val view = LocalView.current
    if (view.isInEditMode) return
    SideEffect {
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = lightWallpaper
        controller.isAppearanceLightNavigationBars = lightWallpaper
    }
}

/**
 * Hides the status bar for as long as this stays composed. A swipe from the top edge slides it in
 * over Home for a moment. Home lays out with [com.vijayabaskar.nlauncher.ui.restingSystemBars], so
 * nothing moves, and that swipe starts in the bar's space, above where Home's pull down listens.
 */
@Composable
internal fun HideStatusBarEffect() {
    val window = LocalActivity.current?.window ?: return
    val view = LocalView.current
    if (view.isInEditMode) return
    DisposableEffect(window, view) {
        val controller = WindowCompat.getInsetsController(window, view)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.statusBars())
        onDispose { controller.show(WindowInsetsCompat.Type.statusBars()) }
    }
}
