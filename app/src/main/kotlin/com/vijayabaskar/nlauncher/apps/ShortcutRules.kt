package com.vijayabaskar.nlauncher.apps

/**
 * What the repository needs from one shortcut Android returned, in plain types so the rules below
 * run in JVM tests. [source] carries the platform object through untouched.
 */
internal data class ShortcutRecord<T>(
    val packageName: String,
    val shortcutId: String,
    val userSerial: Long,
    /** Manifest and dynamic shortcuts are ranked separately, each from 0. */
    val isDeclaredInManifest: Boolean,
    val rank: Int,
    val isEnabled: Boolean,
    val shortLabel: CharSequence?,
    val longLabel: CharSequence?,
    val source: T,
)

/** A shortcut that passed [keptShortcuts], with the label the list shows. */
internal data class KeptShortcut<T>(val record: ShortcutRecord<T>, val label: String)

/** The short label, or the long one when the short one is blank. Null when both are blank. */
internal fun shortcutLabel(shortLabel: CharSequence?, longLabel: CharSequence?): String? =
    listOf(shortLabel, longLabel)
        .map { label -> label?.toString()?.trim().orEmpty() }
        .firstOrNull { label -> label.isNotEmpty() }

/**
 * Package, then profile, so an app's shortcuts sit together. Within one app, manifest shortcuts
 * come before dynamic ones, as the system's own long-press menu shows them, since the two kinds
 * rank independently and both start at 0. The id breaks any tie, so equal reads give equal lists.
 */
private val SHORTCUT_ORDER = compareBy<ShortcutRecord<*>>(
    { record -> record.packageName },
    { record -> record.userSerial },
    { record -> !record.isDeclaredInManifest },
    { record -> record.rank },
    { record -> record.shortcutId },
)

/**
 * The shortcuts search offers, in a stable order. A disabled shortcut (one its app withdrew but
 * the user had pinned) cannot be launched, and one with no label cannot be found by typing, so
 * both are left out.
 */
internal fun <T> keptShortcuts(records: List<ShortcutRecord<T>>): List<KeptShortcut<T>> =
    records
        .asSequence()
        .filter { record -> record.isEnabled }
        .mapNotNull { record -> shortcutLabel(record.shortLabel, record.longLabel)?.let { KeptShortcut(record, it) } }
        .sortedWith(compareBy(SHORTCUT_ORDER) { kept -> kept.record })
        .toList()

/** One cached shortcut icon. [shortcutKey] is [AppShortcut.id], which already names the profile. */
internal data class ShortcutIconKey(val shortcutKey: String, val packageName: String, val sizePx: Int) {
    /** True when a change to [changedPackage]'s shortcuts can change this icon. */
    fun dependsOn(changedPackage: String): Boolean = changedPackage == packageName
}
