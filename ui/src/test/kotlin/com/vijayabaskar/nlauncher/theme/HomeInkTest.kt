package com.vijayabaskar.nlauncher.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeInkTest {
    @Test
    fun `the system's verdicts decide the tone when it gives one`() {
        assertEquals(WallpaperTone.Light, wallpaperToneFor(WALLPAPER_HINT_SUPPORTS_DARK_TEXT, primaryLuminance = 0.05f))
        assertEquals(WallpaperTone.Light, wallpaperToneFor(WALLPAPER_HINT_SUPPORTS_DARK_TEXT or 4, primaryLuminance = null))
        assertEquals(WallpaperTone.Dark, wallpaperToneFor(WALLPAPER_HINT_SUPPORTS_DARK_THEME, primaryLuminance = 0.95f))
    }

    @Test
    fun `hints without a verdict fall back to the primary colour`() {
        assertEquals(WallpaperTone.Light, wallpaperToneFor(0, primaryLuminance = 0.6f))
        assertEquals(WallpaperTone.Light, wallpaperToneFor(4, primaryLuminance = 0.6f))
        assertEquals(WallpaperTone.Dark, wallpaperToneFor(4, primaryLuminance = 0.1f))
    }

    @Test
    fun `without hints the primary colour's luminance decides`() {
        assertEquals(WallpaperTone.Light, wallpaperToneFor(null, primaryLuminance = 0.8f))
        assertEquals(WallpaperTone.Dark, wallpaperToneFor(null, primaryLuminance = 0.2f))
        assertEquals(WallpaperTone.Dark, wallpaperToneFor(null, primaryLuminance = LIGHT_WALLPAPER_LUMINANCE))
    }

    @Test
    fun `an unknown wallpaper counts as dark`() {
        assertEquals(WallpaperTone.Dark, wallpaperToneFor(null, primaryLuminance = null))
        assertEquals(WallpaperTone.Dark, wallpaperToneFor(null, primaryLuminance = Float.NaN))
    }

    @Test
    fun `with no dim the verdict is the plain one`() {
        assertEquals(WallpaperTone.Light, wallpaperToneFor(WALLPAPER_HINT_SUPPORTS_DARK_TEXT, primaryLuminance = 0.05f, dim = 0f))
        assertEquals(WallpaperTone.Light, wallpaperToneFor(null, primaryLuminance = 0.8f, dim = 0f))
        assertEquals(WallpaperTone.Dark, wallpaperToneFor(null, primaryLuminance = 0.2f, dim = 0f))
    }

    @Test
    fun `a light dim leaves a white wallpaper light`() {
        assertEquals(WallpaperTone.Light, wallpaperToneFor(null, primaryLuminance = 1f, dim = 0.2f))
        assertEquals(WallpaperTone.Light, wallpaperToneFor(WALLPAPER_HINT_SUPPORTS_DARK_TEXT, primaryLuminance = 1f, dim = 0.2f))
    }

    @Test
    fun `half a dim turns a white wallpaper mid grey, which takes light ink`() {
        // Black at 50% over white composites in sRGB to #808080, whose luminance is about 0.21, not 0.5.
        assertEquals(WallpaperTone.Dark, wallpaperToneFor(null, primaryLuminance = 1f, dim = 0.5f))
        assertEquals(WallpaperTone.Dark, wallpaperToneFor(WALLPAPER_HINT_SUPPORTS_DARK_TEXT, primaryLuminance = 1f, dim = 0.5f))
    }

    @Test
    fun `the system's light verdict does not outlast a strong dim`() {
        // Hinted light though its primary colour is dark: the hint vouches for a bright image overall.
        assertEquals(WallpaperTone.Dark, wallpaperToneFor(WALLPAPER_HINT_SUPPORTS_DARK_TEXT, primaryLuminance = 0.05f, dim = 0.6f))
        assertEquals(WallpaperTone.Dark, wallpaperToneFor(WALLPAPER_HINT_SUPPORTS_DARK_TEXT, primaryLuminance = null, dim = 0.6f))
        assertEquals(WallpaperTone.Light, wallpaperToneFor(WALLPAPER_HINT_SUPPORTS_DARK_TEXT, primaryLuminance = 0.05f, dim = 0.1f))
    }

    @Test
    fun `a dim never makes a dark wallpaper light`() {
        assertEquals(WallpaperTone.Dark, wallpaperToneFor(WALLPAPER_HINT_SUPPORTS_DARK_THEME, primaryLuminance = 0.9f, dim = 0.8f))
        assertEquals(WallpaperTone.Dark, wallpaperToneFor(null, primaryLuminance = 0.1f, dim = 0.3f))
        assertEquals(WallpaperTone.Dark, wallpaperToneFor(null, primaryLuminance = null, dim = 0.3f))
    }

    @Test
    fun `the dim's flip point matches the luminance of the composited colour`() {
        // Only a luminance is known, so the rule dims the grey of that luminance, as the black layer would.
        for (grey in listOf(Color.White, Color(0xFFF2F2F2), Color(0xFFC8C8C8))) {
            for (percent in 0..80) {
                val dim = percent / 100f
                val composited = Color.Black.copy(alpha = dim).compositeOver(grey)
                val expected = if (composited.luminance() > LIGHT_WALLPAPER_LUMINANCE) WallpaperTone.Light else WallpaperTone.Dark
                assertEquals("$grey at $percent%", expected, wallpaperToneFor(null, primaryLuminance = grey.luminance(), dim = dim))
            }
        }
    }

    @Test
    fun `ink is light on a dark wallpaper and dark on a light one`() {
        val dark = homeInkFor(WallpaperTone.Dark)
        val light = homeInkFor(WallpaperTone.Light)
        assertTrue(!dark.isLightWallpaper && light.isLightWallpaper)
        // Against the ends of each tone, the clock and labels clear AA body contrast.
        val darkWallpaper = Color(0xFF3A3A3A)
        val lightWallpaper = Color(0xFFD9E7EF)
        assertTrue(contrastRatio(dark.ink, darkWallpaper) >= MIN_TEXT_CONTRAST)
        assertTrue(contrastRatio(dark.ink2.compositeOver(darkWallpaper), darkWallpaper) >= MIN_TEXT_CONTRAST)
        assertTrue(contrastRatio(light.ink, lightWallpaper) >= MIN_TEXT_CONTRAST)
        assertTrue(contrastRatio(light.ink2.compositeOver(lightWallpaper), lightWallpaper) >= MIN_TEXT_CONTRAST)
    }

    @Test
    fun `on a patch of its own tone the halo still sets the ink apart`() {
        // A mixed wallpaper: the ink was picked for the rest, and the clock lands on this patch.
        val paleSky = Color(0xFFF0F0F6)
        val nightBand = Color(0xFF15161C)
        val dark = homeInkFor(WallpaperTone.Dark)
        val light = homeInkFor(WallpaperTone.Light)
        assertTrue(contrastRatio(dark.ink, dark.halo.color.compositeOver(paleSky)) >= MIN_TEXT_CONTRAST)
        assertTrue(contrastRatio(light.ink, light.halo.color.compositeOver(nightBand)) >= MIN_TEXT_CONTRAST)
    }

    @Test
    fun `ink never carries the accent red`() {
        for (tone in WallpaperTone.entries) {
            val ink = homeInkFor(tone)
            for (color in listOf(ink.ink, ink.ink2, ink.dotOff, ink.pageDotOff, ink.frame)) {
                assertEquals("grey ink for $tone", color.red, color.green, 0.001f)
                assertEquals("grey ink for $tone", color.green, color.blue, 0.001f)
            }
        }
    }
}
