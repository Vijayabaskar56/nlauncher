package com.vijayabaskar.nlauncher.ui.home

import com.vijayabaskar.nlauncher.homegrid.HomeGrid
import com.vijayabaskar.nlauncher.homegrid.HomeItemKey
import com.vijayabaskar.nlauncher.homegrid.HomeResult
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.HomeTile

/**
 * Drops app [appId], dragged out of folder [folderId], on [target]. The member leaves the folder
 * first, then lands on the cell or dock slot, merges with [targetTileKey]'s tile when there is
 * one, or is refused when the target is occupied, out of the grid or the source folder itself.
 * Returns [home] unchanged on refusal; nothing is written while the drag is in flight.
 */
internal fun dropFromFolder(
    home: HomeSettings,
    folderId: String,
    appId: String,
    target: DropTarget,
    targetTileKey: HomeItemKey?,
): HomeSettings {
    val targetPage = when (target) {
        is DropTarget.Cell -> target.page
        is DropTarget.Dock -> HomeTile.DOCK_PAGE
        DropTarget.None, is DropTarget.Bar -> return home
    }
    if (target is DropTarget.Cell && targetTileKey == HomeItemKey.Folder(folderId)) return home
    val removed = HomeGrid.removingFromFolder(home, folderId, appId)
    if (removed == home) return home
    val preferredPage = if (targetPage == HomeTile.DOCK_PAGE) 0 else targetPage
    val added = when (val result = HomeGrid.addingApp(removed, appId, preferredPage)) {
        is HomeResult.Placed -> result.home
        is HomeResult.AlreadyThere, HomeResult.NoRoom -> return home
    }
    val placed = when (target) {
        is DropTarget.Dock -> HomeGrid.moving(added, HomeItemKey.App(appId), HomeTile.DOCK_PAGE, target.slot, 0)
        is DropTarget.Cell -> if (targetTileKey != null) {
            HomeGrid.droppingOnTile(added, HomeItemKey.App(appId), targetTileKey)
        } else {
            HomeGrid.moving(added, HomeItemKey.App(appId), target.page, target.x, target.y)
        }
        DropTarget.None, is DropTarget.Bar -> return home
    }
    // addingApp may already have put the app on the target cell, making the move a no-op.
    val landed = placed != added ||
        (target is DropTarget.Cell && targetTileKey == null && added.hasAppAt(appId, target))
    return if (landed) placed else home
}

private fun HomeSettings.hasAppAt(appId: String, cell: DropTarget.Cell): Boolean =
    tiles.orEmpty().any { it.appId == appId && it.page == cell.page && it.x == cell.x && it.y == cell.y }
