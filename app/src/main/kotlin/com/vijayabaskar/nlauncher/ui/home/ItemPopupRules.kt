package com.vijayabaskar.nlauncher.ui.home

/**
 * Where an item's popup goes, in the same pixels as [ItemPopupPlacement]'s inputs: right above
 * the item when it fits, else right below, else over the item's top inside the screen. It is
 * centred on the item and kept [margin] inside the screen's sides; [ItemPopupPlacement.pointerX]
 * is the item's centre measured from the popup's left edge.
 */
internal data class ItemPopupPlacement(val x: Float, val y: Float, val above: Boolean, val pointerX: Float)

internal fun itemPopupPlacement(
    item: PxRect,
    popupWidth: Float,
    popupHeight: Float,
    screenWidth: Float,
    screenHeight: Float,
    gap: Float,
    margin: Float,
): ItemPopupPlacement {
    val maxX = maxOf(margin, screenWidth - margin - popupWidth)
    val x = (item.centerX - popupWidth / 2f).coerceIn(margin, maxX)
    val aboveY = item.top - gap - popupHeight
    val belowY = item.bottom + gap
    val maxY = maxOf(margin, screenHeight - margin - popupHeight)
    val (y, above) = when {
        aboveY >= margin -> aboveY to true
        belowY <= maxY -> belowY to false
        else -> (item.top + gap).coerceIn(margin, maxY) to false
    }
    return ItemPopupPlacement(x = x, y = y, above = above, pointerX = item.centerX - x)
}
