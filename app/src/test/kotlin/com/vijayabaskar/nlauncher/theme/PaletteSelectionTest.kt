package com.vijayabaskar.nlauncher.theme

import com.vijayabaskar.nlauncher.settings.paletteIdFor
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.vijayabaskar.nlauncher.settings.CustomPalette
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PaletteSelectionTest {
    private val customDark = CustomPalette(
        id = "custom:night",
        name = "Night",
        isDark = true,
        colors = BuiltInPalettes.Dark.colors.copy(accent = 0xFF00AAFF.toInt()),
    )
    private val customLight = CustomPalette(
        id = "custom:day",
        name = "Day",
        isDark = false,
        colors = BuiltInPalettes.Light.colors.copy(accent = 0xFF0055AA.toInt()),
    )
    private val customPalettes = listOf(customDark, customLight)

    private fun resolve(paletteId: String, isDark: Boolean) =
        resolvePaletteColors(paletteId, customPalettes, isDark) { null }

    @Test
    fun modeSystemFollowsTheDevice() {
        assertTrue(isDarkForSurface(V2Surface.Page, ThemeMode.System, systemIsDark = true))
        assertFalse(isDarkForSurface(V2Surface.Page, ThemeMode.System, systemIsDark = false))
    }

    @Test
    fun modeLightAndDarkIgnoreTheDevice() {
        assertFalse(isDarkForSurface(V2Surface.Page, ThemeMode.Light, systemIsDark = true))
        assertTrue(isDarkForSurface(V2Surface.Page, ThemeMode.Dark, systemIsDark = false))
    }

    @Test
    fun eachAppearanceReadsItsOwnPaletteId() {
        val settings = ThemeSettings(darkPaletteId = PaletteIds.BLACK, lightPaletteId = customLight.id)

        assertEquals(PaletteIds.BLACK, settings.paletteIdFor(isDark = true))
        assertEquals(customLight.id, settings.paletteIdFor(isDark = false))
    }

    @Test
    fun builtInIdsResolveToTheirColours() {
        assertEquals(BuiltInPalettes.Dark.colors, resolve(PaletteIds.DARK, isDark = true))
        assertEquals(BuiltInPalettes.Black.colors, resolve(PaletteIds.BLACK, isDark = true))
        assertEquals(BuiltInPalettes.Light.colors, resolve(PaletteIds.LIGHT, isDark = false))
    }

    @Test
    fun customPalettesResolveForTheirOwnAppearance() {
        assertEquals(customDark.colors, resolve(customDark.id, isDark = true))
        assertEquals(customLight.colors, resolve(customLight.id, isDark = false))
    }

    @Test
    fun unknownIdFallsBackToTheBuiltInOfTheAppearance() {
        assertEquals(BuiltInPalettes.Dark.colors, resolve("custom:deleted", isDark = true))
        assertEquals(BuiltInPalettes.Light.colors, resolve("custom:deleted", isDark = false))
    }

    @Test
    fun paletteMadeForTheOtherAppearanceFallsBack() {
        assertEquals(BuiltInPalettes.Light.colors, resolve(customDark.id, isDark = false))
        assertEquals(BuiltInPalettes.Dark.colors, resolve(customLight.id, isDark = true))
        assertEquals(BuiltInPalettes.Light.colors, resolve(PaletteIds.BLACK, isDark = false))
        assertEquals(BuiltInPalettes.Dark.colors, resolve(PaletteIds.LIGHT, isDark = true))
    }

    @Test
    fun wallpaperWithoutDynamicColoursFallsBackPerAppearance() {
        assertEquals(BuiltInPalettes.Dark.colors, resolve(PaletteIds.WALLPAPER, isDark = true))
        assertEquals(BuiltInPalettes.Light.colors, resolve(PaletteIds.WALLPAPER, isDark = false))
    }

    @Test
    fun wallpaperTakesNeutralsAndAccentFromTheDynamicScheme() {
        val dark = darkColorScheme(
            primary = Color(0xFF9AD0FF),
            surface = Color(0xFF101418),
            onSurface = Color(0xFFE0E3E8),
            surfaceContainerHigh = Color(0xFF262A2F),
            surfaceContainerHighest = Color(0xFF31353A),
        )
        val light = lightColorScheme(
            primary = Color(0xFF00629D),
            surface = Color(0xFFF7F9FF),
            onSurface = Color(0xFF181C20),
            surfaceContainerHigh = Color(0xFFE6E8EE),
            surfaceContainerHighest = Color(0xFFE0E2E8),
        )

        for ((scheme, isDark) in listOf(dark to true, light to false)) {
            val palette = resolvePaletteColors(PaletteIds.WALLPAPER, emptyList(), isDark) { scheme }
            val builtIn = if (isDark) BuiltInPalettes.Dark.colors else BuiltInPalettes.Light.colors

            assertEquals(scheme.surface.toArgb(), palette.background)
            assertEquals(scheme.surfaceContainerHigh.toArgb(), palette.backgroundSecondary)
            assertEquals(scheme.onSurface.toArgb(), palette.text)
            assertEquals(scheme.surfaceContainerHighest.toArgb(), palette.selection)
            assertEquals(scheme.primary.toArgb(), palette.accent)
            assertEquals(
                listOf(builtIn.red, builtIn.orange, builtIn.yellow, builtIn.green, builtIn.blue, builtIn.purple, builtIn.magenta),
                listOf(palette.red, palette.orange, palette.yellow, palette.green, palette.blue, palette.purple, palette.magenta),
            )
        }
    }
}
