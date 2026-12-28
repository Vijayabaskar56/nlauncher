package com.vijayabaskar.nlauncher.icons

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Icons drawn as plain pixels, standing in for real ones: a light glyph on a coloured plate, a
 * multicolour logo on white, a play button with a hole, an opaque full-bleed foreground, a
 * gradient plate, and legacy icons with and without a plate or a shadow.
 */
class GlyphExtractionTest {
    private val side = 96

    private fun canvas(fill: Int = TRANSPARENT) = IntArray(side * side) { fill }

    private fun IntArray.paint(color: Int, inside: (x: Float, y: Float) -> Boolean): IntArray {
        for (y in 0 until side) for (x in 0 until side) {
            if (inside((x + 0.5f) / side, (y + 0.5f) / side)) this[y * side + x] = color
        }
        return this
    }

    private fun disk(cx: Float, cy: Float, r: Float): (Float, Float) -> Boolean = { x, y -> hypot(x - cx, y - cy) <= r }
    private fun ring(cx: Float, cy: Float, inner: Float, outer: Float): (Float, Float) -> Boolean =
        { x, y -> hypot(x - cx, y - cy).let { d -> d in inner..outer } }
    private fun box(left: Float, top: Float, right: Float, bottom: Float): (Float, Float) -> Boolean =
        { x, y -> x in left..right && y in top..bottom }

    private fun ExtractedGlyph.at(x: Float, y: Float): Float = alpha[(y * height).toInt() * width + (x * width).toInt()]

    @Test
    fun aLightGlyphOnAColouredPlateIsTheGlyph() {
        val background = canvas(GREEN)
        val foreground = canvas().paint(WHITE, disk(0.5f, 0.5f, 0.2f))

        val glyph = extractGlyph(foreground, background, side, side)!!

        assertTrue(glyph.at(0.5f, 0.5f) > 0.9f)
        assertTrue(glyph.at(0.1f, 0.1f) < 0.05f)
        assertTrue(glyph.at(0.5f, 0.8f) < 0.05f)
    }

    @Test
    fun aMulticolourLogoOnWhiteKeepsEveryPart() {
        val background = canvas(WHITE)
        val foreground = canvas()
            .paint(RED, box(0.3f, 0.3f, 0.5f, 0.5f))
            .paint(BLUE, box(0.5f, 0.3f, 0.7f, 0.5f))
            .paint(YELLOW, box(0.3f, 0.5f, 0.5f, 0.7f))
            .paint(GREEN, box(0.5f, 0.5f, 0.7f, 0.7f))

        val glyph = extractGlyph(foreground, background, side, side)!!

        listOf(0.35f to 0.35f, 0.65f to 0.35f, 0.35f to 0.65f, 0.65f to 0.65f).forEach { (x, y) ->
            assertTrue("($x, $y) = ${glyph.at(x, y)}", glyph.at(x, y) > 0.9f)
        }
        assertTrue(glyph.at(0.15f, 0.5f) < 0.05f)
    }

    @Test
    fun colourBordersInsideAMarkBecomeSeams() {
        // Four petals of a logo touch; drawn in one tone they would merge, so a thin gap parts them.
        val glyph = extractGlyph(
            canvas()
                .paint(RED, box(0.3f, 0.3f, 0.5f, 0.5f))
                .paint(BLUE, box(0.5f, 0.3f, 0.7f, 0.5f))
                .paint(YELLOW, box(0.3f, 0.5f, 0.5f, 0.7f))
                .paint(GREEN, box(0.5f, 0.5f, 0.7f, 0.7f)),
            canvas(WHITE),
            side,
            side,
        )!!

        assertTrue("seam ${glyph.at(0.5f, 0.4f)}", glyph.at(0.5f, 0.4f) < 0.2f)
        assertTrue("seam ${glyph.at(0.4f, 0.5f)}", glyph.at(0.4f, 0.5f) < 0.2f)
        assertTrue(glyph.at(0.4f, 0.4f) > 0.9f)
    }

    @Test
    fun aSmoothGradientInsideAMarkHasNoSeams() {
        val foreground = IntArray(side * side) { index ->
            val x = index % side
            val y = index / side
            val inside = hypot((x + 0.5f) / side - 0.5f, (y + 0.5f) / side - 0.5f) <= 0.25f
            if (inside) argb(255, 255, 80 + x * 120 / side, 40) else TRANSPARENT
        }

        val glyph = extractGlyph(foreground, canvas(WHITE), side, side)!!

        for (step in 0..10) {
            val x = 0.3f + step * 0.04f
            assertTrue("($x, 0.5) = ${glyph.at(x, 0.5f)}", glyph.at(x, 0.5f) > 0.9f)
        }
    }

    @Test
    fun aHoleTheColourOfThePlateStaysAHole() {
        // A red rounded button with a white triangle, on white: the triangle must read as cut out.
        val background = canvas(WHITE)
        val foreground = canvas()
            .paint(RED, box(0.25f, 0.32f, 0.75f, 0.68f))
            .paint(WHITE) { x, y -> x in 0.44f..0.58f && abs(y - 0.5f) <= (0.58f - x) * 0.7f }

        val glyph = extractGlyph(foreground, background, side, side)!!

        assertTrue(glyph.at(0.3f, 0.5f) > 0.9f)
        assertTrue(glyph.at(0.47f, 0.5f) < 0.1f)
    }

    @Test
    fun aGlyphOnAGradientPlateIgnoresTheGradient() {
        val background = IntArray(side * side) { index ->
            val x = index % side
            argb(255, 200 + x * 50 / side, 40, 80 + x * 120 / side)
        }
        val foreground = canvas().paint(WHITE, ring(0.5f, 0.5f, 0.14f, 0.22f))

        val glyph = extractGlyph(foreground, background, side, side)!!

        assertTrue(glyph.at(0.5f, 0.32f) > 0.9f)
        assertTrue(glyph.at(0.5f, 0.5f) < 0.05f)
        assertTrue(glyph.at(0.05f, 0.5f) < 0.05f)
        assertTrue(glyph.at(0.95f, 0.5f) < 0.05f)
    }

