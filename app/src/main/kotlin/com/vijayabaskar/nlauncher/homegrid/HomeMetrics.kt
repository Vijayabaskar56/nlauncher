package com.vijayabaskar.nlauncher.homegrid

/** Cell geometry in dp for one page: the result of [measureHomeMetrics]. */
data class HomeCellMetrics(
    val cellWidth: Float,
    val cellHeight: Float,
    val iconSize: Float,
    val labelBlock: Float,
    val dockHeight: Float,
    val gap: Float,
) {
    fun widgetWidth(spanX: Int): Float = spanX * cellWidth + (spanX - 1) * gap

    fun widgetHeight(spanY: Int): Float = spanY * cellHeight + (spanY - 1) * gap
}

/**
 * The cell math of the home grid, in dp. F0 stub: returns zeros; WP-C implements and tests it.
 */
internal fun measureHomeMetrics(
    pageWidth: Float,
    pageAreaHeight: Float,
    columns: Int,
    rows: Int,
    iconScalePercent: Int,
    showLabels: Boolean,
    labelLineHeight: Float,
): HomeCellMetrics = HomeCellMetrics(0f, 0f, 0f, 0f, 0f, 0f)
