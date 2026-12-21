package com.vijayabaskar.nlauncher.theme

import com.vijayabaskar.nlauncher.settings.ThemeSettings
import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeSpecMappingTest {
    @Test
    fun defaultSettingsMapToTheKitsDefaultSpec() {
        val spec = ThemeSettings().toThemeSpec(
            darkPalette = BuiltInPalettes.Dark.colors,
            lightPalette = BuiltInPalettes.Light.colors,
        )

        assertEquals(ThemeSpec(), spec)
    }

    @Test
    fun defaultWallpaperBlurSettingAsksForTheDesignBackdropBlur() {
        assertEquals(V2Blur.backdrop, searchBackdropBlurDp(ThemeSettings().wallpaperBlurDp))
    }

    @Test
    fun everyStyleSettingReachesTheSpec() {
        val settings = ThemeSettings(
            mode = ThemeMode.Dark,
            backgroundOpacity = 0.4f,
            cornerRadiusDp = 6,
            density = LayoutDensity.Spacious,
            font = FontChoice.Serif,
            textScale = 1.2f,
        )

        val spec = settings.toThemeSpec(BuiltInPalettes.Black.colors, BuiltInPalettes.Light.colors)

        assertEquals(
            ThemeSpec(
                mode = ThemeMode.Dark,
                darkPalette = BuiltInPalettes.Black.colors,
                lightPalette = BuiltInPalettes.Light.colors,
                backgroundOpacity = 0.4f,
                cornerRadiusDp = 6,
                density = LayoutDensity.Spacious,
                font = FontChoice.Serif,
                textScale = 1.2f,
            ),
            spec,
        )
    }
}
