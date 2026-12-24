package com.vijayabaskar.nlauncher.settings

import com.vijayabaskar.nlauncher.commands.CustomIntentAction
import com.vijayabaskar.nlauncher.commands.QuickActionKind

// The edits the Quick actions page makes to the quick-action list, the apps to search in, the
// user's custom actions and their web engines.
// Plain Kotlin, so the list rules run in JVM unit tests.

/**
 * [kind] moved [by] places in the quick-action order (negative moves it up). The whole order is
 * stored from then on, so it no longer follows the default. A move past either end changes nothing.
 * Kinds in [hidden] are not on the page, so they keep their place and do not count as places.
 */
fun LauncherSettings.withQuickActionMoved(kind: QuickActionKind, by: Int, hidden: Set<QuickActionKind> = emptySet()): LauncherSettings {
    val all = effectiveQuickActions()
    val moved = all.filterNot { entry -> entry.kind in hidden }.movedBy(by) { entry -> entry.kind == kind }.iterator()
    return copy(quickActions = all.map { entry -> if (entry.kind in hidden) entry else moved.next() })
}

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

/** [packageName] added last to the apps a query searches in; an app already there stays where it is. */
fun LauncherSettings.withSearchAppAdded(packageName: String): LauncherSettings =
    if (packageName in searchInApps) this else copy(searchInApps = searchInApps + packageName)

fun LauncherSettings.withoutSearchApp(packageName: String): LauncherSettings = copy(searchInApps = searchInApps - packageName)

/** The app [packageName] moved [by] places (negative moves it up); a move past either end changes nothing. */
fun LauncherSettings.withSearchAppMoved(packageName: String, by: Int): LauncherSettings =
    copy(searchInApps = searchInApps.movedBy(by) { name -> name == packageName })

/** [action] saved: in place of the custom action with its id, or added last when it is new. */
fun LauncherSettings.withCustomActionSaved(action: CustomIntentAction): LauncherSettings {
    val known = customIntentActions.any { existing -> existing.id == action.id }
    return copy(
        customIntentActions = if (known) customIntentActions.map { existing -> if (existing.id == action.id) action else existing } else customIntentActions + action,
    )
}

fun LauncherSettings.withoutCustomAction(id: String): LauncherSettings =
    copy(customIntentActions = customIntentActions.filterNot { action -> action.id == id })

/** The custom action with [id] moved [by] places (negative moves it up); a move past either end changes nothing. */
fun LauncherSettings.withCustomActionMoved(id: String, by: Int): LauncherSettings =
    copy(customIntentActions = customIntentActions.movedBy(by) { action -> action.id == id })

private fun <T> List<T>.movedBy(by: Int, isMoved: (T) -> Boolean): List<T> {
    val from = indexOfFirst(isMoved)
    val to = from + by
    if (from < 0 || to !in indices) return this
    return toMutableList().apply { add(to, removeAt(from)) }
}
