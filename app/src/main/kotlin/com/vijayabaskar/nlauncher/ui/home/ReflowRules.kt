package com.vijayabaskar.nlauncher.ui.home

import com.vijayabaskar.nlauncher.homegrid.CellRect
import com.vijayabaskar.nlauncher.homegrid.GridPlacement
import com.vijayabaskar.nlauncher.homegrid.HomeGrid
import com.vijayabaskar.nlauncher.homegrid.HomeItemKey
import com.vijayabaskar.nlauncher.homegrid.HomeReflow
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.settings.TileKind

/*
 * Where items sit before and after a move or resize, and the arrangement the page previews while
 * a finger holds an item. Plain Kotlin so the preview and the committed write can be compared in
 * JVM tests.
 */

/** Every item on Home and the dock, where it sits now. */
internal fun homePlacements(home: HomeSettings): Map<HomeItemKey, GridPlacement> = buildMap {
    val pages = home.pageCount.coerceIn(1, HomeSettings.MAX_PAGES)
    for (page in 0 until pages) {
        HomeGrid.occupants(home, page).forEach { occupant -> put(occupant.key, occupant.placement) }
    }
    HomeGrid.occupants(home, HomeTile.DOCK_PAGE).forEach { occupant -> put(occupant.key, occupant.placement) }
}

/** Where every item on [page] sits in [home]. */
internal fun placementsOnPage(home: HomeSettings, page: Int): Map<HomeItemKey, GridPlacement> =
    HomeGrid.occupants(home, page).associate { occupant -> occupant.key to occupant.placement }

/**
 * Where the items on the target page would sit if [key] were dropped on [target]. Keyed by the
 * items Home shows now, so a target app that is about to become a folder keeps its own key until
 * the write; the dragged item's destination is always in the map. Null when nothing would change.
 */
internal fun dropPreviewPlacements(
    home: HomeSettings,
    key: HomeItemKey,
    fromFolderId: String?,
    target: DropTarget,
    newFolderId: String = "preview",
    drawn: (HomeTile) -> Boolean = { true },
): Map<HomeItemKey, GridPlacement>? {
    if (target !is DropTarget.Cell) return null
    val after = homeAfterDrop(home, key, fromFolderId, target, newFolderId, drawn)
    if (after == home) return null
    val afterOnPage = HomeGrid.occupants(after, target.page).associateBy { occupant -> occupant.key }
    val preview = mutableMapOf<HomeItemKey, GridPlacement>()
    for (occupant in HomeGrid.occupants(home, target.page)) {
        val placed = afterOnPage[occupant.key] ?: continue
        preview[occupant.key] = placed.placement
    }
    if (key !in preview) {
        val (spanX, spanY) = home.spanOf(key)
        preview[key] = GridPlacement(target.page, CellRect(target.x, target.y, spanX, spanY))
    }
    return preview
}

/**
 * Where the items on the resized item's page would sit after resizing [key] to [spanX] x
 * [spanY], or null when nothing would change.
 */
internal fun resizePreviewPlacements(
    home: HomeSettings,
    key: HomeItemKey,
    spanX: Int,
    spanY: Int,
): Map<HomeItemKey, GridPlacement>? {
    val after = HomeReflow.resize(home, key, spanX, spanY) ?: return null
    if (after == home) return null
    val page = when (key) {
        is HomeItemKey.Widget -> home.widgets.firstOrNull { it.appWidgetId == key.appWidgetId }?.page
        is HomeItemKey.App -> home.tiles.orEmpty()
            .firstOrNull { tile -> tile.kind == TileKind.App && tile.appId == key.appId }
            ?.page
        is HomeItemKey.Folder -> home.tiles.orEmpty()
            .firstOrNull { tile -> tile.folder?.id == key.folderId }
            ?.page
    } ?: return null
    return placementsOnPage(after, page)
}
