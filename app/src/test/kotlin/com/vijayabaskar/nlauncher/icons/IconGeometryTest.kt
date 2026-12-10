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
