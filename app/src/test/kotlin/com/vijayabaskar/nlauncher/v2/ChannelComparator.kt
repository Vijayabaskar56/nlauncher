package com.vijayabaskar.nlauncher.v2

import com.dropbox.differ.Color
import com.dropbox.differ.Image
import com.dropbox.differ.ImageComparator
import com.dropbox.differ.Mask
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Counts a pixel as changed when any one channel is more than [tolerance] of 255 away. Differ's own
 * `SimpleImageComparator` limits the combined distance, which lets a single channel move much further.
 */
class ChannelComparator(tolerance: Int) : ImageComparator {
    /** Half a step above the tolerance, so float rounding never decides a pixel. */
    private val limit = (tolerance + 0.5f) / 255f

    override fun compare(left: Image, right: Image, diff: Mask?): ImageComparator.ComparisonResult {
        val width = max(left.width, right.width)
        val height = max(left.height, right.height)
        val sharedWidth = min(left.width, right.width)
        val sharedHeight = min(left.height, right.height)
        var changed = 0
        for (x in 0 until width) {
            for (y in 0 until height) {
                val difference = if (x < sharedWidth && y < sharedHeight) {
                    largestDifference(left.getPixel(x, y), right.getPixel(x, y))
                } else {
                    1f
                }
                if (difference > limit) changed++
                diff?.setValue(x, y, difference)
            }
        }
        return ImageComparator.ComparisonResult(changed, width * height, width, height)
    }

    private fun largestDifference(a: Color, b: Color): Float =
        maxOf(abs(a.r - b.r), abs(a.g - b.g), abs(a.b - b.b), abs(a.a - b.a))
}
