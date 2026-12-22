package com.vijayabaskar.nlauncher.theme

import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.vijayabaskar.nlauncher.settings.CustomPalette
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.settings.paletteIdFor

// The launcher's side of the theme: it maps the stored ThemeSettings to the kit's ThemeSpec.
// This file's name must differ from every file in the kit, or the two ...Kt classes collide.

/** [NLauncherHomeTheme] for the launcher's stored theme settings. */
@Composable
fun NLauncherHomeTheme(
    settings: ThemeSettings,
    wallpaperTone: WallpaperTone,
    content: @Composable () -> Unit,
) = NLauncherHomeTheme(rememberThemeSpec(settings), wallpaperTone, content)

/** [NLauncherSearchTheme] for the launcher's stored theme settings. */
@Composable
fun NLauncherSearchTheme(
    settings: ThemeSettings,
    content: @Composable () -> Unit,
) = NLauncherSearchTheme(rememberThemeSpec(settings), content)

/** [NLauncherTheme] for the launcher's stored theme settings. */
@Composable
fun NLauncherTheme(
    settings: ThemeSettings,
    surface: V2Surface = V2Surface.Page,
    content: @Composable () -> Unit,
) = NLauncherTheme(rememberThemeSpec(settings), surface, content)

@Composable
private fun rememberThemeSpec(settings: ThemeSettings): ThemeSpec {
    val context = LocalContext.current
    return remember(context, settings) { settings.toThemeSpec(context) }
}

/** The kit's spec for [this], with both palettes looked up by id. */
fun ThemeSettings.toThemeSpec(context: Context): ThemeSpec = toThemeSpec(
    darkPalette = resolvePalette(context, paletteIdFor(isDark = true), customPalettes, isDark = true),
    lightPalette = resolvePalette(context, paletteIdFor(isDark = false), customPalettes, isDark = false),
)

/** The kit's spec for [this] with palettes already resolved. */
fun ThemeSettings.toThemeSpec(darkPalette: PaletteColors, lightPalette: PaletteColors): ThemeSpec = ThemeSpec(
    mode = mode,
    darkPalette = darkPalette,
    lightPalette = lightPalette,
    backgroundOpacity = backgroundOpacity,
    cornerRadiusDp = cornerRadiusDp,
    density = density,
    font = font,
    textScale = textScale,
)

/** Every token for [palette] drawn with [settings], for one appearance and surface. */
fun resolveTokens(
    palette: PaletteColors,
    settings: ThemeSettings,
    isDark: Boolean,
    surface: V2Surface = V2Surface.Page,
): LauncherTokens = resolveTokens(settings.toThemeSpec(darkPalette = palette, lightPalette = palette), isDark, surface)

/**
 * The colours of [paletteId] for one appearance. An id that no longer exists, or a custom palette
 * made for the other appearance, falls back to the built-in palette for [isDark].
 */
fun resolvePalette(
    context: Context,
    paletteId: String,
    customPalettes: List<CustomPalette>,
    isDark: Boolean,
): PaletteColors = if (paletteId == PaletteIds.WALLPAPER) {
    wallpaperPalette(context, isDark)
} else {
    resolvePaletteColors(paletteId, customPalettes, isDark) { null }
}

/**
 * [resolvePalette] without Android: [wallpaperScheme] supplies the device's Material You colours
 * for [isDark], or null when the device has none.
 */
internal fun resolvePaletteColors(
    paletteId: String,
    customPalettes: List<CustomPalette>,
    isDark: Boolean,
    wallpaperScheme: () -> ColorScheme?,
): PaletteColors {
    if (paletteId == PaletteIds.WALLPAPER) return wallpaperPalette(wallpaperScheme(), isDark)

    val builtIn = BuiltInPalettes.all.firstOrNull { palette -> palette.id == paletteId && palette.isDark == isDark }
    val custom = customPalettes.firstOrNull { palette -> palette.id == paletteId && palette.isDark == isDark }
    return builtIn?.colors ?: custom?.colors ?: builtInPaletteFor(isDark)
}
