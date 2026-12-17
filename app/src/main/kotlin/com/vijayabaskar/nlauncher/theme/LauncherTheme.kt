package com.vijayabaskar.nlauncher.theme

import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import com.vijayabaskar.nlauncher.settings.CustomPalette
import com.vijayabaskar.nlauncher.settings.PaletteColors
import com.vijayabaskar.nlauncher.settings.PaletteIds
import com.vijayabaskar.nlauncher.settings.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings

private val LocalLauncherTokens = staticCompositionLocalOf<LauncherTokens> {
    error("LauncherTheme was read outside NLauncherTheme")
}

/** Reads the current design tokens. */
object LauncherTheme {
    val colors: LauncherColors
        @Composable @ReadOnlyComposable get() = LocalLauncherTokens.current.colors

    val shapes: LauncherShapes
        @Composable @ReadOnlyComposable get() = LocalLauncherTokens.current.shapes

    val typography: LauncherTypography
        @Composable @ReadOnlyComposable get() = LocalLauncherTokens.current.typography

    val metrics: LauncherMetrics
        @Composable @ReadOnlyComposable get() = LocalLauncherTokens.current.metrics

    /** Which v2 ground this screen sits on. */
    val surface: V2Surface
        @Composable @ReadOnlyComposable get() = LocalLauncherTokens.current.surface

    val isLauncher: Boolean
        @Composable @ReadOnlyComposable get() = LocalLauncherTokens.current.surface == V2Surface.Launcher
}

/**
 * Provides [LauncherTheme] and a matching Material colour scheme, so Material components placed
 * inside follow the same palette.
 *
 * [surface] chooses the v2 ground: a [V2Surface.Launcher] screen is always drawn with the dark
 * values whatever [ThemeSettings.mode] or the system theme says; a [V2Surface.Page] screen
 * follows them. The default is [V2Surface.Page].
 */
@Composable
fun NLauncherTheme(
    settings: ThemeSettings = ThemeSettings(),
    surface: V2Surface = V2Surface.Page,
    content: @Composable () -> Unit,
) {
    val systemIsDark = isSystemInDarkTheme()
    val isDark = isDarkForSurface(surface, settings.mode, systemIsDark)
    val context = LocalContext.current
    val paletteId = paletteIdFor(settings, isDark)
    val palette = remember(context, paletteId, settings.customPalettes, isDark) {
        resolvePalette(context, paletteId, settings.customPalettes, isDark)
    }
    val tokens = remember(palette, settings, isDark, surface) { resolveTokens(palette, settings, isDark, surface) }
    val materialColors = remember(tokens.colors) { tokens.colors.toMaterialColorScheme() }
    val materialTypography = remember(settings.font, settings.textScale) {
        materialTypographyFor(settings.font, clampedTextScale(settings.textScale))
    }

    MaterialTheme(colorScheme = materialColors, typography = materialTypography) {
        // MaterialTheme leaves content colour at its black default; only Surface sets it.
        CompositionLocalProvider(
            LocalLauncherTokens provides tokens,
            LocalContentColor provides tokens.colors.text,
            content = content,
        )
    }
}

internal fun isDarkAppearance(mode: ThemeMode, systemIsDark: Boolean): Boolean = when (mode) {
    ThemeMode.System -> systemIsDark
    ThemeMode.Light -> false
    ThemeMode.Dark -> true
}

/** Launcher surfaces always use dark values; Page surfaces follow the mode and system theme. */
fun isDarkForSurface(surface: V2Surface, mode: ThemeMode, systemIsDark: Boolean): Boolean = when (surface) {
    V2Surface.Launcher -> true
    V2Surface.Page -> isDarkAppearance(mode, systemIsDark)
}

internal fun paletteIdFor(settings: ThemeSettings, isDark: Boolean): String =
    if (isDark) settings.darkPaletteId else settings.lightPaletteId

/**
 * The colours of [paletteId] for one appearance. An id that no longer exists, or a custom palette
 * made for the other appearance, falls back to the built-in palette for [isDark].
 */
fun resolvePalette(
    context: Context,
    paletteId: String,
    customPalettes: List<CustomPalette>,
    isDark: Boolean,
): PaletteColors = resolvePaletteColors(paletteId, customPalettes, isDark) {
    dynamicColorScheme(context, isDark)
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

/**
 * The wallpaper palette for one appearance. The neutral colours and the accent come from the
 * device's Material You [dynamicScheme]; the seven hues stay those of the built-in palette, since
 * Material You has no red, green or blue that a user would recognise as such. Without a dynamic
 * scheme (before Android 12) it is the built-in palette of the same appearance.
 */
internal fun wallpaperPalette(dynamicScheme: ColorScheme?, isDark: Boolean): PaletteColors {
    val base = builtInPaletteFor(isDark)
    if (dynamicScheme == null) return base

    return base.copy(
        background = dynamicScheme.surface.toArgb(),
        backgroundSecondary = dynamicScheme.surfaceContainerHigh.toArgb(),
        text = dynamicScheme.onSurface.toArgb(),
        selection = dynamicScheme.surfaceContainerHighest.toArgb(),
        accent = dynamicScheme.primary.toArgb(),
    )
}

private fun builtInPaletteFor(isDark: Boolean): PaletteColors =
    if (isDark) BuiltInPalettes.Dark.colors else BuiltInPalettes.Light.colors

private fun dynamicColorScheme(context: Context, isDark: Boolean): ColorScheme? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
    return if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
}

/** Turns a palette and the theme settings into every token a screen reads. */
fun resolveTokens(
    palette: PaletteColors,
    settings: ThemeSettings,
    isDark: Boolean,
    surface: V2Surface = V2Surface.Page,
): LauncherTokens {
    val backgroundOpacity = settings.backgroundOpacity
        .coerceInOrDefault(0f, 1f, ThemeSettings.DEFAULT_BACKGROUND_OPACITY)
    val cornerRadiusDp = settings.cornerRadiusDp.coerceIn(0, ThemeSettings.MAX_CORNER_RADIUS_DP)

    return LauncherTokens(
        colors = deriveColors(palette, backgroundOpacity, isDark),
        shapes = shapesFor(cornerRadiusDp),
        typography = typographyFor(settings.font, clampedTextScale(settings.textScale)),
        metrics = metricsFor(settings.density),
        surface = surface,
    )
}

private const val DEFAULT_TEXT_SCALE = 1f

private fun clampedTextScale(textScale: Float): Float =
    textScale.coerceInOrDefault(ThemeSettings.MIN_TEXT_SCALE, ThemeSettings.MAX_TEXT_SCALE, DEFAULT_TEXT_SCALE)

/** A settings file edited by hand can hold NaN, which [coerceIn] would pass straight through. */
private fun Float.coerceInOrDefault(minimum: Float, maximum: Float, default: Float): Float =
    if (isNaN()) default else coerceIn(minimum, maximum)
