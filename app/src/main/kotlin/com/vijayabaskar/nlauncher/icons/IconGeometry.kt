package com.vijayabaskar.nlauncher.icons

import com.vijayabaskar.nlauncher.settings.IconShape
import kotlin.math.sqrt

private const val PERCENT = 100f
private const val CIRCLE_CORNER_FRACTION = 0.5f

/**
 * An adaptive icon's layers are 108dp with the middle 72dp visible, so each layer reaches a quarter
 * of the icon's size past every edge.
 */
internal const val ADAPTIVE_LAYER_OVERHANG = 0.25f

/** An adaptive layer's side as a multiple of the visible icon's. */
internal const val ADAPTIVE_LAYER_SIDE = 1f + 2 * ADAPTIVE_LAYER_OVERHANG

/**
 * Side of the largest centred square that fits inside [shape], as a fraction of the icon's side. A
 * legacy icon drawn in that square keeps its corners whatever the plate's shape.
 */
internal fun inscribedSquareFraction(shape: IconShape): Float = when (shape) {
    IconShape.System, IconShape.Square -> 1f
    IconShape.Circle -> roundedSquareInscribedFraction(CIRCLE_CORNER_FRACTION)
    IconShape.Squircle -> roundedSquareInscribedFraction(SQUIRCLE_CORNER_PERCENT / PERCENT)
    IconShape.RoundedSquare -> roundedSquareInscribedFraction(ROUNDED_SQUARE_CORNER_PERCENT / PERCENT)
}

/**
 * A square of side 1 with corners of radius [cornerFraction]: the inscribed square's corner touches
 * the corner arc on its diagonal, so its half side is `(0.5 - r) + r / sqrt(2)`.
 */
private fun roundedSquareInscribedFraction(cornerFraction: Float): Float =
    1f - cornerFraction * (2f - sqrt(2f))

/** An icon pack image is never decoded to more pixels than this (16 MB at four bytes a pixel). */
internal const val MAX_DECODED_PIXELS = 4_000_000L

/**
 * The `inSampleSize` for a [width] by [height] image drawn at [targetPx]: the largest power of two
 * that keeps both sides at or above [targetPx], raised further while the result is over
 * [MAX_DECODED_PIXELS] so a hostile, enormous image cannot exhaust memory.
 */
internal fun sampleSizeFor(width: Int, height: Int, targetPx: Int): Int {
    val minSide = targetPx.coerceAtLeast(1)
    var sample = 1
    while (width / (sample * 2) >= minSide && height / (sample * 2) >= minSide) sample *= 2
    while ((width.toLong() / sample) * (height.toLong() / sample) > MAX_DECODED_PIXELS) sample *= 2
    return sample
}
