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
            background = 0xFF0A0908.toInt(),
            backgroundSecondary = 0xFF171513.toInt(),
            text = 0xFFF4F1EC.toInt(),
            selection = 0xFF302B27.toInt(),
            accent = 0xFFFF5A52.toInt(),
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
            background = 0xFFF2F1EF.toInt(),
            backgroundSecondary = 0xFFFFFFFF.toInt(),
            text = 0xFF111111.toInt(),
            selection = 0xFFDDD9D4.toInt(),
            accent = 0xFFC8102E.toInt(),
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
            backgroundSecondary = 0xFF100E0C.toInt(),
            selection = 0xFF26221F.toInt(),
        ),
    )

    val Wallpaper = BuiltInPalette(id = PaletteIds.WALLPAPER, isDark = null, colors = Dark.colors)

    val all: List<BuiltInPalette> = listOf(Dark, Light, Black, Wallpaper)
}
