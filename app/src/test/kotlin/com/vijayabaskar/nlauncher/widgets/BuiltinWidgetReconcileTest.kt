package com.vijayabaskar.nlauncher.widgets

import com.vijayabaskar.nlauncher.settings.BuiltinWidgetKind
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class BuiltinWidgetReconcileTest {
    private val weather = PlacedWidget(appWidgetId = -1, provider = PlacedWidget.builtinProvider(BuiltinWidgetKind.Weather))
    private val newerKind = PlacedWidget(appWidgetId = -2, provider = PlacedWidget.BUILTIN_PROVIDER_PREFIX + "aquarium")
    private val clock = PlacedWidget(appWidgetId = 1, provider = "clock/.Widget")

    @Test
    fun builtInWidgetsAreNeverDroppedOrRebound() {
        val plan = reconcileWidgets(
            stored = listOf(weather, newerKind, clock),
            host = HostWidgets(hostIds = setOf(1), boundProviders = mapOf(1 to clock.provider), installedProviders = setOf(clock.provider)),
            pendingIds = emptySet(),
        )

        assertEquals(WidgetReconciliation(), plan)
        assertFalse(plan.changesList)
    }

    @Test
    fun aLostAppWidgetBesideABuiltInOneIsStillHandled() {
        val plan = reconcileWidgets(
            stored = listOf(weather, clock),
            host = HostWidgets(hostIds = emptySet(), boundProviders = emptyMap(), installedProviders = emptySet()),
            pendingIds = emptySet(),
        )

        assertEquals(setOf(1), plan.toDrop)
        assertEquals(listOf(weather), listOf(weather, clock).applyingReconciliation(emptyMap(), plan.toDrop))
    }
}
