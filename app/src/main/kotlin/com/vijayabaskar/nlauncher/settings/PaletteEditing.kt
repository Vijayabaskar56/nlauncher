package com.vijayabaskar.nlauncher.settings

import com.vijayabaskar.nlauncher.theme.PaletteIds
import com.vijayabaskar.nlauncher.theme.PaletteColors
import java.util.UUID

private const val CUSTOM_PALETTE_ID_PREFIX = "custom:"
private const val OPAQUE_ALPHA_MASK = 0xFF000000.toInt()

/** Longest name a custom palette keeps; longer names are cut so rows and cards stay one line. */
const val MAX_PALETTE_NAME_LENGTH = 40

/** One of the twelve colours of a palette, in the order the editor lists them. */
enum class PaletteRole {
    Background,
    BackgroundSecondary,
    Text,
    Selection,
    Accent,
    Red,
    Orange,
    Yellow,
    Green,
    Blue,
    Purple,
    Magenta,
}

/** The key a role is stored under in shared palette JSON. Matches the [PaletteColors] field name. */
val PaletteRole.key: String
    get() = name.replaceFirstChar(Char::lowercaseChar)

fun PaletteColors.colorFor(role: PaletteRole): Int = when (role) {
    PaletteRole.Background -> background
    PaletteRole.BackgroundSecondary -> backgroundSecondary
    PaletteRole.Text -> text
    PaletteRole.Selection -> selection
    PaletteRole.Accent -> accent
    PaletteRole.Red -> red
    PaletteRole.Orange -> orange
    PaletteRole.Yellow -> yellow
    PaletteRole.Green -> green
    PaletteRole.Blue -> blue
    PaletteRole.Purple -> purple
    PaletteRole.Magenta -> magenta
}

/** Palette colours are always opaque: the background opacity setting is what lets the wallpaper through. */
fun PaletteColors.withColor(role: PaletteRole, argb: Int): PaletteColors {
    val opaque = argb or OPAQUE_ALPHA_MASK
    return when (role) {
        PaletteRole.Background -> copy(background = opaque)
        PaletteRole.BackgroundSecondary -> copy(backgroundSecondary = opaque)
        PaletteRole.Text -> copy(text = opaque)
        PaletteRole.Selection -> copy(selection = opaque)
        PaletteRole.Accent -> copy(accent = opaque)
        PaletteRole.Red -> copy(red = opaque)
        PaletteRole.Orange -> copy(orange = opaque)
        PaletteRole.Yellow -> copy(yellow = opaque)
        PaletteRole.Green -> copy(green = opaque)
        PaletteRole.Blue -> copy(blue = opaque)
        PaletteRole.Purple -> copy(purple = opaque)
        PaletteRole.Magenta -> copy(magenta = opaque)
    }
}

fun newCustomPaletteId(): String = CUSTOM_PALETTE_ID_PREFIX + UUID.randomUUID()

fun cleanPaletteName(name: String): String = name.trim().take(MAX_PALETTE_NAME_LENGTH)

fun ThemeSettings.paletteIdFor(isDark: Boolean): String = if (isDark) darkPaletteId else lightPaletteId

fun ThemeSettings.selectPalette(isDark: Boolean, paletteId: String): ThemeSettings =
    if (isDark) copy(darkPaletteId = paletteId) else copy(lightPaletteId = paletteId)

fun ThemeSettings.addCustomPalette(palette: CustomPalette): ThemeSettings =
    copy(customPalettes = customPalettes + palette)

/** Adds [palette] and makes it the one in use for its appearance, so edits show at once. */
fun ThemeSettings.addAndSelectCustomPalette(palette: CustomPalette): ThemeSettings =
    addCustomPalette(palette).selectPalette(palette.isDark, palette.id)

fun ThemeSettings.renameCustomPalette(paletteId: String, name: String): ThemeSettings =
    updateCustomPalette(paletteId) { palette -> palette.copy(name = cleanPaletteName(name)) }

fun ThemeSettings.setCustomPaletteColor(paletteId: String, role: PaletteRole, argb: Int): ThemeSettings =
    updateCustomPalette(paletteId) { palette -> palette.copy(colors = palette.colors.withColor(role, argb)) }

/** Removes the palette. Where it was in use, that appearance goes back to its built-in palette. */
fun ThemeSettings.deleteCustomPalette(paletteId: String): ThemeSettings = copy(
    customPalettes = customPalettes.filterNot { palette -> palette.id == paletteId },
    darkPaletteId = if (darkPaletteId == paletteId) PaletteIds.DARK else darkPaletteId,
    lightPaletteId = if (lightPaletteId == paletteId) PaletteIds.LIGHT else lightPaletteId,
)

/** Back to the shipped look. Custom palettes are kept, because they cannot be recreated from defaults. */
fun ThemeSettings.resetAppearance(): ThemeSettings = ThemeSettings(customPalettes = customPalettes)

private fun ThemeSettings.updateCustomPalette(
    paletteId: String,
    change: (CustomPalette) -> CustomPalette,
): ThemeSettings = copy(
    customPalettes = customPalettes.map { palette -> if (palette.id == paletteId) change(palette) else palette },
)
