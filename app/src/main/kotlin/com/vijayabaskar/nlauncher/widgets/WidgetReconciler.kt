package com.vijayabaskar.nlauncher.widgets

import com.vijayabaskar.nlauncher.settings.PlacedWidget

/** What the system says about the launcher's widgets, as plain data. */
data class HostWidgets(
    /** Every id the system holds for the launcher's host. */
    val hostIds: Set<Int>,
    /** The provider each bound id shows, as a flattened component name. */
    val boundProviders: Map<Int, String>,
    /** Every widget provider installed in any profile, as flattened component names. */
    val installedProviders: Set<String>,
)

/** How to bring the system and the stored list back in line. */
data class WidgetReconciliation(
    /** Ids to free with the system: unknown to the list, or replaced by a rebind. */
    val idsToDelete: Set<Int> = emptySet(),
    /** Stored widgets to bind again under a new id, by their provider. */
    val toRebind: List<PlacedWidget> = emptyList(),
    /** Stored ids whose provider is gone. */
    val toDrop: Set<Int> = emptySet(),
) {
    val changesList: Boolean get() = toRebind.isNotEmpty() || toDrop.isNotEmpty()
}

/**
 * Compares the stored widgets with the system's. A stored widget whose id still shows its
 * provider is kept. One whose id was lost (a restore, or the system reset the host) is bound again
 * by provider while that provider is installed, and dropped once it is not. Host ids the list does
 * not hold are freed, except [pendingIds], which an add in progress owns.
 */
fun reconcileWidgets(stored: List<PlacedWidget>, host: HostWidgets, pendingIds: Set<Int>): WidgetReconciliation {
    // The launcher draws built-in widgets itself; the system holds no id for them, so they are never lost.
    val hosted = stored.filterNot { widget -> widget.isBuiltin }
    val kept = hosted.filter { widget -> host.boundProviders[widget.appWidgetId] == widget.provider }
    val lost = hosted - kept.toSet()
    val (toRebind, toDrop) = lost.partition { widget -> widget.provider in host.installedProviders }
    val keptIds = kept.map { widget -> widget.appWidgetId }.toSet()
    return WidgetReconciliation(
        idsToDelete = host.hostIds - keptIds - pendingIds,
        toRebind = toRebind,
        toDrop = toDrop.map { widget -> widget.appWidgetId }.toSet(),
    )
}

/**
 * The outcome applied to the list as it is now, which may have changed while widgets were being
 * bound: [rebound] maps old ids to new ones in place, [dropped] ids leave, and the rest stay.
 */
fun List<PlacedWidget>.applyingReconciliation(rebound: Map<Int, Int>, dropped: Set<Int>): List<PlacedWidget> =
    filterNot { widget -> widget.appWidgetId in dropped }
        .map { widget -> rebound[widget.appWidgetId]?.let { newId -> widget.copy(appWidgetId = newId) } ?: widget }
