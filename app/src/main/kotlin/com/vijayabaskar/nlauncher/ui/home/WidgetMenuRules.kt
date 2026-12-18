package com.vijayabaskar.nlauncher.ui.home

/** Where a widget's long-press menu goes, in dp from the Home surface's top-left. */
data class WidgetMenuPlacement(val x: Float, val y: Float)

/**
 * Places a widget's long-press menu beside the widget instead of over it: above the widget when
 * there is room, else below it, with the menu's leading edge aligned to the widget's left edge
 * and clamped inside [margin] from the screen's sides.
 */
fun widgetMenuPlacement(
    widgetLeft: Float,
    widgetTop: Float,
    widgetWidth: Float,
    widgetHeight: Float,
    menuWidth: Float,
    menuHeight: Float,
    screenWidth: Float,
    screenHeight: Float,
    gap: Float,
    margin: Float,
): WidgetMenuPlacement {
    val maxX = maxOf(margin, screenWidth - margin - menuWidth)
    val x = widgetLeft.coerceIn(margin, maxX)
    val above = widgetTop - gap - menuHeight
    val below = widgetTop + widgetHeight + gap
    val y = when {
        above >= margin -> above
        below + menuHeight <= screenHeight - margin -> below
        else -> (screenHeight - margin - menuHeight).coerceAtLeast(margin)
    }
    return WidgetMenuPlacement(x = x, y = y)
}
