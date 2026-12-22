package com.vijayabaskar.nlauncher.theme

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

/** Whether screens follow the system's dark theme or force one appearance. */
enum class ThemeMode { System, Light, Dark }

/** How tightly rows and panels are packed. */
enum class LayoutDensity { Compact, Comfortable, Spacious }

/** The family of the text styles that follow the font choice. */
enum class FontChoice { System, Monospace, Serif }

/** Ids of the palettes that ship with the kit. Their colours live in [BuiltInPalettes]. */
object PaletteIds {
    const val DARK = "builtin:dark"
    const val LIGHT = "builtin:light"
    const val BLACK = "builtin:black"

    /** Derived from the wallpaper at runtime, so it has a light and a dark form. */
    const val WALLPAPER = "builtin:wallpaper"
}

/**
 * The twelve colours a palette is made of. Every other colour on screen is derived from these.
 * Values are ARGB ints so a palette can be stored and sent between apps as it is.
 */
@Serializable
data class PaletteColors(
    val background: Int,
    val backgroundSecondary: Int,
    val text: Int,
    val selection: Int,
    val accent: Int,
    val red: Int,
    val orange: Int,
    val yellow: Int,
    val green: Int,
    val blue: Int,
    val purple: Int,
    val magenta: Int,
)

/** The ranges [ThemeSpec]'s values are clamped to, and their defaults. */
object ThemeLimits {
    const val DEFAULT_BACKGROUND_OPACITY = 0.88f
    const val DEFAULT_CORNER_RADIUS_DP = 16
    const val MAX_CORNER_RADIUS_DP = 28
    const val MAX_WALLPAPER_BLUR_DP = 40
    const val MAX_WALLPAPER_DIM_PERCENT = 80
    const val DEFAULT_TEXT_SCALE = 1f
    const val MIN_TEXT_SCALE = 0.7f
    const val MAX_TEXT_SCALE = 1.3f
}

/**
 * Everything the theme needs to draw, as plain values. An app maps its own settings to this;
 * the kit never reads storage. Out-of-range values are clamped to [ThemeLimits].
 */
@Immutable
data class ThemeSpec(
    val mode: ThemeMode = ThemeMode.System,
    val darkPalette: PaletteColors = BuiltInPalettes.Dark.colors,
    val lightPalette: PaletteColors = BuiltInPalettes.Light.colors,
    /** How much of the wallpaper the panel hides: 0 shows it fully, 1 hides it. */
    val backgroundOpacity: Float = ThemeLimits.DEFAULT_BACKGROUND_OPACITY,
    /** Base corner radius. Rows, fields and panels scale from it. */
    val cornerRadiusDp: Int = ThemeLimits.DEFAULT_CORNER_RADIUS_DP,
    val density: LayoutDensity = LayoutDensity.Comfortable,
    val font: FontChoice = FontChoice.System,
    val textScale: Float = ThemeLimits.DEFAULT_TEXT_SCALE,
) {
    fun paletteFor(isDark: Boolean): PaletteColors = if (isDark) darkPalette else lightPalette
}
