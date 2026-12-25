package com.vijayabaskar.nlauncher.homegrid

import com.vijayabaskar.nlauncher.settings.BuiltinWidgetKind
import com.vijayabaskar.nlauncher.widgets.WidgetCells

/**
 * The cells a built-in widget kind may take. [min] fits the smallest page (3 columns, and page 0
 * of a 4-row grid with the media card on its second row), so every kind can always be placed somewhere.
 */
data class BuiltinWidgetSpec(
    val kind: BuiltinWidgetKind,
    val min: WidgetCells,
    val default: WidgetCells,
    val max: WidgetCells,
) {
    /** The columns this kind may span on a grid [columns] wide. */
    fun columnRange(columns: Int): IntRange = spanRange(min.columns, max.columns, columns)

    /** The rows this kind may span on a grid [rows] tall. */
    fun rowRange(rows: Int): IntRange = spanRange(min.rows, max.rows, rows)
}

/** The grid always wins: a kind's minimum larger than the grid gives way to the grid. */
private fun spanRange(min: Int, max: Int, grid: Int): IntRange {
    val upper = minOf(max, grid).coerceAtLeast(1)
    return min.coerceIn(1, upper)..upper
}

object BuiltinWidgetSpecs {
    private val specs: Map<BuiltinWidgetKind, BuiltinWidgetSpec> = listOf(
        // As wide as any grid, which clamps it: the clock runs across the page unless it is narrowed.
        BuiltinWidgetSpec(BuiltinWidgetKind.Clock, min = WidgetCells(2, 1), default = WidgetCells(6, 1), max = WidgetCells(6, 2)),
        BuiltinWidgetSpec(BuiltinWidgetKind.Music, min = WidgetCells(2, 1), default = WidgetCells(4, 2), max = WidgetCells(6, 3)),
        BuiltinWidgetSpec(BuiltinWidgetKind.Calendar, min = WidgetCells(2, 2), default = WidgetCells(4, 2), max = WidgetCells(6, 5)),
        BuiltinWidgetSpec(BuiltinWidgetKind.Favorites, min = WidgetCells(2, 1), default = WidgetCells(4, 1), max = WidgetCells(6, 4)),
        BuiltinWidgetSpec(BuiltinWidgetKind.Weather, min = WidgetCells(2, 1), default = WidgetCells(2, 2), max = WidgetCells(6, 4)),
        // A page to write on: by default as wide as most grids, and three rows of it.
        BuiltinWidgetSpec(BuiltinWidgetKind.Notes, min = WidgetCells(2, 2), default = WidgetCells(4, 3), max = WidgetCells(6, 5)),
    ).associateBy(BuiltinWidgetSpec::kind)

    /** The kinds the widget picker lists, in its order. */
    val offered: List<BuiltinWidgetKind> = listOf(
        BuiltinWidgetKind.Clock,
        BuiltinWidgetKind.Music,
        BuiltinWidgetKind.Calendar,
        BuiltinWidgetKind.Favorites,
        BuiltinWidgetKind.Weather,
        BuiltinWidgetKind.Notes,
    )

    fun of(kind: BuiltinWidgetKind): BuiltinWidgetSpec = specs.getValue(kind)
}
