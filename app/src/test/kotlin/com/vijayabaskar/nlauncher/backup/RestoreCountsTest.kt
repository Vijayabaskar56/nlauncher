package com.vijayabaskar.nlauncher.backup

import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.widgets.ReconcileOutcome
import org.junit.Assert.assertEquals
import org.junit.Test

class RestoreCountsTest {
    private val clock = PlacedWidget(appWidgetId = 1, provider = "clock/.Widget")
    private val notes = PlacedWidget(appWidgetId = 2, provider = "notes/.Widget")
    private val radio = PlacedWidget(appWidgetId = 3, provider = "radio/.Widget")

    @Test
    fun `kept and rebound widgets all count as back`() {
        val counts = restoredCounts(
            imported = listOf(clock, notes),
            outcome = ReconcileOutcome(rebound = mapOf(1 to 11), dropped = emptySet()),
        )
        assertEquals(BackupMessage.Restored(widgetsBack = 2, widgetsNotInstalled = 0, widgetsToAddAgain = 0), counts)
    }

    @Test
    fun `a dropped widget not in refused counts as not installed`() {
        val counts = restoredCounts(
            imported = listOf(clock, notes, radio),
            outcome = ReconcileOutcome(rebound = emptyMap(), dropped = setOf(2)),
        )
        assertEquals(BackupMessage.Restored(widgetsBack = 2, widgetsNotInstalled = 1, widgetsToAddAgain = 0), counts)
    }

    @Test
    fun `a refused widget counts as add again, not as not installed`() {
        val counts = restoredCounts(
            imported = listOf(clock, notes, radio),
            outcome = ReconcileOutcome(rebound = emptyMap(), dropped = setOf(2, 3), refused = setOf(3)),
        )
        assertEquals(BackupMessage.Restored(widgetsBack = 1, widgetsNotInstalled = 1, widgetsToAddAgain = 1), counts)
    }

    @Test
    fun `an empty import counts zero everywhere`() {
        val counts = restoredCounts(imported = emptyList(), outcome = ReconcileOutcome(emptyMap(), emptySet()))
        assertEquals(BackupMessage.Restored(widgetsBack = 0, widgetsNotInstalled = 0, widgetsToAddAgain = 0), counts)
    }
}
