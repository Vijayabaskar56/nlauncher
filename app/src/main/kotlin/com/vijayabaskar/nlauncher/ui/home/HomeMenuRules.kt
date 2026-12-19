package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.ui.geometry.Offset

/**
 * Where the Home menu's top-left goes, and the point it grows from as fractions of its size
 * ([pivotX], [pivotY]), in the same pixels as [homeMenuPlacement]'s inputs.
 */
internal data class HomeMenuPlacement(val x: Float, val y: Float, val pivotX: Float, val pivotY: Float)

/**
 * Anchors the Home menu at the press that opened it, like a context menu: it opens down and to
 * the right of [press], flips left or up where that side has no room, and always stays [margin]
 * inside the bounds. It grows from the press point. With no [press] (an accessibility action) it
 * is centred and grows from its centre.
 */
internal fun homeMenuPlacement(
    press: Offset?,
    menuWidth: Float,
    menuHeight: Float,
    boundsWidth: Float,
    boundsHeight: Float,
    margin: Float,
): HomeMenuPlacement {
    if (press == null) {
        return HomeMenuPlacement(
            x = ((boundsWidth - menuWidth) / 2f).coerceAtLeast(0f),
            y = ((boundsHeight - menuHeight) / 2f).coerceAtLeast(0f),
            pivotX = 0.5f,
            pivotY = 0.5f,
        )
    }
    val maxX = maxOf(margin, boundsWidth - margin - menuWidth)
    val maxY = maxOf(margin, boundsHeight - margin - menuHeight)
    val opensLeft = press.x + menuWidth > boundsWidth - margin && press.x - menuWidth >= margin
    val opensUp = press.y + menuHeight > boundsHeight - margin && press.y - menuHeight >= margin
    val x = (if (opensLeft) press.x - menuWidth else press.x).coerceIn(margin, maxX)
    val y = (if (opensUp) press.y - menuHeight else press.y).coerceIn(margin, maxY)
    return HomeMenuPlacement(
        x = x,
        y = y,
        pivotX = pivotFraction(press.x - x, menuWidth),
        pivotY = pivotFraction(press.y - y, menuHeight),
    )
}

private fun pivotFraction(offset: Float, extent: Float): Float =
    if (extent <= 0f) 0f else (offset / extent).coerceIn(0f, 1f)
