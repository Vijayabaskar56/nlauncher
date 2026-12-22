package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.vijayabaskar.nlauncher.settings.ThemeSettings

private const val PERCENT = 100f

/** The alpha of the black layer for the "Dim wallpaper" setting, 0 to 0.8. */
fun wallpaperDimAlpha(dimPercent: Int): Float = dimPercent.coerceIn(0, ThemeSettings.MAX_WALLPAPER_DIM_PERCENT) / PERCENT

/**
 * Darkens the wallpaper by [dimPercent]. Compose it first, under Home and Search, so it shades
 * the wallpaper and never the launcher's icons, text or widgets. Draws nothing at 0.
 */
@Composable
fun WallpaperDimLayer(dimPercent: Int, modifier: Modifier = Modifier) {
    val alpha = wallpaperDimAlpha(dimPercent)
    if (alpha <= 0f) return
    // Plain black whatever the theme: it stands for less light from the wallpaper, not a surface colour.
    Box(modifier.fillMaxSize().background(Color.Black.copy(alpha = alpha)))
}
