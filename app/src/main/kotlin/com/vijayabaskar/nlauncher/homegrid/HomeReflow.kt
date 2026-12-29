package com.vijayabaskar.nlauncher.homegrid

import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.settings.TileKind

/*
 * The plain-Kotlin arrangement rules for moving and resizing items on Home. The item being moved
 * takes the cells it is over, and any items those cells cover take the nearest free cells of the
 * same page. The drag preview and the committed write both call these functions, so what the
 * user sees while holding an item is what lands when they let go.
 */
object HomeReflow {
    /**
     * [home] with [key] placed at [target] on [page]. A folder member ([fromFolderId] set, [key]
     * an app) leaves its folder first. Occupants the new rect covers move to the nearest free
     * cells on the same page. Null when [target] is off the grid or an occupant has no room.
     */
    fun drop(
        home: HomeSettings,
        key: HomeItemKey,
        fromFolderId: String?,
        page: Int,
        target: CellRect,
    ): HomeSettings? {
        if (page == HomeTile.DOCK_PAGE || page !in 0 until HomeSettings.MAX_PAGES) return null
        if (fromFolderId != null) {
            val app = key as? HomeItemKey.App ?: return null
            return dropMember(home, app, fromFolderId, page, target)
        }
        val spec = GridSpec.of(home)
        val rect = when (key) {
            is HomeItemKey.Widget -> home.widgets.firstOrNull { it.appWidgetId == key.appWidgetId }
                ?.let { widget -> CellRect(target.x, target.y, widget.spanX, widget.spanY) } ?: return null
            is HomeItemKey.App, is HomeItemKey.Folder -> home.tiles.orEmpty().firstOrNull { tileKey(it) == key }
                ?.let { tile -> CellRect(target.x, target.y, tile.spanX, tile.spanY) } ?: return null
        }
        val moves = resolve(home, page, rect, key, spec) ?: return null
        val moved = applyMoves(home, moves + (key to GridPlacement(page, rect)))
        return moved.copy(pageCount = maxOf(moved.pageCount, page + 1).coerceAtMost(HomeSettings.MAX_PAGES))
    }

    private fun dropMember(
        home: HomeSettings,
        app: HomeItemKey.App,
        fromFolderId: String,
        page: Int,
        target: CellRect,
    ): HomeSettings? {
        val removed = HomeGrid.removingFromFolder(home, fromFolderId, app.appId)
        if (removed == home) return null
        val rect = CellRect(target.x, target.y, 1, 1)
        val spec = GridSpec.of(removed)
        val moves = resolve(removed, page, rect, app, spec) ?: return null
        val moved = applyMoves(removed, moves)
        val member = HomeTile(kind = TileKind.App, page = page, x = rect.x, y = rect.y, appId = app.appId)
        return moved.copy(
            tiles = moved.tiles.orEmpty() + member,
            pageCount = maxOf(moved.pageCount, page + 1).coerceAtMost(HomeSettings.MAX_PAGES),
        )
    }

    /**
     * [home] with [key] resized to [spanX] x [spanY], shifting any items the new span covers to
     * the nearest free cells on the same page. Null when the new size does not fit the grid or
     * the page has no room for the neighbours.
     */
    fun resize(home: HomeSettings, key: HomeItemKey, spanX: Int, spanY: Int): HomeSettings? {
        val columns = home.layout.columns
        val rows = home.layout.rows
        return when (key) {
            is HomeItemKey.Widget -> resizeWidget(home, key, spanX, spanY, columns, rows)
            is HomeItemKey.Folder -> resizeFolder(home, key, spanX, columns, rows)
            is HomeItemKey.App -> null
        }
    }

    private fun resizeWidget(
        home: HomeSettings,
        key: HomeItemKey.Widget,
        spanX: Int,
        spanY: Int,
        columns: Int,
        rows: Int,
    ): HomeSettings? {
        val widget = home.widgets.firstOrNull { it.appWidgetId == key.appWidgetId } ?: return null
        if (widget.page == HomeTile.DOCK_PAGE) return null
        val availableX = columns - widget.x
        val availableY = rows - widget.y
        if (availableX < 1 || availableY < 1) return null
        val kindSpec = widget.builtinKind?.let(BuiltinWidgetSpecs::of)
        val kindSpanX = kindSpec?.columnRange(columns)?.let { range -> spanX.coerceIn(range) } ?: spanX
        val kindSpanY = kindSpec?.rowRange(rows)?.let { range -> spanY.coerceIn(range) } ?: spanY
        val newSpanX = kindSpanX.coerceIn(1, minOf(columns, availableX))
        val newSpanY = kindSpanY.coerceIn(1, minOf(rows, availableY))
        val rect = CellRect(widget.x, widget.y, newSpanX, newSpanY)
        val others = occupiedOn(home, widget.page, exclude = key)
        val cardRow = widget.y + newSpanY
        val cardFollows = widget.page == 0 && widget.y + widget.spanY == home.mediaRow && cardRow < rows &&
            (!home.showMedia || others.none { cell -> cell.overlaps(CellRect(0, cardRow, spanX = columns)) })
        val mediaRow = if (cardFollows) cardRow else home.mediaRow
        val spec = GridSpec(columns, rows, mediaRow.takeIf { home.showMedia })
        val moves = resolve(home, widget.page, rect, key, spec) ?: return null
        val moved = applyMoves(home, moves + (key to GridPlacement(widget.page, rect)))
        val widgets = moved.widgets.map { placed ->
            if (placed.appWidgetId != key.appWidgetId) {
                placed
            } else {
                placed.copy(
                    spanX = newSpanX,
                    spanY = newSpanY,
                    heightDp = syncedHeightDp(newSpanY),
                    shape = BuiltinWidgetShapes.sanitized(placed.shape, newSpanX, newSpanY),
                )
            }
        }
        return moved.copy(widgets = widgets, mediaRow = mediaRow)
    }

