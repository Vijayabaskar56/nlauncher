package com.vijayabaskar.nlauncher.theme

import com.vijayabaskar.nlauncher.settings.ThemeSettings
import org.junit.Assert.assertEquals
import org.junit.Test

class GlassTest {
    private val colors = resolveTokens(BuiltInPalettes.Dark.colors, ThemeSettings(), isDark = true).colors

    @Test
    fun everyGlassLevelDrawsTheV2GlassToken() {
        for (level in GlassLevel.entries) {
            assertEquals(level.name, colors.glass, glassFill(colors, level, blurred = false))
            assertEquals(level.name, colors.glass, glassFill(colors, level, blurred = true))
        }
    }
}
