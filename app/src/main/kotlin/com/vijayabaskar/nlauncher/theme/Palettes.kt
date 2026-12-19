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
    /** v2 dark, sampled from Nothing OS: bg #000000, tile #1B1B1B, tile-2 #303030, text #F1F1F1, accent #F33A42. */
    val Dark = BuiltInPalette(
        id = PaletteIds.DARK,
        isDark = true,
        colors = PaletteColors(
            background = 0xFF000000.toInt(),
            backgroundSecondary = 0xFF1B1B1B.toInt(),
            text = 0xFFF1F1F1.toInt(),
            selection = 0xFF303030.toInt(),
            accent = 0xFFF33A42.toInt(),
            red = 0xFFFF453A.toInt(),
            orange = 0xFFFF9F0A.toInt(),
            yellow = 0xFFFFD60A.toInt(),
            green = 0xFF30D158.toInt(),
            blue = 0xFF0A84FF.toInt(),
            purple = 0xFFBF5AF2.toInt(),
            magenta = 0xFFFF375F.toInt(),
        ),
    )

    /** v2 light, sampled from Nothing OS: bg #F1F1F1, tile #FCFCFC, tile-2 #EAEAEA, text #1B1B1B; accent #C4141B for 4.5:1 on bg. */
    val Light = BuiltInPalette(
        id = PaletteIds.LIGHT,
        isDark = false,
        colors = PaletteColors(
            background = 0xFFF1F1F1.toInt(),
            backgroundSecondary = 0xFFFCFCFC.toInt(),
            text = 0xFF1B1B1B.toInt(),
            selection = 0xFFEAEAEA.toInt(),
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
