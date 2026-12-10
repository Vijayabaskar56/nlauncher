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
    val Dark = BuiltInPalette(
        id = PaletteIds.DARK,
        isDark = true,
        colors = PaletteColors(
            background = 0xFF18181B.toInt(),
            backgroundSecondary = 0xFF27272A.toInt(),
            text = 0xFFF4F4F5.toInt(),
            selection = 0xFF303036.toInt(),
            accent = 0xFFFF6363.toInt(),
            red = 0xFFFF453A.toInt(),
            orange = 0xFFFF9F0A.toInt(),
            yellow = 0xFFFFD60A.toInt(),
            green = 0xFF30D158.toInt(),
            blue = 0xFF0A84FF.toInt(),
            purple = 0xFFBF5AF2.toInt(),
            magenta = 0xFFFF375F.toInt(),
        ),
    )

    val Light = BuiltInPalette(
        id = PaletteIds.LIGHT,
        isDark = false,
        colors = PaletteColors(
            background = 0xFFF7F7F8.toInt(),
            backgroundSecondary = 0xFFECECEE.toInt(),
            text = 0xFF18181B.toInt(),
            selection = 0xFFE0E0E4.toInt(),
            accent = 0xFFE5484D.toInt(),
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
        colors = Dark.colors.copy(
            background = 0xFF000000.toInt(),
            backgroundSecondary = 0xFF141416.toInt(),
            selection = 0xFF232326.toInt(),
        ),
    )

    val Wallpaper = BuiltInPalette(id = PaletteIds.WALLPAPER, isDark = null, colors = Dark.colors)

    val all: List<BuiltInPalette> = listOf(Dark, Light, Black, Wallpaper)
}
