package com.vijayabaskar.nlauncher.widgets

import com.vijayabaskar.nlauncher.settings.PlacedWidget
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetIdHoldsTest {
    private val clock = PlacedWidget(appWidgetId = 1, provider = "clock/.Widget")

    @Test
    fun `a reconcile while an add's write is still landing leaves the new id alone`() {
        // The adder cleared its pending id before the placing write landed; the hold still covers it.
        val holds = WidgetIdHolds()
        holds.hold(5)
        val plan = reconcileWidgets(
            stored = listOf(clock),
            host = HostWidgets(hostIds = setOf(1, 5), boundProviders = mapOf(1 to clock.provider, 5 to "new/.W"), installedProviders = setOf(clock.provider)),
            pendingIds = holds.snapshot(),
        )
        assertEquals(emptySet<Int>(), plan.idsToDelete)
    }

    @Test
    fun `a reconcile during the Undo window leaves the removed widget's id alone`() {
        val holds = WidgetIdHolds()
        holds.hold(clock.appWidgetId)
        val plan = reconcileWidgets(
            stored = emptyList(),
            host = HostWidgets(hostIds = setOf(1), boundProviders = mapOf(1 to clock.provider), installedProviders = setOf(clock.provider)),
            pendingIds = holds.snapshot(),
        )
        assertEquals(emptySet<Int>(), plan.idsToDelete)

        holds.release(clock.appWidgetId)
        assertEquals(emptySet<Int>(), holds.snapshot())
    }
}
