package com.vijayabaskar.nlauncher.ui.settings

import com.vijayabaskar.nlauncher.homegrid.HomeGrid
import com.vijayabaskar.nlauncher.homegrid.HomeResult
import com.vijayabaskar.nlauncher.settings.HomeSettings

/**
 * One dimension of the Home grid the user picked. The other dimension is read from the stored
 * settings when the change is written, so two quick picks never overwrite each other.
 */
internal sealed interface GridChange {
    data class Columns(val count: Int) : GridChange
    data class Rows(val count: Int) : GridChange
}

/** [current] with [change] applied, [current] itself when nothing changes, or null when the new grid has no room. */
internal fun applyGridChange(current: HomeSettings, change: GridChange): HomeSettings? {
    val columns = (change as? GridChange.Columns)?.count ?: current.layout.columns
    val rows = (change as? GridChange.Rows)?.count ?: current.layout.rows
    if (columns == current.layout.columns && rows == current.layout.rows) return current
    return when (val result = HomeGrid.withGrid(current, columns, rows)) {
        is HomeResult.Placed -> result.home
        is HomeResult.AlreadyThere -> current
        HomeResult.NoRoom -> null
    }
}
