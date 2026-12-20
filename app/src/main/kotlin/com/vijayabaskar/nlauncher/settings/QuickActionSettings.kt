package com.vijayabaskar.nlauncher.settings

import com.vijayabaskar.nlauncher.commands.QuickActionKind

// The edits the Quick actions page makes to the quick-action list and the user's web engines.
// Plain Kotlin, so the list rules run in JVM unit tests.

/**
 * [kind] moved [by] places in the quick-action order (negative moves it up). The whole order is
 * stored from then on, so it no longer follows the default. A move past either end changes nothing.
 */
fun LauncherSettings.withQuickActionMoved(kind: QuickActionKind, by: Int): LauncherSettings =
    copy(quickActions = effectiveQuickActions().movedBy(by) { entry -> entry.kind == kind })

/** [kind] switched on or off, keeping its place. */
fun LauncherSettings.withQuickActionEnabled(kind: QuickActionKind, enabled: Boolean): LauncherSettings =
    copy(quickActions = effectiveQuickActions().map { entry -> if (entry.kind == kind) entry.copy(enabled = enabled) else entry })

/** [engine] saved: in place of the engine with its id, or added last when it is new. */
fun LauncherSettings.withWebEngineSaved(engine: WebEngine): LauncherSettings {
    val known = webEngines.any { existing -> existing.id == engine.id }
    return copy(webEngines = if (known) webEngines.map { existing -> if (existing.id == engine.id) engine else existing } else webEngines + engine)
}

fun LauncherSettings.withoutWebEngine(id: String): LauncherSettings = copy(webEngines = webEngines.filterNot { engine -> engine.id == id })

/** The engine with [id] moved [by] places (negative moves it up); a move past either end changes nothing. */
fun LauncherSettings.withWebEngineMoved(id: String, by: Int): LauncherSettings =
    copy(webEngines = webEngines.movedBy(by) { engine -> engine.id == id })

private fun <T> List<T>.movedBy(by: Int, isMoved: (T) -> Boolean): List<T> {
    val from = indexOfFirst(isMoved)
    val to = from + by
    if (from < 0 || to !in indices) return this
    return toMutableList().apply { add(to, removeAt(from)) }
}