    @Test
    fun anOpaqueFullBleedForegroundFallsBackToItsOwnEdgeColour() {
        // Everything drawn in the foreground: a teal square with a white mark, over a dark plate.
        val background = canvas(DARK)
        val foreground = canvas(TEAL).paint(WHITE, box(0.4f, 0.4f, 0.6f, 0.6f))

        val glyph = extractGlyph(foreground, background, side, side)!!

        assertTrue(glyph.at(0.5f, 0.5f) > 0.9f)
        assertTrue(glyph.at(0.2f, 0.2f) < 0.05f)
    }

    @Test
    fun aLegacyIconOnItsOwnPlateIsTheMarkOnThePlate() {
        val legacy = canvas()
            .paint(WHITE, disk(0.5f, 0.5f, 0.48f))
            .paint(BLUE, box(0.38f, 0.38f, 0.62f, 0.62f))

        val glyph = extractGlyph(legacy, background = null, side, side)!!

        assertTrue(glyph.at(0.5f, 0.5f) > 0.9f)
        assertTrue(glyph.at(0.5f, 0.15f) < 0.05f)
    }

    @Test
    fun aBareLegacyLogoIsItsSilhouette() {
        val legacy = canvas()
            .paint(ORANGE, disk(0.5f, 0.5f, 0.25f))
            .paint(YELLOW, disk(0.5f, 0.5f, 0.1f))

        val glyph = extractGlyph(legacy, background = null, side, side)!!

        assertTrue(glyph.at(0.5f, 0.5f) > 0.9f)
        assertTrue(glyph.at(0.5f, 0.3f) > 0.9f)
        assertTrue(glyph.at(0.1f, 0.1f) < 0.05f)
    }

    @Test
    fun aSoftShadowIsNotInk() {
        val legacy = canvas()
            .paint(argb(60, 0, 0, 0), disk(0.53f, 0.53f, 0.3f))
            .paint(ORANGE, disk(0.5f, 0.5f, 0.25f))

        val glyph = extractGlyph(legacy, background = null, side, side)!!

        assertTrue(glyph.at(0.5f, 0.5f) > 0.9f)
        assertTrue("shadow ${glyph.at(0.7f, 0.79f)}", glyph.at(0.7f, 0.79f) < 0.05f)
    }

    @Test
    fun aPlainSquareHasNoGlyph() {
        assertNull(extractGlyph(canvas(TEAL), background = canvas(TEAL), side, side))
        assertNull(extractGlyph(canvas(TEAL), background = null, side, side))
    }

    @Test
    fun boundsHugTheInk() {
        val glyph = extractGlyph(canvas().paint(WHITE, box(0.25f, 0.375f, 0.75f, 0.625f)), canvas(GREEN), side, side)!!

        val bounds = glyph.bounds
        assertEquals(24, bounds.left, 1)
        assertEquals(36, bounds.top, 1)
        assertEquals(72, bounds.right, 1)
        assertEquals(60, bounds.bottom, 1)
    }

    @Test
    fun aHeavyBlobIsDrawnSmallerThanALineGlyph() {
        val blob = extractGlyph(canvas().paint(WHITE, disk(0.5f, 0.5f, 0.3f)), canvas(GREEN), side, side)!!
        val line = extractGlyph(canvas().paint(WHITE, ring(0.5f, 0.5f, 0.25f, 0.3f)), canvas(GREEN), side, side)!!

        assertTrue(glyphScaleFor(blob) < glyphScaleFor(line))
    }

    @Test
    fun aGlyphIsAsLargeOnItsPlateAsNothingDrawsOne() {
        val solid = glyphIn(canvas().paint(WHITE, box(0.3f, 0.3f, 0.7f, 0.7f)), side, side)!!
        val line = glyphIn(canvas().paint(WHITE, ring(0.5f, 0.5f, 0.25f, 0.3f)), side, side)!!

        assertEquals(0.36f, glyphScaleFor(solid), 1e-3f)
        assertEquals(0.42f, glyphScaleFor(line), 1e-3f)
    }

    @Test
    fun aFaintShadowIsNotPartOfALayersMark() {
        val mark = canvas().paint(0x20FFFFFF, box(0f, 0f, 1f, 1f)).paint(WHITE, box(0.25f, 0.25f, 0.5f, 0.75f))

        val bounds = glyphIn(mark, side, side)!!.bounds

        assertEquals(GlyphBounds(24, 24, 48, 72), bounds)
    }

    @Test
    fun anEmptyLayerHasNoMark() {
        assertNull(glyphIn(canvas(), side, side))
    }

    private fun assertEquals(expected: Int, actual: Int, tolerance: Int) {
        assertTrue("expected $expected ± $tolerance but was $actual", abs(expected - actual) <= tolerance)
    }

    private companion object {
        const val TRANSPARENT = 0
        val WHITE = argb(255, 255, 255, 255)
        val GREEN = argb(255, 37, 211, 102)
        val RED = argb(255, 234, 51, 35)
        val BLUE = argb(255, 66, 133, 244)
        val YELLOW = argb(255, 251, 188, 5)
        val ORANGE = argb(255, 255, 112, 67)
        val TEAL = argb(255, 0, 128, 128)
        val DARK = argb(255, 20, 20, 20)

        fun argb(a: Int, r: Int, g: Int, b: Int): Int = (a shl 24) or (r shl 16) or (g shl 8) or b
    }
}
