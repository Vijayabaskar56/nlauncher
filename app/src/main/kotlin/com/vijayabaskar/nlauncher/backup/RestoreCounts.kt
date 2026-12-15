package com.vijayabaskar.nlauncher.backup

import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.widgets.ReconcileOutcome

/** Splits the imported widgets into those now on Home and what was lost, and why. */
fun restoredCounts(imported: List<PlacedWidget>, outcome: ReconcileOutcome): BackupMessage.Restored {
    val importedIds = imported.mapTo(HashSet()) { widget -> widget.appWidgetId }
    val dropped = outcome.dropped.intersect(importedIds)
    val refused = outcome.refused.intersect(dropped)
    return BackupMessage.Restored(
        widgetsBack = imported.size - dropped.size,
        widgetsNotInstalled = dropped.size - refused.size,
        widgetsToAddAgain = refused.size,
    )
}
