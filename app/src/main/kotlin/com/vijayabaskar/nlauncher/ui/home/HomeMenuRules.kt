package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.ui.geometry.Offset

/**
 * Where the Home menu's top-left goes, and the point it grows from as fractions of its size
 * ([pivotX], [pivotY]), in the same pixels as [homeMenuPlacement]'s inputs.
 */
internal data class HomeMenuPlacement(val x: Float, val y: Float, val pivotX: Float, val pivotY: Float)

/**
 * Centres the Home menu across the screen, [gap] above the [press] that opened it so the finger
 * hides none of it, or [gap] below where there is no room above, and always [margin] inside the
 * bounds. It grows from the side the press is on. With no [press] (an accessibility action) it is
 * centred both ways and grows from its centre.
 */
internal fun homeMenuPlacement(
    press: Offset?,
    menuWidth: Float,
    menuHeight: Float,
    boundsWidth: Float,
    boundsHeight: Float,
    gap: Float,
    margin: Float,
): HomeMenuPlacement {
    val x = ((boundsWidth - menuWidth) / 2f).coerceAtLeast(0f)
    if (press == null) {
        return HomeMenuPlacement(
            x = x,
            y = ((boundsHeight - menuHeight) / 2f).coerceAtLeast(0f),
            pivotX = 0.5f,
            pivotY = 0.5f,
        )
    }
    val above = press.y - gap - menuHeight
    val below = press.y + gap
    val maxY = maxOf(margin, boundsHeight - margin - menuHeight)
    val y = if (above < margin && below <= maxY) below else above.coerceIn(margin, maxY)
    return HomeMenuPlacement(
        x = x,
        y = y,
        pivotX = pivotFraction(press.x - x, menuWidth),
        pivotY = pivotFraction(press.y - y, menuHeight),
    )
}

private fun pivotFraction(offset: Float, extent: Float): Float =
    if (extent <= 0f) 0f else (offset / extent).coerceIn(0f, 1f)
