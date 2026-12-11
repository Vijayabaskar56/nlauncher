package com.vijayabaskar.nlauncher.apps

import android.content.ComponentName
import android.content.Context
import android.os.UserHandle
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** One shortcut an app offers, such as "New incognito tab". */
data class AppShortcut(
    val packageName: String,
    val shortcutId: String,
    val user: UserHandle,
    /** The user's serial number, which stays the same across reboots, unlike the handle. */
    val userSerial: Long,
    val label: String,
    /** The activity the shortcut belongs to, when the app names one. It matches `InstalledApp.component`. */
    val activity: ComponentName?,
) {
    /** Stable across restarts, so the usage history can refer to a shortcut by it. */
    val id: String = "shortcut:$packageName/$shortcutId@$userSerial"
}

/**
 * Reads the shortcuts apps publish. Android gives them only to the current Home app, so every
 * call must cope with this app not being it.
 */
class ShortcutRepository(context: Context) {
    /** Every shortcut of every app; empty while this app is not the Home app. */
    val shortcuts: Flow<List<AppShortcut>> = flowOf(emptyList())

    /** Reads the shortcuts again. Call it when the launcher comes to the front: the Home role may have changed. */
    fun refresh() = Unit

    fun launch(shortcut: AppShortcut) = Unit

    suspend fun loadIcon(shortcut: AppShortcut, sizePx: Int): ImageBitmap? = null

    /** [loadIcon]'s result if it is in memory; cheap enough to call while composing. */
    fun cachedIcon(shortcut: AppShortcut, sizePx: Int): ImageBitmap? = null

    /** Stops listening for shortcut changes. */
    fun close() = Unit
}
