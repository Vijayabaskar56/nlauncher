package com.vijayabaskar.nlauncher.ui.components

import kotlin.math.abs

/**
 * Where a page's header is at each scroll offset, in pixels. The big title takes the first
 * [titleHeight] of scrolling to pass under the bar; only then does the small one fade in, over the
 * next [handover]. So the two are never on screen together.
 */
internal data class V2PageHeaderGeometry(val titleHeight: Int, val handover: Int) {
    /** The offset at which the small title is whole. */
    val collapsedAt: Int get() = titleHeight + handover

    /** How much of the bar's small title and hairline shows with the page scrolled by [scrolled], 0 to 1. */
    fun barTitleAt(scrolled: Float): Float = when {
        scrolled <= titleHeight -> 0f
        scrolled >= collapsedAt -> 1f
        else -> (scrolled - titleHeight) / handover
    }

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
