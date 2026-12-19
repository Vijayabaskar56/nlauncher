package com.vijayabaskar.nlauncher.widgets

import com.vijayabaskar.nlauncher.settings.PlacedWidget

/*
 * The diagnostics behind the NLauncherWidgets log, as plain Kotlin so they run in JVM tests. They
 * name widgets by id and cells only: never a provider, a label or anything a widget shows.
 */

/** One change to the stored widget list between two writes. */
sealed interface WidgetChange {
    val appWidgetId: Int

    data class Added(override val appWidgetId: Int, val at: String) : WidgetChange
    data class Removed(override val appWidgetId: Int, val from: String) : WidgetChange
    data class Moved(override val appWidgetId: Int, val from: String, val to: String) : WidgetChange
}

/** What changed from [before] to [after], keyed by widget id. */
fun widgetChanges(before: List<PlacedWidget>, after: List<PlacedWidget>): List<WidgetChange> {
    val beforeById = before.associateBy { widget -> widget.appWidgetId }
    val afterById = after.associateBy { widget -> widget.appWidgetId }
    return buildList {
        for ((id, widget) in beforeById) {
            val now = afterById[id]
            when {
                now == null -> add(WidgetChange.Removed(id, widget.cells()))
                now.cells() != widget.cells() -> add(WidgetChange.Moved(id, widget.cells(), now.cells()))
            }
        }
        for ((id, widget) in afterById) {
            if (id !in beforeById) add(WidgetChange.Added(id, widget.cells()))
        }
    }
}

/** One log line for [changes], or null when nothing changed. */
fun describeWidgetChanges(changes: List<WidgetChange>, total: Int): String? {
    if (changes.isEmpty()) return null
    val parts = changes.joinToString(separator = "; ") { change ->
        when (change) {
            is WidgetChange.Added -> "added ${change.appWidgetId} at ${change.at}"
            is WidgetChange.Removed -> "removed ${change.appWidgetId} from ${change.from}"
            is WidgetChange.Moved -> "moved ${change.appWidgetId} ${change.from} -> ${change.to}"
        }
    }
    return "write: $parts; now $total"
}

/** Page, cell and span, such as "p0 (0,3) 4x1". */
fun PlacedWidget.cells(): String = "p$page ($x,$y) ${spanX}x$spanY"

/** Every widget as [cells] by id, for a log line that shows the whole list. */
fun List<PlacedWidget>.describeCells(): String =
    if (isEmpty()) "none" else joinToString(separator = ", ") { widget -> "${widget.appWidgetId} ${widget.cells()}" }

/** Ids in [before] that [after] no longer holds. */
fun removedIds(before: List<PlacedWidget>, after: List<PlacedWidget>): Set<Int> =
    before.mapTo(mutableSetOf()) { widget -> widget.appWidgetId } - after.mapTo(mutableSetOf()) { widget -> widget.appWidgetId }
