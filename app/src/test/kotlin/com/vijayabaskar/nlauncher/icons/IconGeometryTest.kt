package com.vijayabaskar.nlauncher.icons

import com.vijayabaskar.nlauncher.settings.IconShape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt

private const val TOLERANCE = 1e-4f

class IconGeometryTest {
    @Test
    fun aSquareInACircleHasTheCircleAsItsDiagonal() {
        assertEquals(1f / sqrt(2f), inscribedSquareFraction(IconShape.Circle), TOLERANCE)
    }

    @Test
    fun aSquarePlateNeedsNoInset() {
        assertEquals(1f, inscribedSquareFraction(IconShape.Square), TOLERANCE)
    }

    @Test
    fun roundedShapesFitBetweenTheCircleAndTheSquare() {
        val circle = inscribedSquareFraction(IconShape.Circle)
        val squircle = inscribedSquareFraction(IconShape.Squircle)
        val rounded = inscribedSquareFraction(IconShape.RoundedSquare)

        // Corners of radius 32% and 22% of the side.
        assertEquals(1f - 0.32f * (2f - sqrt(2f)), squircle, TOLERANCE)
        assertEquals(1f - 0.22f * (2f - sqrt(2f)), rounded, TOLERANCE)
        assertTrue(circle < squircle && squircle < rounded && rounded < 1f)
    }

    /** The longer side of the mark once placed, as a share of the visible icon. */
    private fun GlyphPlacement.shownSize(glyph: ExtractedGlyph): Float =
        side * maxOf(glyph.bounds.width, glyph.bounds.height) / glyph.width * ADAPTIVE_LAYER_SIDE

    private fun mark(left: Int, top: Int, right: Int, bottom: Int): ExtractedGlyph {
        val pixels = IntArray(100 * 100) { i -> if (i % 100 in left until right && i / 100 in top until bottom) -1 else 0 }
        return glyphIn(pixels, 100, 100)!!
    }

    @Test
    fun marksOfAnySizeEndUpTheSame() {
        val small = mark(40, 40, 60, 60)
        val large = mark(20, 20, 80, 80)
        val wide = mark(20, 45, 80, 55)

        for (glyph in listOf(small, large, wide)) {
            assertEquals(glyphScaleFor(glyph), placeGlyph(glyph, shippedSide = 1f).shownSize(glyph), TOLERANCE)
        }
    }

    @Test
    fun aMarkDrawnOffCentreIsCentred() {
        val glyph = mark(50, 30, 80, 50)

        val placed = placeGlyph(glyph, shippedSide = 1f)

        assertEquals(0.5f, placed.left + placed.side * 0.65f, TOLERANCE)
        assertEquals(0.5f, placed.top + placed.side * 0.4f, TOLERANCE)
    }

    @Test
    fun aBareGlyphAndTheSameOneInALayerLookAlike() {
        val bare = mark(10, 10, 90, 90)
        val inLayer = mark(32, 32, 68, 68)

        assertEquals(
            placeGlyph(bare, shippedSide = 0.44f).shownSize(bare),
            placeGlyph(inLayer, shippedSide = 1f).shownSize(inLayer),
            TOLERANCE,
        )
    }

    @Test
    fun aSpeckGrowsOnlyTwofold() {
        assertEquals(2f, placeGlyph(mark(49, 49, 51, 51), shippedSide = 1f).side, TOLERANCE)
        assertEquals(0.88f, placeGlyph(mark(49, 49, 51, 51), shippedSide = 0.44f).side, TOLERANCE)
    }

    @Test
    fun aLayerThatCoversTheIconStaysAsItCame() {
        assertEquals(GlyphPlacement(1f, 0f, 0f), placeGlyph(mark(0, 0, 100, 100), shippedSide = 1f))
        assertEquals(GlyphPlacement(1f, 0f, 0f), placeGlyph(mark(10, 10, 90, 90), shippedSide = 1f))
    }

    @Test
    fun decodesLargeImagesNoSmallerThanTheTarget() {
        assertEquals(1, sampleSizeFor(192, 192, 144))
        assertEquals(1, sampleSizeFor(100, 100, 144))
        assertEquals(16, sampleSizeFor(4096, 4096, 144))
        assertEquals(512, sampleSizeFor(100_000, 100_000, 144))
    }

    @Test
    fun capsThePixelsOfAnExtremeImage() {
        val sample = sampleSizeFor(1_000_000, 50, 144)

        assertTrue((1_000_000L / sample) * (50L / sample) <= MAX_DECODED_PIXELS)
    }
}
