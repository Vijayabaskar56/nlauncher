package com.vijayabaskar.nlauncher.theme

import com.vijayabaskar.nlauncher.settings.ThemeSettings
import org.junit.Assert.assertEquals
import org.junit.Test

class GlassTest {
    private val colors = resolveTokens(BuiltInPalettes.Light.colors, ThemeSettings(), isDark = false).colors

    @Test
    fun withoutBlurBehindEveryLevelDrawsStrongGlass() {
        for (level in GlassLevel.entries) {
            assertEquals(level.name, colors.glassStrong, glassFill(colors, level, blurred = false))
        }
    }

    @Test
    fun overBlurEachLevelDrawsItsOwnGlass() {
        assertEquals(colors.glassLite, glassFill(colors, GlassLevel.Lite, blurred = true))
        assertEquals(colors.glass, glassFill(colors, GlassLevel.Regular, blurred = true))
        assertEquals(colors.glassStrong, glassFill(colors, GlassLevel.Strong, blurred = true))
    }
}
