package com.vijayabaskar.nlauncher.widgets

import com.vijayabaskar.nlauncher.settings.PlacedWidget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetReconcilerTest {
    private val clock = PlacedWidget(appWidgetId = 1, provider = "clock/.Widget", heightDp = 120)
    private val notes = PlacedWidget(appWidgetId = 2, provider = "notes/.Widget", heightDp = 200)

    private fun reconcile(
        stored: List<PlacedWidget>,
        hostIds: Set<Int>,
        boundProviders: Map<Int, String> = emptyMap(),
        installedProviders: Set<String>? = emptySet(),
        pendingIds: Set<Int> = emptySet(),
    ) = reconcileWidgets(
        stored = stored,
        host = HostWidgets(hostIds = hostIds, boundProviders = boundProviders, installedProviders = installedProviders),
        pendingIds = pendingIds,
    )

    @Test
    fun `widgets the host and the list agree on are kept, and nothing is deleted`() {
        val plan = reconcile(
            stored = listOf(clock, notes),
            hostIds = setOf(1, 2),
            boundProviders = mapOf(1 to clock.provider, 2 to notes.provider),
            installedProviders = setOf(clock.provider, notes.provider),
        )
        assertEquals(WidgetReconciliation(), plan)
        assertEquals(false, plan.changesList)
    }

    @Test
    fun `host ids the list does not hold are deleted, as after the launcher's data was cleared`() {
        val plan = reconcile(stored = emptyList(), hostIds = setOf(7, 8))
        assertEquals(setOf(7, 8), plan.idsToDelete)
    }

    @Test
    fun `an id being added right now is left alone`() {
        val plan = reconcile(stored = emptyList(), hostIds = setOf(7, 8), pendingIds = setOf(8))
        assertEquals(setOf(7), plan.idsToDelete)
    }

    @Test
    fun `a widget whose id the system forgot is bound again by its provider`() {
        val plan = reconcile(
            stored = listOf(clock, notes),
            hostIds = setOf(2),
            boundProviders = mapOf(2 to notes.provider),
            installedProviders = setOf(clock.provider, notes.provider),
        )
        assertEquals(listOf(clock), plan.toRebind)
        assertEquals(emptySet<Int>(), plan.idsToDelete)
    }

    @Test
    fun `a widget whose provider was uninstalled is dropped`() {
        // Uninstalling a provider deletes its widget ids from the host, so the stored id is gone.
        val plan = reconcile(
            stored = listOf(clock, notes),
            hostIds = setOf(2),
            boundProviders = mapOf(2 to notes.provider),
            installedProviders = setOf(notes.provider),
        )
        assertEquals(setOf(1), plan.toDrop)
        assertEquals(emptySet<Int>(), plan.idsToDelete)
        assertEquals(true, plan.changesList)
    }

    @Test
    fun `a stored id the host still holds but cannot describe is kept, never dropped or freed`() {
        // getAppWidgetInfo returned null or threw for id 1, and its provider was not listed.
        val plan = reconcile(
            stored = listOf(clock, notes),
            hostIds = setOf(1, 2),
            boundProviders = mapOf(2 to notes.provider),
            installedProviders = setOf(notes.provider),
        )
        assertEquals(emptySet<Int>(), plan.toDrop)
        assertEquals(emptySet<Int>(), plan.idsToDelete)
        assertEquals(emptyList<PlacedWidget>(), plan.toRebind)
        assertEquals(setOf(1), plan.deferred)
        assertEquals(false, plan.changesList)
    }

    @Test
    fun `providers that could not be listed drop nothing`() {
        val plan = reconcile(stored = listOf(clock, notes), hostIds = emptySet(), installedProviders = null)
        assertEquals(emptySet<Int>(), plan.toDrop)
        assertEquals(emptyList<PlacedWidget>(), plan.toRebind)
        assertEquals(setOf(1, 2), plan.deferred)
        assertEquals(false, plan.changesList)
    }

    @Test
    fun `a stored id is never freed before its replacement binds`() {
        val stored = listOf(clock, notes)
        val host = HostWidgets(
            hostIds = setOf(1, 2),
            boundProviders = mapOf(1 to notes.provider, 2 to notes.provider),
            installedProviders = setOf(clock.provider, notes.provider),
        )
        val plan = reconcileWidgets(stored, host, pendingIds = emptySet())
        assertEquals(emptySet<Int>(), plan.idsToDelete)
        assertEquals(listOf(clock), plan.toRebind)

        val bound = settleRebinds(plan, host.hostIds, newIds = mapOf(1 to 11))
        assertEquals(mapOf(1 to 11), bound.rebound)
        assertEquals(setOf(1), bound.idsToFree)

        val failed = settleRebinds(plan, host.hostIds, newIds = mapOf(1 to null))
        assertEquals(setOf(1), failed.dropped)
        assertEquals(setOf(1), failed.refused)
        assertEquals(setOf(1), failed.idsToFree)
    }

    @Test
    fun `a failed rebind of an id the host still holds keeps the widget`() {
        val plan = reconcile(stored = listOf(clock), hostIds = setOf(1), installedProviders = setOf(clock.provider))
        val settled = settleRebinds(plan, hostIds = setOf(1), newIds = mapOf(1 to null))
        assertEquals(emptySet<Int>(), settled.dropped)
        assertEquals(emptySet<Int>(), settled.idsToFree)
    }

    @Test
    fun `a failed rebind of an id the host lost drops the widget, as the bind prompt is not shown at start`() {
        val plan = reconcile(stored = listOf(clock), hostIds = emptySet(), installedProviders = setOf(clock.provider))
        val settled = settleRebinds(plan, hostIds = emptySet(), newIds = mapOf(1 to null))
        assertEquals(setOf(1), settled.dropped)
        assertEquals(setOf(1), settled.refused)
        assertEquals(emptySet<Int>(), settled.idsToFree)
    }

    @Test
    fun `a dropped id the host still holds is freed with the drop`() {
        val plan = reconcile(
            stored = listOf(clock),
            hostIds = setOf(1),
            boundProviders = mapOf(1 to notes.provider),
            installedProviders = setOf(notes.provider),
        )
        assertEquals(setOf(1), plan.toDrop)
        assertEquals(emptySet<Int>(), plan.idsToDelete)
        assertEquals(setOf(1), settleRebinds(plan, setOf(1), emptyMap()).idsToFree)
    }

    @Test
    fun `an id now bound to another provider is freed and the stored provider bound again`() {
        val plan = reconcile(
            stored = listOf(clock),
            hostIds = setOf(1),
            boundProviders = mapOf(1 to notes.provider),
            installedProviders = setOf(clock.provider, notes.provider),
        )
        assertEquals(listOf(clock), plan.toRebind)
        assertEquals(emptySet<Int>(), plan.idsToDelete)
        assertEquals(setOf(1), settleRebinds(plan, setOf(1), mapOf(1 to 11)).idsToFree)
    }

    @Test
    fun `an id the host holds but left unbound is rebound when its provider is installed`() {
        val plan = reconcile(stored = listOf(clock), hostIds = setOf(1), installedProviders = setOf(clock.provider))
        assertEquals(listOf(clock), plan.toRebind)
        assertEquals(emptySet<Int>(), plan.idsToDelete)
        assertEquals(setOf(1), settleRebinds(plan, setOf(1), mapOf(1 to 11)).idsToFree)
    }

    @Test
    fun `applying swaps rebound ids in place and drops the rest, keeping order and height`() {
        val third = PlacedWidget(appWidgetId = 3, provider = "third/.Widget")
        val current = listOf(clock, notes, third)
        val updated = current.applyingReconciliation(rebound = mapOf(1 to 11), dropped = setOf(2))
        assertEquals(listOf(clock.copy(appWidgetId = 11), third), updated)
    }

    @Test
    fun `applying leaves widgets added since the plan was made`() {
        val added = PlacedWidget(appWidgetId = 5, provider = "new/.Widget")
        val updated = listOf(clock, added).applyingReconciliation(rebound = emptyMap(), dropped = setOf(1))
        assertEquals(listOf(added), updated)
    }

    @Test
    fun `a foreign list on the same phone keeps ids bound to the same provider`() {
        val plan = reconcile(
            stored = listOf(clock, notes),
            hostIds = setOf(1, 2),
            boundProviders = mapOf(1 to clock.provider, 2 to notes.provider),
            installedProviders = setOf(clock.provider, notes.provider),
        )
        assertEquals(emptyList<PlacedWidget>(), plan.toRebind)
        assertEquals(emptySet<Int>(), plan.toDrop)
        assertEquals(emptySet<Int>(), plan.idsToDelete)
    }

    @Test
    fun `a foreign id colliding with a live id of another provider is rebound and the live id freed`() {
        val plan = reconcile(
            stored = listOf(clock),
            hostIds = setOf(1, 4),
            boundProviders = mapOf(1 to notes.provider, 4 to notes.provider),
            installedProviders = setOf(clock.provider, notes.provider),
        )
        assertEquals(listOf(clock), plan.toRebind)
        assertEquals(emptySet<Int>(), plan.toDrop)
        assertEquals(setOf(4), plan.idsToDelete)
        assertEquals(setOf(1), settleRebinds(plan, setOf(1, 4), mapOf(1 to 11)).idsToFree)
    }

    @Test
    fun `current widgets absent from the import have their ids freed`() {
        val plan = reconcile(
            stored = listOf(clock),
            hostIds = setOf(1, 2),
            boundProviders = mapOf(1 to clock.provider, 2 to notes.provider),
            installedProviders = setOf(clock.provider, notes.provider),
        )
        assertEquals(emptyList<PlacedWidget>(), plan.toRebind)
        assertEquals(emptySet<Int>(), plan.toDrop)
        assertEquals(setOf(2), plan.idsToDelete)
    }

    @Test
    fun `pending ids are spared while stale ids are freed`() {
        val plan = reconcile(
            stored = listOf(clock),
            hostIds = setOf(1, 2, 3),
            boundProviders = mapOf(1 to clock.provider),
            installedProviders = setOf(clock.provider),
            pendingIds = setOf(3),
        )
        assertEquals(setOf(2), plan.idsToDelete)
    }

    @Test
    fun `applying maps by original id when a new id equals another widget's stale id`() {
        val third = PlacedWidget(appWidgetId = 3, provider = "third/.Widget")
        val updated = listOf(clock, notes, third).applyingReconciliation(
            rebound = mapOf(1 to 2),
            dropped = setOf(2),
        )
        assertEquals(listOf(clock.copy(appWidgetId = 2), third), updated)
    }

    @Test
    fun `applying reconciliation keeps the stored page, position and spans`() {
        val placed = PlacedWidget(
            appWidgetId = 1,
            provider = "clock/.Widget",
            heightDp = 228,
            page = 2,
            x = 3,
            y = 4,
            spanX = 2,
            spanY = 2,
        )

        val rebound = listOf(placed).applyingReconciliation(rebound = mapOf(1 to 11), dropped = emptySet())
        assertEquals(listOf(placed.copy(appWidgetId = 11)), rebound)

        val dropped = listOf(placed).applyingReconciliation(rebound = emptyMap(), dropped = setOf(1))
        assertEquals(emptyList<PlacedWidget>(), dropped)
    }

    @Test
    fun `reconciling after the rebound ids were applied makes no further changes`() {
        val first = reconcile(
            stored = listOf(clock),
            hostIds = emptySet(),
            installedProviders = setOf(clock.provider),
        )
        assertEquals(listOf(clock), first.toRebind)

        val rebound = clock.copy(appWidgetId = 11)
        val second = reconcile(
            stored = listOf(rebound),
            hostIds = setOf(11),
            boundProviders = mapOf(11 to clock.provider),
            installedProviders = setOf(clock.provider),
        )
        assertTrue(second.changesList.not())
        assertEquals(emptyList<PlacedWidget>(), second.toRebind)
        assertEquals(emptySet<Int>(), second.toDrop)
    }

    @Test
    fun `applying one outcome twice can merge two widgets, so only the reconcile itself writes it`() {
        val second = PlacedWidget(appWidgetId = 2, provider = "a/.W")
        val third = PlacedWidget(appWidgetId = 3, provider = "b/.W")
        val outcome = mapOf(2 to 1, 3 to 2)
        val once = listOf(second, third).applyingReconciliation(outcome, emptySet())
        assertEquals(listOf(1, 2), once.map { widget -> widget.appWidgetId })
        val twice = once.applyingReconciliation(outcome, emptySet())
        assertEquals(listOf(1, 1), twice.map { widget -> widget.appWidgetId })
    }
}
