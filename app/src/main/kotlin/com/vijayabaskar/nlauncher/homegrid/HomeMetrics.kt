package com.vijayabaskar.nlauncher.homegrid

import com.vijayabaskar.nlauncher.settings.HomeLayout
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.theme.HomeMetrics
import kotlin.math.min
import kotlin.math.round

/** The smallest icon the grid draws, even in a cell too short to keep the full inset. */
private const val MIN_ICON_DP = 32f

/** Space kept inside a cell around the icon, split across the cell's slack. */
private const val ICON_INSET_DP = 8f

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

    /** How wide [tile]'s icon is: a large folder's plate is the widest square its cells leave above its label. */
    fun iconSizeOf(tile: HomeTile): Float =
        if (tile.isLargeFolder) min(widgetWidth(tile.spanX), widgetHeight(tile.spanY) - labelBlock) else iconSize
}

/**
 * The cell math of the home grid, in dp. The grid spans the page minus [HomeMetrics.padH] at
 * each side; rows and columns are separated by [HomeMetrics.gap]. An icon scales from
 * [HomeMetrics.baseIcon] and shrinks to fit its cell, with its label block below it.
 */
internal fun measureHomeMetrics(
    pageWidth: Float,
    pageAreaHeight: Float,
    columns: Int,
    rows: Int,
    iconScalePercent: Int,
    showLabels: Boolean,
    labelLineHeight: Float,
): HomeCellMetrics {
    val padH = HomeMetrics.padH.value
    val gap = HomeMetrics.gap.value
    val labelGap = HomeMetrics.labelGap.value
    val baseIcon = HomeMetrics.baseIcon.value
    val dockVerticalPadding = HomeMetrics.dockVerticalPadding.value

    val safeColumns = columns.coerceAtLeast(1)
    val safeRows = rows.coerceAtLeast(1)
    val cellWidth = ((pageWidth - padH * 2 - (safeColumns - 1) * gap) / safeColumns).coerceAtLeast(0f)
    val cellHeight = ((pageAreaHeight - (safeRows - 1) * gap) / safeRows).coerceAtLeast(0f)
    val labelBlock = if (showLabels) labelGap + labelLineHeight else 0f
    val maxIcon = min(cellWidth, cellHeight - labelBlock) - ICON_INSET_DP
    // A cell on a very small screen can compute a max below the floor; the floor wins so the
    // icon stays drawable and the label clips rather than the icon vanishing.
    val iconSize = round(baseIcon * iconScalePercent / 100f).coerceIn(MIN_ICON_DP, maxOf(MIN_ICON_DP, maxIcon))
    val dockHeight = iconSize + labelBlock + dockVerticalPadding * 2

    return HomeCellMetrics(
        cellWidth = cellWidth,
        cellHeight = cellHeight,
        iconSize = iconSize,
        labelBlock = labelBlock,
        dockHeight = dockHeight,
        gap = gap,
    )
}

/** A page's cells, and the dock's height, which keeps room for labels whether or not the pages show them. */
internal data class HomeFrameMetrics(val cells: HomeCellMetrics, val dockHeight: Float)

/**
 * Home's whole frame in dp, for the [width] x [height] between the system bars. The dock is as tall
 * as the icons make it and the icons are as large as the rows the dock leaves allow, so the two are
 * worked out in turn until they agree.
 */
internal fun measureHomeFrame(width: Float, height: Float, layout: HomeLayout, labelLineHeight: Float): HomeFrameMetrics {
    val aroundPageAndDock = HomeMetrics.topBand + HomeMetrics.indicatorBand + HomeMetrics.bottomBand + HomeMetrics.searchButton
    fun cellsBeside(dockHeight: Float) = measureHomeMetrics(
        pageWidth = width,
        pageAreaHeight = (height - aroundPageAndDock.value - dockHeight).coerceAtLeast(0f),
        columns = layout.columns,
        rows = layout.rows,
        iconScalePercent = layout.iconScalePercent,
        showLabels = layout.showLabels,
        labelLineHeight = labelLineHeight,
    )
    var cells = cellsBeside(dockHeight = 0f)
    var dockHeight = 0f
    repeat(3) {
        dockHeight = cells.iconSize + HomeMetrics.labelGap.value + labelLineHeight + HomeMetrics.dockVerticalPadding.value * 2f
        cells = cellsBeside(dockHeight)
    }
    return HomeFrameMetrics(cells, dockHeight)
}
