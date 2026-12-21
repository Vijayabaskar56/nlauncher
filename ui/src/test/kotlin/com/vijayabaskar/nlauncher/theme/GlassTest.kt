package com.vijayabaskar.nlauncher.theme

import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Test

class GlassTest {
    private val colors = resolveTokens(BuiltInPalettes.Dark.colors, ThemeSpec(), isDark = true).colors

    @Test
    fun theSingleGlassSurfaceRecipeUsesTheV2GlassAndLineTokens() {
        assertEquals(0xE01B1B1BL, colors.glass.toArgb().toLong() and 0xFFFFFFFFL)
        assertEquals(0x0FFFFFFFL, colors.glassLine.toArgb().toLong() and 0xFFFFFFFFL)
    }
}
