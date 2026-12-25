package com.vijayabaskar.nlauncher.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import kotlin.math.abs
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class WallpaperGlassTest {
    private val dark = resolveTokens(BuiltInPalettes.Dark.colors, ThemeSpec(), isDark = true).colors
    private val light = resolveTokens(BuiltInPalettes.Light.colors, ThemeSpec(), isDark = false).colors

    @Test
    fun aFlatWallpaperStaysTheSameToItsEdges() {
        val flat = IntArray(20 * 12) { 0xFF5A1E22.toInt() }
        assertArrayEquals(flat, boxBlur(flat, width = 20, height = 12, radius = 3, passes = 3))
    }

    @Test
    fun theBlurSmoothsGrainAway() {
        val width = 40
        val grain = IntArray(width * width) { index -> if ((index + index / width) % 2 == 0) grey(80) else grey(120) }
        val blurred = boxBlur(grain, width, width, radius = 3, passes = 3)
        assertTrue(blurred.all { pixel -> abs((pixel and 0xFF) - 100) <= 2 })
    }

    @Test
    fun theBlurKeepsLeftAndRightApart() {
        val width = 60
        val split = IntArray(width * 10) { index -> if (index % width < width / 2) grey(0) else grey(200) }
        val blurred = boxBlur(split, width, 10, radius = 3, passes = 3)
        assertEquals(0, blurred[0] and 0xFF)
        assertEquals(200, blurred[width - 1] and 0xFF)
        assertTrue((blurred[width / 2] and 0xFF) in 80..130)
    }

    @Test
    fun aNarrowerPictureThanTheBlurIsSafe() {
        val tiny = intArrayOf(grey(10), grey(30))
        assertEquals(2, boxBlur(tiny, width = 2, height = 1, radius = 3, passes = 3).size)
    }

    @Test
    fun theRangeHoldsEveryChannelOfEveryPixel() {
        val pixels = intArrayOf(0xFF10C040.toInt(), 0xFFA02030.toInt(), 0xFF5060F0.toInt())
        assertEquals(0xFF102030.toInt() to 0xFFA0C0F0.toInt(), channelRange(pixels))
    }

    @Test
    fun aMidWallpaperTakesTheThinnestTint() {
        val glass = glassOver(Color(0xFF808080), Color(0xFF808080))
        for (colors in listOf(dark, light)) {
            assertEquals(colors.glass.copy(alpha = 0.6f).toArgb(), glassTint(glass, colors.onGlass()).toArgb())
        }
    }

    @Test
    fun allInkReadsOnEveryWallpaperAndDim() {
        val levels = listOf(0, 60, 128, 200, 255)
        val tones = levels.flatMap { red -> levels.flatMap { green -> levels.map { blue -> Color(red, green, blue) } } }
        for (colors in listOf(dark, light)) {
            val ink = colors.onGlass()
            for (dim in listOf(0f, 0.3f, 0.8f)) {
                for (tone in tones) {
                    val tint = glassTint(glassOver(tone, tone).copy(dim = dim), ink)
                    val plate = tint.compositeOver(Color.Black.copy(alpha = dim).compositeOver(tone))
                    for (text in listOf(ink.text, ink.text2, ink.text3)) {
                        val contrast = contrastRatio(text, plate)
                        assertTrue("$tone, dim $dim, dark ${colors.isDark}: $contrast", contrast >= 4.5f)
                    }
                }
            }
        }
    }

    /** One plate can lie over the darkest part and the next over the lightest, with the same tint. */
    @Test
    fun allInkReadsOnBothEndsOfAMixedWallpaper() {
        for (colors in listOf(dark, light)) {
            val ink = colors.onGlass()
            val tint = glassTint(glassOver(Color.Black, Color.White), ink)
            for (tone in listOf(Color.Black, Color.White)) {
                assertTrue(contrastRatio(ink.text3, tint.compositeOver(tone)) >= 4.5f)
            }
        }
    }

    private fun glassOver(darkest: Color, lightest: Color) = WallpaperGlass(ImageBitmap(1, 1), darkest, lightest)

    private fun grey(level: Int) = 0xFF shl 24 or (level shl 16) or (level shl 8) or level
}
