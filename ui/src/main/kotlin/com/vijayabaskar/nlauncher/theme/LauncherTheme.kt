package com.vijayabaskar.nlauncher.theme

import android.content.Context
import android.os.Build
import androidx.compose.foundation.LocalIndication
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.ui.components.V2FillIndication
import kotlin.math.pow

internal val LocalLauncherTokens = staticCompositionLocalOf<LauncherTokens> {
    error("LauncherTheme was read outside NLauncherTheme")
}

/** What a `clickable` that names no indication draws; one instance, since a static local compares it. */
private val RowPress = V2FillIndication()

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
 * The least luminance a wallpaper the system calls light ([WALLPAPER_HINT_SUPPORTS_DARK_TEXT])
 * is taken to have, whatever its primary colour: Android gives that verdict only to an image whose
 * mean relative luminance is above 0.7 (`WallpaperColors.BRIGHT_IMAGE_MEAN_LUMINANCE`).
 */
internal const val HINTED_LIGHT_WALLPAPER_LUMINANCE = 0.7f

/**
 * The wallpaper's tone from what `WallpaperColors` reports. Either of the system's verdicts in
 * [colorHints] (Android 12 and later) decides. A wallpaper it calls neither, and every wallpaper
 * before Android 12, goes by the [primaryLuminance] of its primary colour; with no colours at all
 * the wallpaper counts as dark, which is what Home was drawn for.
 *
 * [dim] is the alpha of the black layer the launcher draws over the wallpaper, 0 to 1. It can only
 * darken: a light wallpaper turns dark once the grey of its luminance, dimmed by that layer, is
 * no longer above [LIGHT_WALLPAPER_LUMINANCE].
 */
fun wallpaperToneFor(colorHints: Int?, primaryLuminance: Float?, dim: Float = 0f): WallpaperTone {
    val knownLuminance = primaryLuminance?.takeUnless(Float::isNaN)
    val hintedLight = colorHints != null && colorHints and WALLPAPER_HINT_SUPPORTS_DARK_TEXT != 0
    val hintedDark = colorHints != null && colorHints and WALLPAPER_HINT_SUPPORTS_DARK_THEME != 0
    val luminance = when {
        hintedLight -> maxOf(knownLuminance ?: 0f, HINTED_LIGHT_WALLPAPER_LUMINANCE)
        hintedDark || knownLuminance == null -> return WallpaperTone.Dark
        knownLuminance <= LIGHT_WALLPAPER_LUMINANCE -> return WallpaperTone.Dark
        else -> knownLuminance
    }
    if (dim <= 0f) return WallpaperTone.Light
    return if (dimmedLuminance(luminance, dim) > LIGHT_WALLPAPER_LUMINANCE) WallpaperTone.Light else WallpaperTone.Dark
}

/**
 * The luminance of the grey of [luminance] under black at [dim] alpha. Compose blends in sRGB's
 * encoded values, so half a dim over white is #808080 (luminance 0.21), not a luminance of 0.5.
 */
private fun dimmedLuminance(luminance: Float, dim: Float): Float {
    val encoded = srgbEncode(luminance.coerceIn(0f, 1f)) * (1f - dim.coerceIn(0f, 1f))
    return Color(encoded, encoded, encoded).luminance()
}

private fun srgbEncode(linear: Float): Float =
    if (linear <= SRGB_LINEAR_CUTOFF) linear * SRGB_LINEAR_SLOPE else SRGB_SCALE * linear.pow(1f / SRGB_GAMMA) - SRGB_OFFSET

private const val SRGB_LINEAR_CUTOFF = 0.0031308f
private const val SRGB_LINEAR_SLOPE = 12.92f
private const val SRGB_SCALE = 1.055f
private const val SRGB_OFFSET = 0.055f
private const val SRGB_GAMMA = 2.4f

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
    spec: ThemeSpec,
    wallpaperTone: WallpaperTone,
    content: @Composable () -> Unit,
) {
    val isDark = isDarkAppearance(spec.mode, isSystemInDarkTheme())
    ProvideLauncherTheme(spec, V2Surface.Launcher, isDark) {
        ProvideHomeInk(wallpaperTone, content)
    }
}

/** [LauncherTheme.homeInk] for a surface of [tone], as the wallpaper is on Home. */
@Composable
fun ProvideHomeInk(tone: WallpaperTone, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalHomeInk provides homeInkFor(tone), content = content)
}

/**
 * Search's theme. Like [NLauncherHomeTheme] it keeps the [V2Surface.Launcher] surface and follows the
 * app theme: the light values in light mode, the dark ones in dark mode. Its ground is the solid page
 * colour, not the wallpaper.
 */
@Composable
fun NLauncherSearchTheme(
    spec: ThemeSpec,
    content: @Composable () -> Unit,
) {
    ProvideLauncherTheme(spec, V2Surface.Launcher, isDarkAppearance(spec.mode, isSystemInDarkTheme()), content)
}

