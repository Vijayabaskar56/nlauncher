package com.vijayabaskar.nlauncher.settingsearch

import android.content.Context

/** One settings page search can open: a page of the phone's Settings app, or a part of this launcher's own settings. */
data class SettingDestination(
    /** Stable across restarts, so the usage history can refer to a setting by it. */
    val id: String,
    val title: String,
    /** Other words that find the page. They match but are not shown. */
    val keywords: List<String>,
    val target: SettingTarget,
)

sealed interface SettingTarget {
    /** A page of the phone's Settings app, opened with an `android.provider.Settings` action. */
    data class System(val action: String) : SettingTarget

    /** A part of this launcher's own settings screen. */
    data class Launcher(val section: LauncherSettingsSection) : SettingTarget
}

/** The parts of the launcher's settings screen that search can open. */
enum class LauncherSettingsSection { Appearance, Panel, Text, Icons }

/** The settings pages search offers on this device. */
class SettingsCatalog(context: Context) {
    val destinations: List<SettingDestination> = emptyList()

    /** Opens a [SettingTarget.System] page. False when the device has no such page. */
    fun open(target: SettingTarget.System): Boolean = false
}
