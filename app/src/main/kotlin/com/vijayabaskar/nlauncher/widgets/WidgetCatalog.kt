package com.vijayabaskar.nlauncher.widgets

import kotlin.math.max

/** dp a grid cell adds; a widget n cells across is guaranteed CELL_STEP_DP × n − CELL_GUTTER_DP. */
private const val CELL_STEP_DP = 70
private const val CELL_GUTTER_DP = 30

/** One widget a provider offers, as plain data the picker lists. */
data class WidgetOption(
    /** Flattened component name of the provider. */
    val provider: String,
    val packageName: String,
    /** The profile it belongs to; the personal profile has the lowest serial. */
    val userSerial: Long,
    val label: String,
    val appLabel: String,
    val minWidthDp: Int,
    val minHeightDp: Int,
    /** The size the provider names in cells, when it names one (Android 12+). */
    val targetColumns: Int? = null,
    val targetRows: Int? = null,
)

/** One app's widgets in one profile. */
data class WidgetGroup(val packageName: String, val userSerial: Long, val appLabel: String, val options: List<WidgetOption>)

/** A widget's size on a home-screen grid, which is how pickers name sizes. */
data class WidgetCells(val columns: Int, val rows: Int)

/** Apps by name, ignoring case; an app's work profile after its personal one; widgets by label within each. */
fun groupWidgetOptions(options: List<WidgetOption>): List<WidgetGroup> =
    options
        .groupBy { option -> option.packageName to option.userSerial }
        .map { (key, appOptions) ->
            WidgetGroup(
                packageName = key.first,
                userSerial = key.second,
                appLabel = appOptions.first().appLabel,
                options = appOptions.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { option -> option.label }),
            )
        }
        .sortedWith(
            compareBy<WidgetGroup, String>(String.CASE_INSENSITIVE_ORDER) { group -> group.appLabel }
                .thenBy { group -> group.packageName }
                .thenBy { group -> group.userSerial },
        )

/** The cells a widget takes: the provider's own target when it names one, else the fewest that fit its minimum. */
fun cellsFor(minWidthDp: Int, minHeightDp: Int, targetColumns: Int? = null, targetRows: Int? = null): WidgetCells =
    WidgetCells(
        columns = targetColumns?.takeIf { columns -> columns > 0 } ?: cellsForDp(minWidthDp),
        rows = targetRows?.takeIf { rows -> rows > 0 } ?: cellsForDp(minHeightDp),
    )

private fun cellsForDp(sizeDp: Int): Int {
    val cells = (sizeDp + CELL_GUTTER_DP + CELL_STEP_DP - 1) / CELL_STEP_DP
    return max(1, cells)
}
