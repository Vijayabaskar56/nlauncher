package com.vijayabaskar.nlauncher.widgets

import com.vijayabaskar.nlauncher.settings.PlacedWidget

/** What the system says about the launcher's widgets, as plain data. */
data class HostWidgets(
    /** Every id the system holds for the launcher's host. */
    val hostIds: Set<Int>,
    /** The provider each id shows, for the ids whose info could be read. */
    val boundProviders: Map<Int, String>,
    /**
     * Every widget provider installed in any profile, as flattened component names; null when a
     * profile could not be listed, so no stored widget can be judged uninstalled this time.
     */
    val installedProviders: Set<String>?,
)

/** How to bring the system and the stored list back in line. */
data class WidgetReconciliation(
    /** Host ids no stored widget names and no add in progress owns: free them now. */
    val idsToDelete: Set<Int> = emptySet(),
    /** Stored widgets to bind again under a new id, by their provider. */
    val toRebind: List<PlacedWidget> = emptyList(),
    /** Stored ids whose provider is gone. */
    val toDrop: Set<Int> = emptySet(),
    /** Stored ids left as they are: the system could not say what they show right now. */
    val deferred: Set<Int> = emptySet(),
    /**
     * Rebinds whose stored id the host still holds, unbound or unreadable. A failed rebind keeps
     * these as they are rather than dropping a widget the system may still be restoring.
     */
    val keepOnFailedRebind: Set<Int> = emptySet(),
) {
    val changesList: Boolean get() = toRebind.isNotEmpty() || toDrop.isNotEmpty()
}

/**
 * Compares the stored widgets with the system's. A stored widget whose id still shows its
 * provider is kept. One the system cannot describe right now is left alone: unreadable is not
 * gone. This assumes an uninstall deletes the provider's ids from the host, as AppWidgetService
 * does, so an id the host still holds is never judged uninstalled; were that wrong, such a widget
 * would stay as a placeholder rather than be lost. A lost widget (a restore, or the system reset the host) is bound again by
 * provider while that provider is installed, and dropped once it is known not to be. Host ids
 * the list does not hold are freed, except [pendingIds], which an add or an Undo owns. A stored
 * id is never freed here: [settleRebinds] frees it once its replacement is bound or it is dropped.
 */
fun reconcileWidgets(stored: List<PlacedWidget>, host: HostWidgets, pendingIds: Set<Int>): WidgetReconciliation {
    val installed = host.installedProviders
    val toRebind = mutableListOf<PlacedWidget>()
    val toDrop = mutableSetOf<Int>()
    val deferred = mutableSetOf<Int>()
    val keepOnFailedRebind = mutableSetOf<Int>()
    // The launcher draws built-in widgets itself; the system holds no id for them, so they are never lost.
    for (widget in stored.filterNot { widget -> widget.isBuiltin }) {
        val id = widget.appWidgetId
        val bound = host.boundProviders[id]
        if (bound == widget.provider) continue
        val heldUnbound = id in host.hostIds && bound == null
        when {
            installed == null -> deferred += id
            widget.provider in installed -> {
                toRebind += widget
                if (heldUnbound) keepOnFailedRebind += id
            }
            heldUnbound -> deferred += id
            else -> toDrop += id
        }
    }
    val storedIds = stored.map { widget -> widget.appWidgetId }.toSet()
    return WidgetReconciliation(
        idsToDelete = host.hostIds - storedIds - pendingIds,
        toRebind = toRebind,
        toDrop = toDrop,
        deferred = deferred,
        keepOnFailedRebind = keepOnFailedRebind,
    )
}

/** What a reconcile did once its rebinds ran. */
data class RebindSettlement(
    /** Old id to new id, for the rebinds that bound. */
    val rebound: Map<Int, Int>,
    /** Stored ids that leave the list. */
    val dropped: Set<Int>,
    /** Rebinds that failed and were dropped, a subset of [dropped]. */
    val refused: Set<Int>,
    /** Host ids to free: replaced or dropped ids the host still holds. */
    val idsToFree: Set<Int>,
)

/**
 * Settles [plan] once each rebind ran: [newIds] maps a stored id to the id it bound under, or to
 * null when allocating or binding failed. A stored id is freed only after its replacement bound,
 * or when it is dropped.
 */
fun settleRebinds(plan: WidgetReconciliation, hostIds: Set<Int>, newIds: Map<Int, Int?>): RebindSettlement {
    val rebound = mutableMapOf<Int, Int>()
    val dropped = plan.toDrop.toMutableSet()
    val refused = mutableSetOf<Int>()
    for (widget in plan.toRebind) {
        val id = widget.appWidgetId
        val newId = newIds[id]
        when {
            newId != null -> rebound[id] = newId
            id in plan.keepOnFailedRebind -> Unit
            else -> {
                dropped += id
                refused += id
            }
        }
    }
    val idsToFree = (rebound.keys + dropped).filterTo(mutableSetOf()) { id -> id in hostIds }
    return RebindSettlement(rebound = rebound, dropped = dropped, refused = refused, idsToFree = idsToFree)
}

/**
 * The outcome applied to the list as it is now, which may have changed while widgets were being
 * bound: [rebound] maps old ids to new ones in place, [dropped] ids leave, and the rest stay.
 */
fun List<PlacedWidget>.applyingReconciliation(rebound: Map<Int, Int>, dropped: Set<Int>): List<PlacedWidget> =
    filterNot { widget -> widget.appWidgetId in dropped }
        .map { widget -> rebound[widget.appWidgetId]?.let { newId -> widget.copy(appWidgetId = newId) } ?: widget }
