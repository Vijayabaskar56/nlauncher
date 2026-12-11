package com.vijayabaskar.nlauncher.widgets

import com.vijayabaskar.nlauncher.settings.PlacedWidget

/** Where a widget moves in the home list. */
enum class MoveDirection { Up, Down }

/** [widget] placed last. An id already placed is kept as it is, since an id names one view. */
fun List<PlacedWidget>.adding(widget: PlacedWidget): List<PlacedWidget> =
    if (any { placed -> placed.appWidgetId == widget.appWidgetId }) this else this + widget

/** The widget swapped with its neighbour in [direction]; at either end, or not placed, nothing changes. */
fun List<PlacedWidget>.moving(appWidgetId: Int, direction: MoveDirection): List<PlacedWidget> {
    val index = indexOfFirst { widget -> widget.appWidgetId == appWidgetId }
    if (index < 0) return this
    val target = when (direction) {
        MoveDirection.Up -> index - 1
        MoveDirection.Down -> index + 1
    }
    if (target !in indices) return this
    return toMutableList().apply {
        this[index] = this@moving[target]
        this[target] = this@moving[index]
    }
}

/** The widget at [heightDp], kept within the height limits. */
fun List<PlacedWidget>.resizing(appWidgetId: Int, heightDp: Int): List<PlacedWidget> {
    val height = heightDp.coerceIn(PlacedWidget.MIN_HEIGHT_DP, PlacedWidget.MAX_HEIGHT_DP)
    return map { widget -> if (widget.appWidgetId == appWidgetId) widget.copy(heightDp = height) else widget }
}

fun List<PlacedWidget>.removing(appWidgetId: Int): List<PlacedWidget> =
    filterNot { widget -> widget.appWidgetId == appWidgetId }

/** A new widget starts as tall as its provider's minimum, within the height limits. */
fun initialHeightDp(minHeightDp: Int): Int = minHeightDp.coerceIn(PlacedWidget.MIN_HEIGHT_DP, PlacedWidget.MAX_HEIGHT_DP)
