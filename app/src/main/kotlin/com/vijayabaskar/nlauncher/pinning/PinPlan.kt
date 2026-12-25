package com.vijayabaskar.nlauncher.pinning

import com.vijayabaskar.nlauncher.homegrid.HomeGrid
import com.vijayabaskar.nlauncher.homegrid.HomeResult
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.settings.TileKind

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

/**
 * [home] with a shortcut whose request was accepted. Its app now believes it is on Home, so if Home
 * filled up since the plan was made, the tile waits unplaced for a free cell instead of being lost.
 */
fun withAcceptedShortcut(home: HomeSettings, tileId: String, preferredPage: Int): HomeSettings =
    when (val plan = planShortcutPin(home, tileId, preferredPage)) {
        is ShortcutPinPlan.Place -> plan.home
        ShortcutPinPlan.AlreadyThere -> home
        ShortcutPinPlan.NoRoom -> {
            val waiting = HomeTile(TileKind.App, preferredPage, PlacedWidget.UNPLACED, PlacedWidget.UNPLACED, appId = tileId)
            home.copy(tiles = home.tiles.orEmpty() + waiting)
        }
    }
