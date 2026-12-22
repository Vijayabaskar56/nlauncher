package com.vijayabaskar.nlauncher.ui.home

import com.vijayabaskar.nlauncher.homegrid.HomeGrid
import com.vijayabaskar.nlauncher.homegrid.HomeItemKey
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.settings.TileKind
import java.util.UUID

/**
 * Drops app [appId], dragged out of folder [folderId], on [target]. The member leaves the folder
 * first, then lands on the cell or dock slot, merges with [targetTileKey]'s tile when there is
 * one, or is refused when the target is occupied, out of the grid or the source folder itself.
 * Returns [home] unchanged on refusal; nothing is written while the drag is in flight. A folder the
 * drop makes takes [newFolderId].
 */
internal fun dropFromFolder(
    home: HomeSettings,
    folderId: String,
    appId: String,
    target: DropTarget,
    targetTileKey: HomeItemKey?,
    newFolderId: String = UUID.randomUUID().toString(),
): HomeSettings {
    if (target is DropTarget.Cell && targetTileKey == HomeItemKey.Folder(folderId)) return home
    val removed = HomeGrid.removingFromFolder(home, folderId, appId)
    if (removed == home) return home
    // The member has no cell while it is between the two: joining a tile needs none, so a full Home
    // must not refuse it.
    val member = HomeItemKey.App(appId)
    val unplaced = HomeTile(TileKind.App, page = 0, x = PlacedWidget.UNPLACED, y = PlacedWidget.UNPLACED, appId = appId)
    val lifted = removed.copy(tiles = removed.tiles.orEmpty() + unplaced)
    val landed = when (target) {
        is DropTarget.Dock -> HomeGrid.moving(lifted, member, HomeTile.DOCK_PAGE, target.slot, 0)
        is DropTarget.Cell -> if (targetTileKey != null) {
            HomeGrid.droppingOnTile(lifted, member, targetTileKey, newFolderId)
        } else {
            HomeGrid.moving(lifted, member, target.page, target.x, target.y)
        }
        DropTarget.None, is DropTarget.Bar -> lifted
    }
    if (landed == lifted) return home
    // The grid may have made a page to hold the member meanwhile; only one that is used stays.
    val lastUsedPage = (landed.tiles.orEmpty().map { tile -> tile.page } + landed.widgets.map { widget -> widget.page }).max()
    return landed.copy(pageCount = maxOf(removed.pageCount, lastUsedPage + 1))
}
