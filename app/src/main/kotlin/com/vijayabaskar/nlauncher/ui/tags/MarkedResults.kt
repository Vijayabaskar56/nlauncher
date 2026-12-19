package com.vijayabaskar.nlauncher.ui.tags

import com.vijayabaskar.nlauncher.apps.AppShortcut
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.search.ResultKey
import com.vijayabaskar.nlauncher.search.ResultKind
import com.vijayabaskar.nlauncher.settings.SavedResult
import com.vijayabaskar.nlauncher.settingsearch.SettingDestination
import com.vijayabaskar.nlauncher.ui.AppResult
import com.vijayabaskar.nlauncher.ui.LauncherResult
import com.vijayabaskar.nlauncher.ui.SettingResult
import com.vijayabaskar.nlauncher.ui.ShortcutResult

/**
 * Turns the keys favourites, tags and hiding store back into rows. Apps, shortcuts and settings are
 * looked up live, so a renamed app shows its new name and an uninstalled one drops out. Other kinds
 * come from what was saved when they were marked.
 */
class MarkedResults(
    apps: List<InstalledApp>,
    shortcuts: List<AppShortcut>,
    settingPages: List<SettingDestination>,
    private val saved: Map<String, SavedResult>,
) {
    private val appsById = apps.associateBy(InstalledApp::id)
    private val appsByPackage = apps.groupBy { app -> app.component.packageName to app.userSerial }
    private val shortcutsById = shortcuts.associateBy(AppShortcut::id)
    private val settingsById = settingPages.associateBy(SettingDestination::id)

    /** The row [serializedKey] names, or null when it is gone, hidden from [apps], or never saved. */
    fun resolve(serializedKey: String): LauncherResult? {
        val key = ResultKey.parse(serializedKey) ?: return null
        return when (key.kind) {
            ResultKind.App -> appsById[key.value]?.let(::AppResult)
            ResultKind.Shortcut -> shortcutsById[key.value]?.let { shortcut -> ShortcutResult(shortcut, ownerOf(shortcut)) }
            ResultKind.Setting -> settingsById[key.value]?.let(::SettingResult)
            else -> saved[serializedKey]?.let { snapshot -> savedProviderResult(key, snapshot) }
        }
    }

    fun resolveAll(serializedKeys: Iterable<String>): List<LauncherResult> =
        serializedKeys.mapNotNull(::resolve).distinctBy(LauncherResult::id)

    /** The name to show for [serializedKey] when it cannot be drawn as a row: what was saved, else nothing. */
    fun savedTitle(serializedKey: String): String? = saved[serializedKey]?.title

    private fun ownerOf(shortcut: AppShortcut): InstalledApp? {
        val owners = appsByPackage[shortcut.packageName to shortcut.userSerial] ?: return null
        return owners.firstOrNull { app -> app.component == shortcut.activity } ?: owners.first()
    }
}
