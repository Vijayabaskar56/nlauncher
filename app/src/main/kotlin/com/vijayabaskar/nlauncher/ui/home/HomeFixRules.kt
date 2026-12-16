package com.vijayabaskar.nlauncher.ui.home

import com.vijayabaskar.nlauncher.homegrid.GridPlacement
import com.vijayabaskar.nlauncher.homegrid.GridSpec
import com.vijayabaskar.nlauncher.homegrid.HomeGrid
import com.vijayabaskar.nlauncher.homegrid.HomeItemKey
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.settings.TileKind
import kotlin.math.ceil
import kotlin.math.floor

/*
 * The plain-Kotlin rules behind the Home drag, resize and accessibility fixes, so they run in
 * JVM tests with no Android or Compose imports.
 */

/** The finger's cell minus the dragged item's top-left cell, so a widget lands by its top-left. */
internal fun grabCellOffset(fingerCell: GridCell?, itemX: Int, itemY: Int): GridCell {
    if (fingerCell == null) return GridCell(0, 0)
    return GridCell(fingerCell.x - itemX, fingerCell.y - itemY)
}

/** The pixel cell under a point on the current page, or null outside the page grid. */
internal fun DropLayout.fingerCellAt(x: Float, y: Float): GridCell? = cellAt(
    x = x,
    y = y,
    left = pageLeft,
    top = pageTop,
    cellWidth = cellWidth,
    cellHeight = cellHeight,
    gap = gap,
    columns = columns,
    rows = rows,
)

/** Moves a cell target back by [offset], leaving bar, dock and empty targets alone. */
internal fun DropTarget.withGrabOffset(offset: GridCell): DropTarget {
    if (this !is DropTarget.Cell) return this
    if (offset.x == 0 && offset.y == 0) return this
    return copy(x = x - offset.x, y = y - offset.y)
}

/** Where a drag at ([x], [y]) lands once the item's grab offset is applied to a cell target. */
internal fun dropTargetAt(x: Float, y: Float, layout: DropLayout, grabOffset: GridCell): DropTarget =
    DropRules.targetAt(x, y, layout).withGrabOffset(grabOffset)

/** The cell origin of [key] if it is placed on Home, or null when it has no cell of its own. */
internal fun itemOriginCell(home: HomeSettings, key: HomeItemKey): GridCell? = when (key) {
    is HomeItemKey.Widget -> home.widgets
        .firstOrNull { widget -> widget.appWidgetId == key.appWidgetId }
        ?.let { widget -> GridCell(widget.x, widget.y) }
    is HomeItemKey.App, is HomeItemKey.Folder -> home.tiles.orEmpty()
        .firstOrNull { tile -> tile.holds(key) }
        ?.let { tile -> GridCell(tile.x, tile.y) }
}

/** True when [target] is where [key] already sits, so a long-press release is not a refusal. */
internal fun isDropOnSource(home: HomeSettings, key: HomeItemKey, target: DropTarget): Boolean = when (key) {
    is HomeItemKey.Widget -> {
        val widget = home.widgets.firstOrNull { widget -> widget.appWidgetId == key.appWidgetId }
        widget != null && target is DropTarget.Cell && widget.page == target.page && widget.x == target.x && widget.y == target.y
    }
    is HomeItemKey.App, is HomeItemKey.Folder -> {
        val tile = home.tiles.orEmpty().firstOrNull { tile -> tile.holds(key) }
        when (target) {
            is DropTarget.Cell -> tile != null && tile.page == target.page && tile.x == target.x && tile.y == target.y
            is DropTarget.Dock -> tile != null && tile.page == HomeTile.DOCK_PAGE && tile.x == target.slot
            is DropTarget.Bar, DropTarget.None -> false
        }
    }
}

private fun HomeTile.holds(key: HomeItemKey): Boolean = when (key) {
    is HomeItemKey.App -> kind == TileKind.App && appId == key.appId
    is HomeItemKey.Folder -> kind == TileKind.Folder && folder?.id == key.folderId
    is HomeItemKey.Widget -> false
}

/**
 * A resize handle's gesture remembers whether its own touch owns the shared home drag: a rejected
 * gesture's moves and release are ignored, so a second finger cannot move or drop the first one.
 */
internal class DragGestureOwner {
    var ownsDrag: Boolean = false
        private set

    fun onDragStart(owned: Boolean): Boolean {
        ownsDrag = owned
        return owned
    }

    fun onDragEnd(): Boolean {
        if (!ownsDrag) return false
        ownsDrag = false
        return true
    }

    fun onDragCancel(): Boolean {
        if (!ownsDrag) return false
        ownsDrag = false
        return true
    }

    fun reset() {
        ownsDrag = false
    }
}

/** Converts a widget provider's pixel resize bounds to cell spans before clamping to the grid. */
internal object ResizeSpanRules {
    fun spanRange(
        minResizePx: Int,
        maxResizePx: Int,
        gapDp: Float,
        strideDp: Float,
        density: Float,
        gridSpan: Int,
    ): IntRange {
        val max = gridSpan.coerceAtLeast(1)
        if (density <= 0f || strideDp <= 0f) return 1..max
        val minCells = if (minResizePx > 0) {
            ceil((minResizePx / density + gapDp) / strideDp).toInt()
        } else {
            1
        }
        val maxCells = if (maxResizePx > 0) {
            floor((maxResizePx / density + gapDp) / strideDp).toInt()
        } else {
            max
        }
        val lower = minCells.coerceIn(1, max)
        val upper = maxCells.coerceIn(lower, max)
        return lower..upper
    }
}

/** The first free spots for the accessibility "Move to dock" and "Move to page" tile actions. */
internal object HomeTileMoves {
    fun firstFreeDockSlot(home: HomeSettings, key: HomeItemKey): Int? {
        val occupied = HomeGrid.occupants(home, HomeTile.DOCK_PAGE)
            .filter { occupant -> occupant.key != key }
            .map { occupant -> occupant.placement.rect }
            .toSet()
        return HomeGrid.firstFreeSpot(GridSpec.of(home), occupied, HomeTile.DOCK_PAGE)?.x
    }

    fun firstFreePageSpot(home: HomeSettings, key: HomeItemKey): GridPlacement? {
        val spec = GridSpec.of(home)
        val pageCount = home.pageCount.coerceIn(1, HomeSettings.MAX_PAGES)
        for (page in 0 until pageCount) {
            val occupied = HomeGrid.occupants(home, page)
                .filter { occupant -> occupant.key != key }
                .map { occupant -> occupant.placement.rect }
                .toSet()
            val rect = HomeGrid.firstFreeSpot(spec, occupied, page) ?: continue
            return GridPlacement(page, rect)
        }
        if (pageCount >= HomeSettings.MAX_PAGES) return null
        val rect = HomeGrid.firstFreeSpot(spec, emptySet(), pageCount) ?: return null
        return GridPlacement(pageCount, rect)
    }
}
