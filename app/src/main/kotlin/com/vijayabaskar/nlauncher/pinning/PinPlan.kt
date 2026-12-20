package com.vijayabaskar.nlauncher.pinning

import com.vijayabaskar.nlauncher.homegrid.HomeGrid
import com.vijayabaskar.nlauncher.homegrid.HomeResult
import com.vijayabaskar.nlauncher.settings.HomeSettings

/** What pinning a shortcut would do to Home, worked out before the app's request is accepted. */
sealed interface ShortcutPinPlan {
    /** [home] with the shortcut's tile on a free cell. */
    data class Place(val home: HomeSettings) : ShortcutPinPlan

    /** The shortcut is a tile already; accepting again only keeps it pinned. */
    data object AlreadyThere : ShortcutPinPlan

    /** Every page is full, or the settings are not read yet: refuse, so the app knows it failed. */
    data object NoRoom : ShortcutPinPlan
}

/**
 * Where a pinned shortcut goes: the first free cell from [preferredPage] on, as an app dropped on
 * Home would. [tileId] is the shortcut's `shortcutTileId`, stored as an app tile's id.
 */
fun planShortcutPin(home: HomeSettings?, tileId: String, preferredPage: Int): ShortcutPinPlan {
    if (home == null) return ShortcutPinPlan.NoRoom
    return when (val result = HomeGrid.addingApp(home, tileId, preferredPage)) {
        is HomeResult.Placed -> ShortcutPinPlan.Place(result.home)
        is HomeResult.AlreadyThere -> ShortcutPinPlan.AlreadyThere
        HomeResult.NoRoom -> ShortcutPinPlan.NoRoom
    }
}
