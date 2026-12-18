package com.vijayabaskar.nlauncher.theme

import com.vijayabaskar.nlauncher.settings.PaletteColors
import com.vijayabaskar.nlauncher.settings.PaletteIds

/**
 * A palette that ships with the app. [isDark] is null for the wallpaper palette, which has both
 * forms; its [colors] are only the fallback for devices without wallpaper colours.
 */
data class BuiltInPalette(
    val id: String,
    val isDark: Boolean?,
    val colors: PaletteColors,
)

object BuiltInPalettes {
    /** v2 dark: v2-bg #000000, v2-tile #141414, v2-tile-2 #212121, v2-text #FFFFFF, v2-accent #EB2A32. */
    val Dark = BuiltInPalette(
        id = PaletteIds.DARK,
        isDark = true,
        colors = PaletteColors(
            background = 0xFF000000.toInt(),
            backgroundSecondary = 0xFF141414.toInt(),
            text = 0xFFFFFFFF.toInt(),
            selection = 0xFF212121.toInt(),
            accent = 0xFFEB2A32.toInt(),
            red = 0xFFFF453A.toInt(),
            orange = 0xFFFF9F0A.toInt(),
            yellow = 0xFFFFD60A.toInt(),
            green = 0xFF30D158.toInt(),
            blue = 0xFF0A84FF.toInt(),
            purple = 0xFFBF5AF2.toInt(),
            magenta = 0xFFFF375F.toInt(),
        ),
    )

    /** v2 light: v2-bg #E9E9E6, v2-tile #FFFFFF, v2-tile-2 #E2E2DE, v2-text #0A0A0A; accent #C4141B for 4.5:1 on bg. */
    val Light = BuiltInPalette(
        id = PaletteIds.LIGHT,
        isDark = false,
        colors = PaletteColors(
            background = 0xFFE9E9E6.toInt(),
            backgroundSecondary = 0xFFFFFFFF.toInt(),
            text = 0xFF0A0A0A.toInt(),
            selection = 0xFFE2E2DE.toInt(),
            accent = 0xFFC4141B.toInt(),
            red = 0xFFD92D20.toInt(),
            orange = 0xFFC2540A.toInt(),
            yellow = 0xFF946200.toInt(),
            green = 0xFF1B873F.toInt(),
            blue = 0xFF0A66D8.toInt(),
            purple = 0xFF8E3FCB.toInt(),
            magenta = 0xFFD12B6B.toInt(),
        ),
    )

    val Black = BuiltInPalette(
        id = PaletteIds.BLACK,
        isDark = true,
        colors = Dark.colors,
    )

    val Wallpaper = BuiltInPalette(id = PaletteIds.WALLPAPER, isDark = null, colors = Dark.colors)

    val all: List<BuiltInPalette> = listOf(Dark, Light, Black, Wallpaper)
}
