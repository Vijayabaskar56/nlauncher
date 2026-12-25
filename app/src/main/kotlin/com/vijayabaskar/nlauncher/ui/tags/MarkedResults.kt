package com.vijayabaskar.nlauncher.ui.tags

import com.vijayabaskar.nlauncher.apps.AppShortcut
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.search.ResultKey
import com.vijayabaskar.nlauncher.search.ResultKind
import com.vijayabaskar.nlauncher.settings.SavedResult
import com.vijayabaskar.nlauncher.settingsearch.SettingDestination
import com.vijayabaskar.nlauncher.ui.AppResult
import com.vijayabaskar.nlauncher.ui.LauncherResult
import com.vijayabaskar.nlauncher.ui.ProviderResult
import com.vijayabaskar.nlauncher.ui.SettingResult
import com.vijayabaskar.nlauncher.ui.ShortcutResult
import com.vijayabaskar.nlauncher.ui.named

/**
 * One marked result as the tag manager lists it: the row when it can be drawn, else a placeholder
 * from [title], so it can still be untagged or unstarred. [title] is null when nothing was saved,
 * such as a contact named only by a number; the placeholder then names its kind.
 */
data class MarkedEntry(
    val key: ResultKey,
    val title: String?,
    val result: LauncherResult?,
)

/**
 * Turns the keys favourites, tags and hiding store back into rows. Apps, shortcuts and settings are
 * looked up here, so a renamed app shows its new name and an uninstalled one drops out. Contacts,
 * events and files come from [live], which their providers fill while they are on and have access.
 * Articles and sites are rebuilt from their key. Anything else has only its saved name.
 */
class MarkedResults(
    apps: List<InstalledApp>,
    shortcuts: List<AppShortcut>,
    settingPages: List<SettingDestination>,
    private val saved: Map<String, SavedResult>,
    /** Provider rows by `ResultKey.serialized`, as their providers read them now. */
    private val live: Map<String, ProviderResult> = emptyMap(),
    /** The user's own names, by `ResultKey.serialized`. */
    private val names: Map<String, String> = emptyMap(),
) {
    private val appsById = apps.associateBy(InstalledApp::id)
    private val appsByPackage = apps.groupBy { app -> app.component.packageName to app.userSerial }
    private val shortcutsById = shortcuts.associateBy(AppShortcut::id)
    private val settingsById = settingPages.associateBy(SettingDestination::id)

    /** The row [serializedKey] names, or null when it is gone, hidden from [apps], or cannot be read now. */
    fun resolve(serializedKey: String): LauncherResult? {
        val key = ResultKey.parse(serializedKey) ?: return null
        return resolve(key, serializedKey)
    }

    fun resolveAll(serializedKeys: Iterable<String>): List<LauncherResult> =
        serializedKeys.mapNotNull(::resolve).distinctBy(LauncherResult::id)

    /**
     * Each of [serializedKeys] as the manager lists it, a placeholder where it cannot be drawn. An
     * app that is gone is left out: there is nothing to name it by.
     */
    fun entries(serializedKeys: Iterable<String>): List<MarkedEntry> =
        serializedKeys.distinct().mapNotNull { serializedKey ->
            val key = ResultKey.parse(serializedKey) ?: return@mapNotNull null
            val row = resolve(key, serializedKey)
            if (row == null && key.kind == ResultKind.App) return@mapNotNull null
            MarkedEntry(key = key, title = row?.title ?: savedTitle(serializedKey), result = row)
        }.distinctBy(MarkedEntry::key) // An edited backup can spell one key two ways, and the list refuses a key twice.

    /** The name to show for [serializedKey] when it cannot be drawn as a row: the user's own, else what was saved, else nothing. */
    fun savedTitle(serializedKey: String): String? = names[serializedKey] ?: saved[serializedKey]?.title

    private fun resolve(key: ResultKey, serializedKey: String): LauncherResult? = when (key.kind) {
        ResultKind.App -> appsById[key.value]?.let(::AppResult)
        ResultKind.Shortcut -> shortcutsById[key.value]?.let { shortcut -> ShortcutResult(shortcut, ownerOf(shortcut)) }
        ResultKind.Setting -> settingsById[key.value]?.let(::SettingResult)
        ResultKind.Contact, ResultKind.Event, ResultKind.File, ResultKind.Article, ResultKind.Website,
        ResultKind.QuickAction, ResultKind.Note -> live[serializedKey] ?: saved[serializedKey]?.let { snapshot -> rowFromKey(key, snapshot.title) }
    }?.named(names)

    private fun ownerOf(shortcut: AppShortcut): InstalledApp? {
        val owners = appsByPackage[shortcut.packageName to shortcut.userSerial] ?: return null
        return owners.firstOrNull { app -> app.component == shortcut.activity } ?: owners.first()
    }
}
