package com.vijayabaskar.nlauncher.ui.components

import kotlin.math.abs

/**
 * Where a page's header is at each scroll offset, in pixels. The title stays whole at rest and
 * morphs into the small title beside the bar over [collapsedAt]: its scale and offset follow the
 * scroll one for one, then stay pinned.
 */
internal data class V2PageHeaderGeometry(val titleHeight: Int, val handover: Int) {
    /** The offset at which the title has settled beside the bar. */
    val collapsedAt: Int get() = titleHeight + handover

    /** How far the title has morphed into the bar title with the page scrolled by [scrolled], 0 to 1. */
    fun titleProgressAt(scrolled: Float): Float = when {
        scrolled <= 0f -> 0f
        scrolled >= collapsedAt -> 1f
        else -> (scrolled / collapsedAt).coerceIn(0f, 1f)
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
