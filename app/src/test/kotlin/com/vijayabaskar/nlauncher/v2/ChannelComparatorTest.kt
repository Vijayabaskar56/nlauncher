package com.vijayabaskar.nlauncher.v2

import com.dropbox.differ.Color
import com.dropbox.differ.Image
import org.junit.Assert.assertEquals
import org.junit.Test

class ChannelComparatorTest {
    private val comparator = ChannelComparator(tolerance = 6)

    @Test
    fun everyChannelMayMoveByTheTolerance() {
        for (value in 0..249) {
            assertEquals("from $value", 0, changed(solid(value, value, value), solid(value + 6, value + 6, value + 6)))
        }
    }

    @Test
    fun oneChannelPastTheToleranceIsAChange() {
        for (value in 0..248) {
            assertEquals("red from $value", 1, changed(solid(value, 0, 0), solid(value + 7, 0, 0)))
            assertEquals("green from $value", 1, changed(solid(0, value, 0), solid(0, value + 7, 0)))
            assertEquals("blue from $value", 1, changed(solid(0, 0, value), solid(0, 0, value + 7)))
            assertEquals("alpha from $value", 1, changed(solid(0, 0, 0, value), solid(0, 0, 0, value + 7)))
        }
    }

    @Test
    fun pixelsOnlyOneImageHasAreChanges() {
        val result = comparator.compare(solid(9, 9, 9, width = 2, height = 3), solid(9, 9, 9, width = 3, height = 2), null)
        assertEquals(9, result.pixelCount)
        assertEquals(5, result.pixelDifferences)
    }

    private fun changed(left: Image, right: Image) = comparator.compare(left, right, null).pixelDifferences

    private fun solid(r: Int, g: Int, b: Int, a: Int = 255, width: Int = 1, height: Int = 1) = object : Image {
        override val width = width
        override val height = height
        override fun getPixel(x: Int, y: Int) = Color(r / 255f, g / 255f, b / 255f, a / 255f)
    }
}
