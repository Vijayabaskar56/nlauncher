package com.vijayabaskar.nlauncher.ui.components

import kotlin.math.max
import kotlin.math.min

/** A rectangle in whole pixels: the overflow button's bounds in the overlay's coordinate space. */
internal data class PixelRect(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
)

/** Where an overflow menu's top-left goes, in the overlay's pixel space. */
internal data class MenuPlacement(val x: Int, val y: Int)

/**
 * Anchors an overflow menu to its button: the menu's trailing edge lines up with the button's,
 * it opens above the button when there is room, else below it, and it stays [margin] inside the
 * bounds. With [alignLeft] the left edges line up instead. Positions are whole pixels.
 */
internal fun overflowMenuPlacement(
    anchor: PixelRect,
    menuWidth: Int,
    menuHeight: Int,
    boundsWidth: Int,
    boundsHeight: Int,
    gap: Int,
    margin: Int,
    alignLeft: Boolean = false,
): MenuPlacement {
    val maxX = max(margin, boundsWidth - margin - menuWidth)
    val x = (if (alignLeft) anchor.left else anchor.right - menuWidth).coerceIn(margin, maxX)
    val above = anchor.top - gap - menuHeight
    val below = anchor.bottom + gap
    val y = when {
        above >= margin -> above
        below + menuHeight <= boundsHeight - margin -> below
        else -> min(below, max(margin, boundsHeight - margin - menuHeight))
    }
    return MenuPlacement(x = x, y = y)
}
