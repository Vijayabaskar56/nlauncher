package com.vijayabaskar.nlauncher.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.vijayabaskar.nlauncher.settings.PaletteColors
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorDerivationTest {
    /** sRGB colours store alpha in eight bits. */
    private val alphaTolerance = 1f / 255f

    /** Every palette a user can pick without making one, in both forms of the wallpaper fallback. */
    private val builtInPalettes: List<Pair<String, PaletteColors>> =
        BuiltInPalettes.all.map { palette -> palette.id to palette.colors } +
            ("wallpaper fallback, light" to wallpaperPalette(null, isDark = false))

    private fun colorsFor(palette: PaletteColors, settings: ThemeSettings = ThemeSettings(), isDark: Boolean = true) =
        resolveTokens(palette, settings, isDark).colors

    @Test
    fun contrastRatioMatchesTheWcagExtremes() {
        assertEquals(21f, contrastRatio(Color.Black, Color.White), 0.01f)
        assertEquals(1f, contrastRatio(Color.Gray, Color.Gray), 0.001f)
    }

    @Test
    fun onAccentPicksWhicheverOfBlackOrWhiteReadsBetterForCustomPalettes() {
        for (accent in listOf(0xFFFF6363, 0xFFE5484D, 0xFF0A84FF, 0xFF1B873F, 0xFFFFD60A, 0xFF101010, 0xFFF0F0F0)) {
            val palette = BuiltInPalettes.Dark.colors.copy(accent = accent.toInt())
            val colors = colorsFor(palette)
            val other = if (colors.onAccent == Color.Black) Color.White else Color.Black

            assertTrue(colors.onAccent == Color.Black || colors.onAccent == Color.White)
            assertTrue(
                "accent ${accent.toString(16)}",
                contrastRatio(colors.onAccent, colors.accent) >= contrastRatio(other, colors.accent),
            )
        }
    }

    @Test
    fun builtInOnAccentReadsAtAaOnTheAccentInBothAppearances() {
        val dark = colorsFor(BuiltInPalettes.Dark.colors)
        val light = colorsFor(BuiltInPalettes.Light.colors, isDark = false)
        // The dark red is light enough that white misses AA on it, so its glyphs are black.
        assertEquals(Color.Black, dark.onAccent)
        assertEquals(Color.White, light.onAccent)
        assertTrue(contrastRatio(dark.onAccent, dark.accent) >= MIN_TEXT_CONTRAST)
        assertTrue(contrastRatio(light.onAccent, light.accent) >= MIN_TEXT_CONTRAST)
    }

    @Test
    fun secondaryTextReachesAaOnEveryBuiltInSurface() {
        for ((name, palette) in builtInPalettes) {
            val colors = colorsFor(palette)
            val surfaces = mapOf(
                "background" to Color(palette.background),
                "backgroundSecondary" to Color(palette.backgroundSecondary),
                "selection" to Color(palette.selection),
            )
            for ((surfaceName, surface) in surfaces) {
                val ratio = contrastRatio(colors.text2, surface)
                assertTrue("$name text2 on $surfaceName is $ratio", ratio >= MIN_TEXT_CONTRAST)
            }
        }
    }

    @Test
    fun tertiaryTextReachesItsFloorOnEveryBuiltInSurface() {
        for ((name, palette) in builtInPalettes) {
            val colors = colorsFor(palette)
            for (surface in listOf(palette.background, palette.backgroundSecondary, palette.selection)) {
                val ratio = contrastRatio(colors.text3, Color(surface))
                assertTrue("$name text3 is $ratio", ratio >= MIN_TERTIARY_TEXT_CONTRAST)
            }
        }
    }

    @Test
    fun lowContrastCustomPaletteKeepsDerivedTextWithinOneStepOfItsOwnText() {
        val murky = BuiltInPalettes.Dark.colors.copy(
            background = 0xFF404040.toInt(),
            backgroundSecondary = 0xFF484848.toInt(),
            selection = 0xFF505050.toInt(),
            text = 0xFF909090.toInt(),
        )
        val colors = colorsFor(murky)
        val oneStepBelowText = Color(murky.text).copy(alpha = 1f - TEXT_ALPHA_STEP)

        for (surface in listOf(murky.background, murky.backgroundSecondary, murky.selection).map(::Color)) {
            assertTrue(contrastRatio(Color(murky.text), surface) < MIN_TEXT_CONTRAST)
            val floor = contrastRatio(oneStepBelowText, surface)
            assertTrue(contrastRatio(colors.text2, surface) >= floor)
            assertTrue(contrastRatio(colors.text3, surface) >= floor)
        }
    }

    @Test
    fun borderlineCustomPaletteRaisesSecondaryAlphaUntilItReadsAtAa() {
        val dim = BuiltInPalettes.Dark.colors.copy(text = 0xFFA8A8A8.toInt())
        val colors = colorsFor(dim)

        assertTrue(colors.text2.alpha > SECONDARY_TEXT_ALPHA + alphaTolerance)
        for (surface in listOf(dim.background, dim.backgroundSecondary, dim.selection)) {
            assertTrue(contrastRatio(colors.text2, Color(surface)) >= MIN_TEXT_CONTRAST)
        }
    }

    @Test
    fun customPaletteDrivesTheV2Tokens() {
        val custom = BuiltInPalettes.Light.colors.copy(
            background = 0xFF123456.toInt(),
            backgroundSecondary = 0xFF234567.toInt(),
            selection = 0xFF345678.toInt(),
            text = 0xFFF0F0F0.toInt(),
            accent = 0xFF00AA88.toInt(),
        )
        val colors = colorsFor(custom, isDark = false)

        assertEquals(0xFF123456.toInt(), colors.bg.toArgb())
        assertEquals(0xFF234567.toInt(), colors.tile.toArgb())
        assertEquals(0xFF345678.toInt(), colors.tile2.toArgb())
        assertEquals(0xFFF0F0F0.toInt(), colors.text.toArgb())
        assertEquals(0xFF00AA88.toInt(), colors.accent.toArgb())
        assertEquals(colors.text, colors.inverse)
        assertNotEquals(colors.tile2, colors.tile3)
    }

    @Test
    fun backgroundOpacityIsAppliedToTheLegacyBackgroundAliasOnly() {
        val colors = colorsFor(BuiltInPalettes.Dark.colors, ThemeSettings(backgroundOpacity = 0.5f))

        assertEquals(0.5f, colors.background.alpha, alphaTolerance)
        assertEquals(BuiltInPalettes.Dark.colors.background, colors.background.copy(alpha = 1f).toArgb())
        assertEquals(1f, colors.bg.alpha)
        assertEquals(1f, colors.tile.alpha)
    }

    @Test
    fun backgroundOpacityIsClampedToZeroToOne() {
        val palette = BuiltInPalettes.Dark.colors

        assertEquals(0f, colorsFor(palette, ThemeSettings(backgroundOpacity = -0.4f)).background.alpha, alphaTolerance)
        assertEquals(1f, colorsFor(palette, ThemeSettings(backgroundOpacity = 3f)).background.alpha, alphaTolerance)
        assertEquals(
            ThemeSettings.DEFAULT_BACKGROUND_OPACITY,
            colorsFor(palette, ThemeSettings(backgroundOpacity = Float.NaN)).background.alpha,
            alphaTolerance,
        )
    }

    @Test
    fun isDarkIsCarriedIntoTheColours() {
        assertTrue(colorsFor(BuiltInPalettes.Dark.colors, isDark = true).isDark)
        assertTrue(!colorsFor(BuiltInPalettes.Light.colors, isDark = false).isDark)
    }
}
