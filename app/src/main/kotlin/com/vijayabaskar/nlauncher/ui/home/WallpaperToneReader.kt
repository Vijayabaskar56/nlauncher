package com.vijayabaskar.nlauncher.ui.home

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import com.vijayabaskar.nlauncher.theme.WallpaperTone
import com.vijayabaskar.nlauncher.theme.wallpaperToneFor

/**
 * The home wallpaper's tone, renewed when the system reports new wallpaper colours. Reads only
 * the colours Android publishes for the wallpaper, never the wallpaper itself, so it needs no
 * permission. Before Android 8.1 there are no colours, and the wallpaper counts as dark.
 */
@Composable
fun rememberWallpaperTone(): WallpaperTone {
    val context = LocalContext.current
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) return WallpaperTone.Dark
    val tone = remember(context) { mutableStateOf(readWallpaperTone(context)) }
    DisposableEffect(context) {
        val manager = WallpaperManager.getInstance(context)
        val listener = WallpaperManager.OnColorsChangedListener { colors, which ->
            if (which and WallpaperManager.FLAG_SYSTEM != 0) tone.value = toneOf(colors)
        }
        val registered = runCatching { manager.addOnColorsChangedListener(listener, Handler(Looper.getMainLooper())) }.isSuccess
        // The wallpaper may have changed while Home was away.
        tone.value = readWallpaperTone(context)
        onDispose { if (registered) runCatching { manager.removeOnColorsChangedListener(listener) } }
    }
    return tone.value
}

@RequiresApi(Build.VERSION_CODES.O_MR1)
private fun readWallpaperTone(context: Context): WallpaperTone {
    val colors = runCatching { WallpaperManager.getInstance(context).getWallpaperColors(WallpaperManager.FLAG_SYSTEM) }.getOrNull()
    return toneOf(colors)
}

@RequiresApi(Build.VERSION_CODES.O_MR1)
private fun toneOf(colors: WallpaperColors?): WallpaperTone {
    if (colors == null) return WallpaperTone.Dark
    val hints = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) colors.colorHints else null
    val primary = Color(colors.primaryColor.toArgb()).luminance()
    return wallpaperToneFor(hints, primary)
}