/**
 * Provides [LauncherTheme] and a matching Material colour scheme, so Material components placed
 * inside follow the same palette.
 *
 * [surface] chooses the v2 ground: a [V2Surface.Launcher] screen is always drawn with the dark
 * values whatever [ThemeSpec.mode] or the system theme says; a [V2Surface.Page] screen
 * follows them. The default is [V2Surface.Page]. Home and Search, which follow the theme on the
 * Launcher surface, use [NLauncherHomeTheme] and [NLauncherSearchTheme].
 */
@Composable
fun NLauncherTheme(
    spec: ThemeSpec = ThemeSpec(),
    surface: V2Surface = V2Surface.Page,
    content: @Composable () -> Unit,
) {
    val isDark = isDarkForSurface(surface, spec.mode, isSystemInDarkTheme())
    ProvideLauncherTheme(spec, surface, isDark, content)
}

@Composable
private fun ProvideLauncherTheme(
    spec: ThemeSpec,
    surface: V2Surface,
    isDark: Boolean,
    content: @Composable () -> Unit,
) {
    val tokens = remember(spec, isDark, surface) { resolveTokens(spec, isDark, surface) }
    val materialColors = remember(tokens.colors) { tokens.colors.toMaterialColorScheme() }
    val materialTypography = remember(spec.font, spec.textScale) {
        materialTypographyFor(spec.font, clampedTextScale(spec.textScale))
    }

    MaterialTheme(colorScheme = materialColors, typography = materialTypography) {
        // MaterialTheme leaves content colour at its black default; only Surface sets it. It also
        // provides its ripple as the indication, so ours has to come after it.
        CompositionLocalProvider(
            LocalLauncherTokens provides tokens,
            LocalContentColor provides tokens.colors.text,
            LocalIndication provides RowPress,
            content = content,
        )
    }
}

/** The current theme with [colors] in place of its own, for content on an unusual ground. */
@Composable
internal fun ProvideLauncherColors(colors: LauncherColors, content: @Composable () -> Unit) {
    val current = LocalLauncherTokens.current
    val tokens = remember(current, colors) { current.copy(colors = colors) }
    CompositionLocalProvider(LocalLauncherTokens provides tokens, content = content)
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

/**
 * The wallpaper palette for one appearance, from the device's Material You colours. Without them
 * (before Android 12) it is the built-in palette of the same appearance.
 */
fun wallpaperPalette(context: Context, isDark: Boolean): PaletteColors =
    wallpaperPalette(dynamicColorScheme(context, isDark), isDark)

/**
 * The wallpaper palette for one appearance. The neutral colours and the accent come from the
 * device's Material You [dynamicScheme]; the seven hues stay those of the built-in palette, since
 * Material You has no red, green or blue that a user would recognise as such. Without a dynamic
 * scheme (before Android 12) it is the built-in palette of the same appearance.
 */
fun wallpaperPalette(dynamicScheme: ColorScheme?, isDark: Boolean): PaletteColors {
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

/** The built-in palette for one appearance: the fallback for any palette that cannot be found. */
fun builtInPaletteFor(isDark: Boolean): PaletteColors =
    if (isDark) BuiltInPalettes.Dark.colors else BuiltInPalettes.Light.colors

private fun dynamicColorScheme(context: Context, isDark: Boolean): ColorScheme? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
    return if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
}

/** Turns a theme spec into every token a screen reads, for one appearance and surface. */
fun resolveTokens(
    spec: ThemeSpec,
    isDark: Boolean,
    surface: V2Surface = V2Surface.Page,
): LauncherTokens {
    val backgroundOpacity = spec.backgroundOpacity
        .coerceInOrDefault(0f, 1f, ThemeLimits.DEFAULT_BACKGROUND_OPACITY)
    val cornerRadiusDp = spec.cornerRadiusDp.coerceIn(0, ThemeLimits.MAX_CORNER_RADIUS_DP)

    return LauncherTokens(
        colors = deriveColors(spec.paletteFor(isDark), backgroundOpacity, isDark),
        shapes = shapesFor(cornerRadiusDp),
        typography = typographyFor(spec.font, clampedTextScale(spec.textScale)),
        metrics = metricsFor(spec.density),
        surface = surface,
    )
}

private fun clampedTextScale(textScale: Float): Float =
    textScale.coerceInOrDefault(ThemeLimits.MIN_TEXT_SCALE, ThemeLimits.MAX_TEXT_SCALE, ThemeLimits.DEFAULT_TEXT_SCALE)

/** A settings file edited by hand can hold NaN, which [coerceIn] would pass straight through. */
private fun Float.coerceInOrDefault(minimum: Float, maximum: Float, default: Float): Float =
    if (isNaN()) default else coerceIn(minimum, maximum)
