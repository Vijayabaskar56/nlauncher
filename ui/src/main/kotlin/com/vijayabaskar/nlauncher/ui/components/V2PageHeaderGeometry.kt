package com.vijayabaskar.nlauncher.ui.components

import kotlin.math.abs

/**
 * Where a page's header is at each scroll offset, in pixels. Every number comes from the one measured
 * title box ([titleHeight]): at rest the title sits on that box, moves up with the scroll one for one
 * until it reaches the bar ([travel]), and stays pinned there; the header itself rests once the box,
 * [backGap] and [handover] have scrolled under the bar ([collapsedAt]).
 */
internal data class V2PageHeaderGeometry(
    val titleHeight: Int,
    val backGap: Int,
    val barHalf: Int,
    val handover: Int,
) {
    /** The vertical distance from the title's rest box to the bar's title line. */
    val travel: Float get() = backGap + barHalf + titleHeight / 2f

    /** The offset at which the header has collapsed: the content below it rests under the bar. */
    val collapsedAt: Int get() = backGap + titleHeight + handover

    /** How far the title has morphed into the bar title with the page scrolled by [scrolled], 0 to 1. */
    fun titleProgressAt(scrolled: Float): Float = when {
        scrolled <= 0f -> 0f
        scrolled >= travel -> 1f
        else -> (scrolled / travel).coerceIn(0f, 1f)
    }

    /** The title's scale at [progress]: 1 at the top, [barScale] beside the bar. */
    fun titleScaleAt(progress: Float, barScale: Float): Float = 1f - (1f - barScale) * progress

    /** How far the title is shifted from its rest place at [progress], falling to zero in the bar. */
    fun titleShiftAt(progress: Float, restShift: Float): Float = restShift * (1f - progress)

    /** Where a page about to stop at [landing] should stop instead: the nearer end of the header, or null if it can stop there. */
    fun restFor(landing: Float): Int? = when {
        titleHeight <= 0 || landing <= 0f || landing >= collapsedAt -> null
        landing < collapsedAt / 2f -> 0
        else -> collapsedAt
    }

    /**
     * Whether a fling of [distance] carries on slowing down as it was and only lands a little off, or
     * is so short that it should settle on a spring instead.
     */
    fun isLongFling(distance: Float): Boolean = abs(distance) > collapsedAt
}
