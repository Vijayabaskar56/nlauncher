package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.Dp
import com.vijayabaskar.nlauncher.apps.AppShortcut
import com.vijayabaskar.nlauncher.ui.AsyncIcon

/**
 * The shortcuts other apps pinned to Home. A pinned shortcut is an app tile whose id is the
 * shortcut's id (`shortcutTileId`), so the grid, drag and remove rules treat it as any tile; only
 * drawing and opening it come from here. [byId] is null until the shortcuts are first read.
 */
@Stable
internal class HomeShortcuts(
    val byId: Map<String, AppShortcut>?,
    /** Opens a pinned shortcut; `icon` is where its tapped tile is in the window. */
    val launch: (AppShortcut, icon: Rect?) -> Unit,
    val load: suspend (AppShortcut, Int) -> ImageBitmap?,
    val cached: (AppShortcut, Int) -> ImageBitmap?,
) {
    companion object {
        /** Previews and tests: nothing pinned is known, so pinned tiles wait as placeholders. */
        val None = HomeShortcuts(byId = null, launch = { _, _ -> }, load = { _, _ -> null }, cached = { _, _ -> null })
    }
}

internal val LocalHomeShortcuts = compositionLocalOf { HomeShortcuts.None }

private const val SHORTCUT_TILE_PREFIX = "shortcut:"

/** True for a tile id that names a pinned shortcut rather than an app. */
internal fun isShortcutTileId(appId: String): Boolean = appId.startsWith(SHORTCUT_TILE_PREFIX)

/** A pinned shortcut's own icon, drawn where an app tile draws the app's. */
@Composable
internal fun ShortcutTileIcon(
    shortcut: AppShortcut,
    shortcuts: HomeShortcuts,
    size: Dp,
    placeholder: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    AsyncIcon(
        key = shortcut.id,
        size = size,
        load = { sizePx -> shortcuts.load(shortcut, sizePx) },
        cached = { sizePx -> shortcuts.cached(shortcut, sizePx) },
        placeholder = placeholder,
        modifier = modifier,
    )
}
