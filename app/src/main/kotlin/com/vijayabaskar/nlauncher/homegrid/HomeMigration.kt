package com.vijayabaskar.nlauncher.homegrid

import com.vijayabaskar.nlauncher.settings.HomeLayout
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.settings.TileKind

/** Approximate height of one home cell row, used to lay legacy heightDp widgets out once. */
internal const val LEGACY_ROW_DP = 110

private const val LEGACY_ROW_GAP_DP = 8

/** Rows a legacy widget height asks for, never less than one or more than the grid's rows. */
internal fun legacyRows(heightDp: Int, rows: Int): Int {
    val step = LEGACY_ROW_DP + LEGACY_ROW_GAP_DP
    val rowCount = (heightDp + LEGACY_ROW_GAP_DP + step - 1) / step
    return rowCount.coerceIn(1, rows.coerceAtLeast(1))
}

/** The legacy heightDp written back when a widget is resized to [spanY] rows. */
internal fun syncedHeightDp(spanY: Int): Int {
    val rows = spanY.coerceAtLeast(1)
    return (rows * LEGACY_ROW_DP + (rows - 1) * LEGACY_ROW_GAP_DP)
        .coerceIn(PlacedWidget.MIN_HEIGHT_DP, PlacedWidget.MAX_HEIGHT_DP)
}

/**
 * The dock seeded once from search's favourites: the first [columns] distinct, non-blank ids.
 * Null when there is nothing to seed, so a home with no favourites keeps tiles == null and does
 * not need an empty list written.
 */
internal fun seededDock(favoriteApps: List<String>, columns: Int): List<HomeTile>? {
    val apps = favoriteApps
        .asSequence()
        .filter { appId -> appId.isNotBlank() }
        .distinct()
        .take(columns)
        .toList()
    if (apps.isEmpty()) return null
    return apps.mapIndexed { index, appId ->
        HomeTile(
            kind = TileKind.App,
            page = HomeTile.DOCK_PAGE,
            x = index,
            y = 0,
            appId = appId,
        )
    }
}

/** Keeps layout fields inside the ranges the screens and cell math are built for. */
internal fun HomeLayout.clamped(): HomeLayout = copy(
    columns = columns.coerceIn(HomeLayout.MIN_COLUMNS, HomeLayout.MAX_COLUMNS),
    rows = rows.coerceIn(HomeLayout.MIN_ROWS, HomeLayout.MAX_ROWS),
    iconScalePercent = (iconScalePercent.coerceIn(HomeLayout.MIN_ICON_SCALE, HomeLayout.MAX_ICON_SCALE) +
        HomeLayout.ICON_SCALE_STEP / 2) / HomeLayout.ICON_SCALE_STEP * HomeLayout.ICON_SCALE_STEP,
)
