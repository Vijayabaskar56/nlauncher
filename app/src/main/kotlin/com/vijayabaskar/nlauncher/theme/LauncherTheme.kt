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
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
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

    /**
     * Ink drawn straight on the wallpaper on Home: the clock, labels, page dots and edit frames.
     * It follows the wallpaper, while [colors] (plates and the ink on them) follow the app theme.
     * Outside [NLauncherHomeTheme] it is the dark-wallpaper ink.
     */
    val homeInk: HomeInk
        @Composable @ReadOnlyComposable get() = LocalHomeInk.current
}

/** Whether the wallpaper behind Home is light or dark, which decides [HomeInk]. */
enum class WallpaperTone { Dark, Light }

/** `WallpaperColors.HINT_SUPPORTS_DARK_TEXT`: the system's own verdict that dark text reads on it. */
const val WALLPAPER_HINT_SUPPORTS_DARK_TEXT: Int = 1

/** `WallpaperColors.HINT_SUPPORTS_DARK_THEME`: the system's verdict that the wallpaper is dark. */
const val WALLPAPER_HINT_SUPPORTS_DARK_THEME: Int = 2

/**
 * Above this relative luminance a wallpaper's primary colour counts as light. Near where dark ink
 * starts to out-contrast white (about 0.2), nudged up because one colour stands for a whole image.
 */
internal const val LIGHT_WALLPAPER_LUMINANCE = 0.3f

/**
 * The wallpaper's tone from what `WallpaperColors` reports. Either of the system's verdicts in
 * [colorHints] (Android 12 and later) decides. A wallpaper it calls neither, and every wallpaper
 * before Android 12, goes by the [primaryLuminance] of its primary colour; with no colours at all
 * the wallpaper counts as dark, which is what Home was drawn for.
 */
fun wallpaperToneFor(colorHints: Int?, primaryLuminance: Float?): WallpaperTone = when {
    colorHints != null && colorHints and WALLPAPER_HINT_SUPPORTS_DARK_TEXT != 0 -> WallpaperTone.Light
    colorHints != null && colorHints and WALLPAPER_HINT_SUPPORTS_DARK_THEME != 0 -> WallpaperTone.Dark
    primaryLuminance != null && !primaryLuminance.isNaN() ->
        if (primaryLuminance > LIGHT_WALLPAPER_LUMINANCE) WallpaperTone.Light else WallpaperTone.Dark
    else -> WallpaperTone.Dark
}

/**
 * Home's on-wallpaper roles. [ink] is the clock figure and the active page dot, [ink2] labels and
 * the date line, [dotOff] an unlit clock dot behind the lit ones, [pageDotOff] an inactive page
 * dot, which stands alone and needs more presence, [frame] edit outlines, and [halo] the soft
 * glow of the opposite tone under every loose glyph, text and clock dot.
 *
 * Home picks one ink for the whole wallpaper from `WallpaperColors`, so on a mixed wallpaper the
 * ink can land on a patch of its own tone. The halo is what keeps it readable there: it is
 * invisible on the tone the ink was picked for and outlines the ink on the other.
 */
@Immutable
data class HomeInk(
    val ink: Color,
    val ink2: Color,
    val dotOff: Color,
    val pageDotOff: Color,
    val frame: Color,
    val halo: LauncherShadow,
    val isLightWallpaper: Boolean,
)

private val DarkWallpaperInk = HomeInk(
    ink = Color(0xFFF7F7F7),
    ink2 = Color(0xFFF7F7F7).copy(alpha = 0.86f),
    dotOff = Color.White.copy(alpha = 0.1f),
    pageDotOff = Color.White.copy(alpha = 0.34f),
    frame = Color.White.copy(alpha = 0.55f),
    halo = LauncherShadow(color = Color.Black.copy(alpha = 0.6f), offsetY = 0.dp, blurRadius = 2.dp),
    isLightWallpaper = false,
)

private val LightWallpaperInk = HomeInk(
    ink = Color(0xFF141414),
    ink2 = Color(0xFF141414).copy(alpha = 0.82f),
    dotOff = Color.Black.copy(alpha = 0.07f),
    pageDotOff = Color.Black.copy(alpha = 0.24f),
    frame = Color.Black.copy(alpha = 0.5f),
    halo = LauncherShadow(color = Color.White.copy(alpha = 0.65f), offsetY = 0.dp, blurRadius = 2.dp),
    isLightWallpaper = true,
)

/** The on-wallpaper ink for [tone]: light ink on a dark wallpaper, dark ink on a light one. */
fun homeInkFor(tone: WallpaperTone): HomeInk = when (tone) {
    WallpaperTone.Dark -> DarkWallpaperInk
    WallpaperTone.Light -> LightWallpaperInk
}

private val LocalHomeInk = staticCompositionLocalOf { DarkWallpaperInk }

/**
 * Home's theme. Its plates (icon circles, folders, widget plates, the dock, the search pill, menus
 * and the edit bar) follow the app theme like Nothing's Home: white with dark glyphs in light
 * mode, dark glass in dark mode. It keeps the [V2Surface.Launcher] surface, so components still
 * draw their wallpaper variants. Ink drawn straight on the wallpaper follows [wallpaperTone]
 * through [LauncherTheme.homeInk].
 */
@Composable
fun NLauncherHomeTheme(
    settings: ThemeSettings,
    wallpaperTone: WallpaperTone,
    content: @Composable () -> Unit,
) {
    val isDark = isDarkAppearance(settings.mode, isSystemInDarkTheme())
    ProvideLauncherTheme(settings, V2Surface.Launcher, isDark) {
        CompositionLocalProvider(LocalHomeInk provides homeInkFor(wallpaperTone), content = content)
    }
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
    val isDark = isDarkForSurface(surface, settings.mode, isSystemInDarkTheme())
    ProvideLauncherTheme(settings, surface, isDark, content)
}

@Composable
private fun ProvideLauncherTheme(
    settings: ThemeSettings,
    surface: V2Surface,
    isDark: Boolean,
    content: @Composable () -> Unit,
) {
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