    private fun resizeFolder(
        home: HomeSettings,
        key: HomeItemKey.Folder,
        spanX: Int,
        columns: Int,
        rows: Int,
    ): HomeSettings? {
        val tile = home.tiles.orEmpty().firstOrNull { tileKey(it) == key } ?: return null
        if (tile.page == HomeTile.DOCK_PAGE) return null
        val size = spanX.coerceIn(1, HomeTile.LARGE_FOLDER_SPAN)
        val rect = HomeGrid.folderRect(home, key.folderId, size) ?: CellRect(
            x = tile.x.coerceAtMost(columns - size),
            y = tile.y.coerceAtMost(rows - size),
            spanX = size,
            spanY = size,
        )
        val spec = GridSpec.of(home)
        val moves = resolve(home, tile.page, rect, key, spec) ?: return null
        return applyMoves(home, moves + (key to GridPlacement(tile.page, rect)))
    }

    /**
     * Where every item [key] covers at [target] would send the page's other items. The target
     * always stays occupied; covered occupants are moved in reading order, each to the nearest
     * free spot (ties in reading order). Null when the target does not fit or some occupant has
     * no room.
     */
    private fun resolve(
        base: HomeSettings,
        page: Int,
        target: CellRect,
        key: HomeItemKey,
        spec: GridSpec,
    ): Map<HomeItemKey, GridPlacement>? {
        if (!rectFitsPage(spec, page, target)) return null
        val occupants = HomeGrid.occupants(base, page).filter { it.key != key }
        val displaced = occupants
            .filter { occupant -> occupant.placement.rect.overlaps(target) }
            .sortedWith(
                compareBy<GridOccupant>(
                    { occupant -> occupant.placement.rect.y },
                    { occupant -> occupant.placement.rect.x },
                    { occupant -> occupant.key.toString() },
                ),
            )
        val occupied = mutableListOf(target)
        occupied += occupants
            .filter { occupant -> !occupant.placement.rect.overlaps(target) }
            .map { occupant -> occupant.placement.rect }
        val moves = mutableMapOf<HomeItemKey, GridPlacement>()
        for (occupant in displaced) {
            val spot = nearestFreeSpot(spec, page, occupied, occupant.placement.rect) ?: return null
            occupied += spot
            moves[occupant.key] = GridPlacement(page, spot)
        }
        return moves
    }

    private fun nearestFreeSpot(
        spec: GridSpec,
        page: Int,
        occupied: List<CellRect>,
        from: CellRect,
    ): CellRect? {
        var best: CellRect? = null
        var bestDistance = Int.MAX_VALUE
        for (y in 0..spec.rows - from.spanY) {
            if (!spec.takesRows(page, y, from.spanY)) continue
            for (x in 0..spec.columns - from.spanX) {
                val rect = CellRect(x, y, from.spanX, from.spanY)
                if (occupied.any { cell -> cell.overlaps(rect) }) continue
                val dx = x - from.x
                val dy = y - from.y
                val distance = dx * dx + dy * dy
                if (distance < bestDistance) {
                    bestDistance = distance
                    best = rect
                }
            }
        }
        return best
    }

    private fun applyMoves(home: HomeSettings, moves: Map<HomeItemKey, GridPlacement>): HomeSettings {
        if (moves.isEmpty()) return home
        val tiles = home.tiles?.map { tile ->
            val key = tileKey(tile) ?: return@map tile
            val move = moves[key] ?: return@map tile
            tile.copy(
                page = move.page,
                x = move.rect.x,
                y = move.rect.y,
                spanX = move.rect.spanX,
                spanY = move.rect.spanY,
            )
        }
        val widgets = home.widgets.map { widget ->
            val move = moves[HomeItemKey.Widget(widget.appWidgetId)] ?: return@map widget
            widget.copy(
                page = move.page,
                x = move.rect.x,
                y = move.rect.y,
                spanX = move.rect.spanX,
                spanY = move.rect.spanY,
                shape = BuiltinWidgetShapes.sanitized(widget.shape, move.rect.spanX, move.rect.spanY),
            )
        }
        return home.copy(tiles = tiles, widgets = widgets)
    }
}
