package com.vijayabaskar.nlauncher.settingsearch

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import com.vijayabaskar.nlauncher.R

/** One settings page search can open: a page of the phone's Settings app, or a part of this launcher's own settings. */
data class SettingDestination(
    /** Stable across restarts, so the usage history can refer to a setting by it. */
    val id: String,
    val title: String,
    /** Other words that find the page. They match but are not shown. */
    val keywords: List<String>,
    val target: SettingTarget,
    /** Picks the row's glyph. Defaulted so a destination built without one still draws. */
    val category: SettingCategory = SettingCategory.System,
)

sealed interface SettingTarget {
    /**
     * A page of the phone's system UI, opened with an activity action that needs no data or extras:
     * an `android.provider.Settings` action, a `Settings.Panel` action, or one of the few `Intent`
     * actions (battery, wallpaper) that Settings has no action of its own for.
     */
    data class System(val action: String) : SettingTarget

    /** A part of this launcher's own settings screen. */
    data class Launcher(val section: LauncherSettingsSection) : SettingTarget
}

/** The parts of the launcher's settings screen that search can open. */
enum class LauncherSettingsSection { Appearance, Panel, Text, Icons, Apps, Home, Widgets, Notifications, Gestures, Search, Backup }

/** What a settings page is about. Each has its own glyph, so a row reads at a glance without loading an icon. */
enum class SettingCategory { Network, Connections, Display, Sound, Battery, Storage, Apps, Privacy, System, Launcher }

/** The settings pages search offers on this device. */
class SettingsCatalog(context: Context) {
    private val appContext = context.applicationContext

    /**
     * Built on first read, which is a search off the main thread, so constructing the catalogue costs
     * nothing at start-up. `lazy` is synchronised, so two searches at once read one list.
     *
     * Pages are not checked with `PackageManager.resolveActivity`: under Android 11's package
     * visibility it can return null for a Settings page that opens fine. [open] handles a page that
     * turns out to be missing instead.
     */
    val destinations: List<SettingDestination> by lazy {
        val resources = appContext.resources
        SettingsCatalogEntries.availableOn(Build.VERSION.SDK_INT).map { entry ->
            SettingDestination(
                id = entry.id,
                title = resources.getString(entry.titleRes),
                keywords = parseKeywords(resources.getString(entry.keywordsRes)),
                target = entry.target,
                category = entry.category,
            )
        }
    }

    /**
     * Opens a [SettingTarget.System] page. False when the device has no such page or will not let
     * this app open it; the user is told with a toast. Call it on the main thread.
     */
    fun open(target: SettingTarget.System): Boolean {
        // The Settings app keeps one task, and a launch that matches it only brings it forward as it
        // was left, on whatever page was opened last. Clearing the task shows the page asked for.
        val intent = Intent(target.action)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        val opened = try {
            appContext.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            // Some vendors guard a page with a permission only their own apps hold.
            false
        }
        if (!opened) {
            val title = destinations.firstOrNull { destination -> destination.target == target }?.title ?: target.action
            Toast.makeText(appContext, appContext.getString(R.string.setting_search_unavailable, title), Toast.LENGTH_SHORT).show()
        }
        return opened
    }
}
