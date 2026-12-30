package com.vijayabaskar.nlauncher.homegrid

import com.vijayabaskar.nlauncher.apps.parseShortcutTileId
import com.vijayabaskar.nlauncher.settings.BuiltinWidgetKind
import com.vijayabaskar.nlauncher.settings.HomeFolder
import com.vijayabaskar.nlauncher.settings.HomeLayout
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.settings.TileKind
import com.vijayabaskar.nlauncher.settings.WidgetFace
import com.vijayabaskar.nlauncher.settings.WidgetShape
import java.util.UUID

/*
 * The rules of the home grid as plain Kotlin, so they run in JVM tests. Nothing the user placed
 * is dropped: an item that no longer fits spills to a later page, and one with no room on any
 * page stays unplaced at UNPLACED so the next read can retry it.
 */

/** The cells a home page offers: [columns] wide, [rows] tall; page 0 keeps [reservedRow] free for the media card. */
data class GridSpec(
    val columns: Int,
    val rows: Int,
    val reservedRow: Int? = null,
) {
    /** Whether an item [spanY] rows tall may start on row [y] of [page]. */
    fun takesRows(page: Int, y: Int, spanY: Int = 1): Boolean =
        y >= 0 && y + spanY <= rows && (page != 0 || reservedRow == null || reservedRow !in y until y + spanY)

    companion object {
        fun of(home: HomeSettings): GridSpec = GridSpec(
            columns = home.layout.columns,
            rows = home.layout.rows,
            reservedRow = HomeGrid.reservedRow(home),
        )
    }
}

/** A rectangle of home cells; [spanX] and [spanY] are 1 for any tile but a large folder. */
data class CellRect(
    val x: Int,
    val y: Int,
    val spanX: Int = 1,
    val spanY: Int = 1,
)

/** Names one item placed on Home. */
sealed interface HomeItemKey {
    data class App(val appId: String) : HomeItemKey
    data class Folder(val folderId: String) : HomeItemKey
    data class Widget(val appWidgetId: Int) : HomeItemKey
}

/** Where an item sits: a page (or [HomeTile.DOCK_PAGE]) and the cells it covers there. */
data class GridPlacement(val page: Int, val rect: CellRect)

/** One item occupying cells, as the page layout sees it. */
data class GridOccupant(val key: HomeItemKey, val placement: GridPlacement)

/** The outcome of adding or re-laying out items. */
sealed interface HomeResult {
    data class Placed(val home: HomeSettings, val page: Int, val rect: CellRect, val addedPage: Boolean = false) : HomeResult
    data class AlreadyThere(val page: Int) : HomeResult
    data object NoRoom : HomeResult
}

object HomeGrid {
    /** The row of page 0 the media card keeps to itself, or null while the card is off. */
    fun reservedRow(home: HomeSettings): Int? = home.mediaRow.takeIf { home.showMedia }

    /** Every item on [page], in the order the grid puts them. */
    fun occupants(home: HomeSettings, page: Int): List<GridOccupant> = buildList {
        if (page == HomeTile.DOCK_PAGE) {
            home.tiles.orEmpty().filter { tile -> tile.page == page }.forEach { tile ->
                val key = tileKey(tile) ?: return@forEach
                add(GridOccupant(key, GridPlacement(page, tile.rect)))
            }
        } else {
            home.tiles.orEmpty().filter { tile -> tile.page == page }.forEach { tile ->
                val key = tileKey(tile) ?: return@forEach
                add(GridOccupant(key, GridPlacement(page, tile.rect)))
            }
            home.widgets.filter { widget -> widget.page == page }.forEach { widget ->
                add(
                    GridOccupant(
                        HomeItemKey.Widget(widget.appWidgetId),
                        GridPlacement(page, CellRect(widget.x, widget.y, widget.spanX, widget.spanY)),
                    ),
                )
            }
        }
    }.sortedWith(compareBy<GridOccupant>({ occupant -> occupant.placement.rect.y }, { occupant -> occupant.placement.rect.x }))

    /**
     * The first free [spanX] x [spanY] rectangle on [page] in row-major order, or null when none
     * fits.
     */
    fun firstFreeSpot(
        spec: GridSpec,
        occupied: Set<CellRect>,
        page: Int,
        spanX: Int = 1,
        spanY: Int = 1,
    ): CellRect? {
        if (spanX < 1 || spanY < 1) return null
        val isDock = page == HomeTile.DOCK_PAGE
        if (isDock && spanY != 1) return null
        if (!isDock && page < 0) return null
        if (spanX > spec.columns) return null
        for (y in if (isDock) 0..0 else 0..spec.rows - spanY) {
            if (!isDock && !spec.takesRows(page, y, spanY)) continue
            for (x in 0..(spec.columns - spanX)) {
                val rect = CellRect(x, y, spanX, spanY)
                if (occupied.none { cell -> cell.overlaps(rect) }) return rect
            }
        }
        return null
    }

    /** Adds [appId] as an app tile, trying [preferredPage] then the other pages. */
    fun addingApp(home: HomeSettings, appId: String, preferredPage: Int = 0): HomeResult {
        if (appId.isBlank()) return HomeResult.NoRoom
        val base = home.normalized(emptyList())
        findAppPage(base, appId)?.let { page -> return HomeResult.AlreadyThere(page) }
        val spec = GridSpec.of(base)
        val pageCount = base.pageCount.coerceIn(1, HomeSettings.MAX_PAGES)
        val preferred = preferredPage.coerceIn(0, HomeSettings.MAX_PAGES - 1)
        val tiles = base.tiles.orEmpty()
        for (page in candidatePages(preferred, pageCount)) {
            val rect = firstFreeSpot(spec, occupiedOn(base, page), page, 1, 1)
            if (rect != null) {
                val tile = HomeTile(kind = TileKind.App, page = page, x = rect.x, y = rect.y, appId = appId)
                return HomeResult.Placed(base.copy(tiles = tiles + tile), page, rect)
            }
        }
        if (pageCount < HomeSettings.MAX_PAGES) {
            val page = pageCount
            val rect = firstFreeSpot(spec, emptySet(), page, 1, 1)
            if (rect != null) {
                val tile = HomeTile(kind = TileKind.App, page = page, x = rect.x, y = rect.y, appId = appId)
                return HomeResult.Placed(base.copy(tiles = tiles + tile, pageCount = page + 1), page, rect, addedPage = true)
            }
        }
        return HomeResult.NoRoom
    }

    /** Adds [widget] at its spans, trying [preferredPage] then the other pages. */
    fun addingWidget(home: HomeSettings, widget: PlacedWidget, preferredPage: Int = 0): HomeResult {
        val base = home.normalized(emptyList())
        base.widgets.firstOrNull { placed -> placed.appWidgetId == widget.appWidgetId }?.let { existing ->
            return HomeResult.AlreadyThere(existing.page)
        }
        val columns = base.layout.columns
        val rows = base.layout.rows
        val spanX = widget.spanX.coerceIn(1, columns)
        val spanY = widget.spanY.coerceIn(1, rows)
        val shaped = widget.copy(
            heightDp = widget.heightDp.coerceIn(PlacedWidget.MIN_HEIGHT_DP, PlacedWidget.MAX_HEIGHT_DP),
            spanX = spanX,
            spanY = spanY,
            shape = BuiltinWidgetShapes.sanitized(widget.shape, spanX, spanY),
        )
        val spec = GridSpec.of(base)
        val pageCount = base.pageCount.coerceIn(1, HomeSettings.MAX_PAGES)
        val preferred = preferredPage.coerceIn(0, HomeSettings.MAX_PAGES - 1)
        for (page in candidatePages(preferred, pageCount)) {
            val rect = firstFreeSpot(spec, occupiedOn(base, page), page, spanX, spanY)
            if (rect != null) {
                val placed = shaped.copy(page = page, x = rect.x, y = rect.y)
                return HomeResult.Placed(base.copy(widgets = base.widgets + placed), page, rect)
            }
        }
        if (pageCount < HomeSettings.MAX_PAGES) {
            val page = pageCount
            val rect = firstFreeSpot(spec, emptySet(), page, spanX, spanY)
            if (rect != null) {
                val placed = shaped.copy(page = page, x = rect.x, y = rect.y)
                return HomeResult.Placed(base.copy(widgets = base.widgets + placed, pageCount = page + 1), page, rect, addedPage = true)
            }
        }
        return HomeResult.NoRoom
    }

    /** Moves the item named by [key] to ([page], [x], [y]), or leaves [home] unchanged. */
    fun moving(home: HomeSettings, key: HomeItemKey, page: Int, x: Int, y: Int): HomeSettings {
        val base = home.normalized(emptyList())
        val spec = GridSpec.of(base)
        val targetPage = page
        val isDock = targetPage == HomeTile.DOCK_PAGE
        if (!isDock && targetPage !in 0 until HomeSettings.MAX_PAGES) return home
        return when (key) {
            is HomeItemKey.Widget -> {
                if (isDock) return home
                val index = base.widgets.indexOfFirst { widget -> widget.appWidgetId == key.appWidgetId }
                if (index < 0) return home
                val widget = base.widgets[index]
                val rect = CellRect(x, y, widget.spanX, widget.spanY)
                if (!rectFitsPage(spec, targetPage, rect)) return home
                if (occupiedOn(base, targetPage, exclude = key).any { cell -> cell.overlaps(rect) }) return home
                val widgets = base.widgets.toMutableList().also { list ->
                    list[index] = widget.copy(page = targetPage, x = x, y = y)
                }
                val pageCount = maxOf(base.pageCount, targetPage + 1).coerceAtMost(HomeSettings.MAX_PAGES)
                base.copy(widgets = widgets, pageCount = pageCount)
            }
            is HomeItemKey.App, is HomeItemKey.Folder -> {
                val tiles = base.tiles ?: return home
                val index = findTileIndex(tiles, key)
                if (index < 0) return home
                val tile = tiles[index]
                // The dock is one row, so a large folder shrinks to a slot there.
                val rect = if (isDock) CellRect(x, y) else tile.rect.copy(x = x, y = y)
                if (!rectFitsPage(spec, targetPage, rect)) return home
                if (occupiedOn(base, targetPage, exclude = key).any { cell -> cell.overlaps(rect) }) return home
                val updatedTiles = tiles.toMutableList().also { list ->
                    list[index] = tile.placedAt(GridPlacement(targetPage, rect))
                }
                val pageCount = if (isDock) {
                    base.pageCount
                } else {
                    maxOf(base.pageCount, targetPage + 1).coerceAtMost(HomeSettings.MAX_PAGES)
                }
                base.copy(tiles = updatedTiles, pageCount = pageCount)
            }
        }
    }

    /**
     * Drops [dragged] on the tile named by [target]: app on app makes a folder in the target's
     * cell, app on folder appends a member, anything else leaves [home] unchanged. A pinned
     * shortcut never joins or forms a folder: folders draw their members from the app list. A new
     * folder takes [newFolderId], so the caller can know it before it is drawn.
     */
    fun droppingOnTile(
        home: HomeSettings,
        dragged: HomeItemKey,
        target: HomeItemKey,
        newFolderId: String = UUID.randomUUID().toString(),
    ): HomeSettings {
        if (dragged !is HomeItemKey.App) return home
        if (parseShortcutTileId(dragged.appId) != null) return home
        if (target is HomeItemKey.App && parseShortcutTileId(target.appId) != null) return home
        val base = home.normalized(emptyList())
        val tiles = base.tiles ?: return home
        val targetIndex = findTileIndex(tiles, target)
        if (targetIndex < 0) return home
        val targetTile = tiles[targetIndex]
        if (target is HomeItemKey.App && target.appId == dragged.appId) return home
        val draggedIndex = findTileIndex(tiles, dragged)
        if (draggedIndex < 0 || draggedIndex == targetIndex) return home
        val draggedAppId = tiles[draggedIndex].appId ?: return home
        if (targetTile.kind == TileKind.Folder) {
            val folder = targetTile.folder ?: return home
            if (draggedAppId in folder.appIds) return home
            val updatedTarget = targetTile.copy(folder = folder.copy(appIds = folder.appIds + draggedAppId))
            val updatedTiles = tiles.mapIndexedNotNull { index, tile ->
                when (index) {
                    draggedIndex -> null
                    targetIndex -> updatedTarget
                    else -> tile
                }
            }
            return base.copy(tiles = updatedTiles)
        }
        val targetAppId = targetTile.appId?.takeIf { appId -> appId.isNotBlank() } ?: return home
        if (targetAppId == draggedAppId) return home
        val folder = HomeFolder(
            id = newFolderId,
            title = null,
            appIds = listOf(targetAppId, draggedAppId),
        )
        val folderTile = HomeTile(
            kind = TileKind.Folder,
            page = targetTile.page,
            x = targetTile.x,
            y = targetTile.y,
            folder = folder,
        )
        val updatedTiles = tiles.mapIndexedNotNull { index, tile ->
            when (index) {
                draggedIndex -> null
                targetIndex -> folderTile
                else -> tile
            }
        }
        return base.copy(tiles = updatedTiles)
    }

    /** Removes the tile or widget named by [key]; apps stay searchable. */
    fun removing(home: HomeSettings, key: HomeItemKey): HomeSettings {
        val base = home.normalized(emptyList())
        return when (key) {
            is HomeItemKey.Widget -> {
                val widgets = base.widgets.filterNot { widget -> widget.appWidgetId == key.appWidgetId }
                if (widgets.size == base.widgets.size) home else base.copy(widgets = widgets)
            }
            is HomeItemKey.App, is HomeItemKey.Folder -> {
                val tiles = base.tiles ?: return home
                val kept = tiles.filterNot { tile -> tileKey(tile) == key }
                if (kept.size == tiles.size) home else base.copy(tiles = kept)
            }
        }
    }

    /** Takes [appId] out of folder [folderId], dissolving a folder left with one member. */
    fun removingFromFolder(home: HomeSettings, folderId: String, appId: String): HomeSettings {
        val base = home.normalized(emptyList())
        val tiles = base.tiles ?: return home
        val index = tiles.indexOfFirst { tile -> tile.kind == TileKind.Folder && tile.folder?.id == folderId }
        if (index < 0) return home
        val tile = tiles[index]
        val folder = tile.folder ?: return home
        if (appId !in folder.appIds) return home
        val remaining = folder.appIds.filterNot { member -> member == appId }
        val updated = when {
            remaining.size >= 2 -> tiles.toMutableList().also { list ->
                list[index] = tile.copy(folder = folder.copy(appIds = remaining))
            }
            remaining.size == 1 -> tiles.toMutableList().also { list ->
                list[index] = tile.copy(kind = TileKind.App, appId = remaining[0], folder = null, spanX = 1, spanY = 1)
            }
            else -> tiles.filterIndexed { tileIndex, _ -> tileIndex != index }
        }
        return base.copy(tiles = updated)
    }

    /** Sets the folder's title; null or blank shows "Folder". */
    fun renamingFolder(home: HomeSettings, folderId: String, title: String?): HomeSettings {
        val base = home.normalized(emptyList())
        val tiles = base.tiles ?: return home
        val index = tiles.indexOfFirst { tile -> tile.kind == TileKind.Folder && tile.folder?.id == folderId }
        if (index < 0) return home
        val tile = tiles[index]
        val folder = tile.folder ?: return home
        val keptTitle = title?.trim()?.takeIf { value -> value.isNotEmpty() }
        val updated = tiles.toMutableList().also { list ->
            list[index] = tile.copy(folder = folder.copy(title = keptTitle))
        }
        return base.copy(tiles = updated)
    }

    /**
     * Resizes [appWidgetId] to the new spans, clamping and syncing heightDp. The media card stays
     * under the widget it sits under: it moves down or up with that widget's lower edge while its
     * new row is free, so a clock on the first row can still grow.
     */
    fun resizingWidget(home: HomeSettings, appWidgetId: Int, spanX: Int, spanY: Int): HomeSettings {
        val base = home.normalized(emptyList())
        val index = base.widgets.indexOfFirst { widget -> widget.appWidgetId == appWidgetId }
        if (index < 0) return home
        val widget = base.widgets[index]
        if (widget.page == HomeTile.DOCK_PAGE) return home
        val columns = base.layout.columns
        val rows = base.layout.rows
        val availableX = columns - widget.x
        val availableY = rows - widget.y
        if (availableX < 1 || availableY < 1) return home
        val kindSpec = widget.builtinKind?.let(BuiltinWidgetSpecs::of)
        val kindSpanX = kindSpec?.columnRange(columns)?.let { range -> spanX.coerceIn(range) } ?: spanX
        val kindSpanY = kindSpec?.rowRange(rows)?.let { range -> spanY.coerceIn(range) } ?: spanY
        val newSpanX = kindSpanX.coerceIn(1, minOf(columns, availableX))
        val newSpanY = kindSpanY.coerceIn(1, minOf(rows, availableY))
        val rect = CellRect(widget.x, widget.y, newSpanX, newSpanY)
        val others = occupiedOn(base, widget.page, exclude = HomeItemKey.Widget(appWidgetId))
        if (others.any { cell -> cell.overlaps(rect) }) return home
        val cardRow = widget.y + newSpanY
        val cardFollows = widget.page == 0 && widget.y + widget.spanY == base.mediaRow && cardRow < rows &&
            (!base.showMedia || others.none { cell -> cell.overlaps(CellRect(0, cardRow, spanX = columns)) })
        val mediaRow = if (cardFollows) cardRow else base.mediaRow
        if (!rectFitsPage(GridSpec.of(base.copy(mediaRow = mediaRow)), widget.page, rect)) return home
        val updatedWidget = widget.copy(
            spanX = newSpanX,
            spanY = newSpanY,
            heightDp = syncedHeightDp(newSpanY),
            shape = BuiltinWidgetShapes.sanitized(widget.shape, newSpanX, newSpanY),
        )
        val widgets = base.widgets.toMutableList().also { list -> list[index] = updatedWidget }
        return base.copy(widgets = widgets, mediaRow = mediaRow)
    }

    /**
     * The cells folder [folderId] would cover at [span] cells each way: from its own first cell when
     * they are free, else reaching back over the cells before or above it. Null when none of them has
     * room, and in the dock, where a folder is one slot.
     */
    fun folderRect(home: HomeSettings, folderId: String, span: Int): CellRect? {
        val key = HomeItemKey.Folder(folderId)
        val tile = home.tiles.orEmpty().firstOrNull { tile -> tileKey(tile) == key } ?: return null
        if (tile.page == HomeTile.DOCK_PAGE) return null
        val size = span.coerceIn(1, HomeTile.LARGE_FOLDER_SPAN)
        val spec = GridSpec.of(home)
        val others = occupiedOn(home, tile.page, exclude = key)
        val origins = (0 until size).flatMap { up -> (0 until size).map { back -> tile.x - back to tile.y - up } }
        return origins.map { (x, y) -> CellRect(x, y, size, size) }
            .firstOrNull { rect -> rectFitsPage(spec, tile.page, rect) && others.none { cell -> cell.overlaps(rect) } }
    }

    /** Resizes folder [folderId] to [span] cells each way, where [folderRect] finds room for it. */
    fun resizingFolder(home: HomeSettings, folderId: String, span: Int): HomeSettings {
        val base = home.normalized(emptyList())
        val rect = folderRect(base, folderId, span) ?: return home
        val tiles = base.tiles.orEmpty().map { tile ->
            if (tileKey(tile) == HomeItemKey.Folder(folderId)) tile.placedAt(GridPlacement(tile.page, rect)) else tile
        }
        return base.copy(tiles = tiles)
    }

    /**
     * Changes the grid to [columns] x [rows], keeping every item or returning [HomeResult.NoRoom].
     * A clock across the whole grid stays across it.
     */
    fun withGrid(home: HomeSettings, columns: Int, rows: Int): HomeResult {
        val base = home.normalized(emptyList())
        val newColumns = columns.coerceIn(HomeLayout.MIN_COLUMNS, HomeLayout.MAX_COLUMNS)
        val newRows = rows.coerceIn(HomeLayout.MIN_ROWS, HomeLayout.MAX_ROWS)
        val newLayout = base.layout.copy(columns = newColumns, rows = newRows)
        val mediaRow = base.mediaRow.coerceAtMost(newRows - 1)
        val spec = GridSpec(newColumns, newRows, mediaRow.takeIf { base.showMedia })
        var workingPages = base.pageCount.coerceIn(1, HomeSettings.MAX_PAGES)

        val sourceTiles = base.tiles
        val tiles = sourceTiles ?: emptyList()
        val adjustedWidgets = base.widgets.map { widget ->
            val isFullWidthClock = widget.builtinKind == BuiltinWidgetKind.Clock && widget.spanX == base.layout.columns
            val newSpanX = if (isFullWidthClock) newColumns else widget.spanX.coerceIn(1, newColumns)
            val newSpanY = widget.spanY.coerceIn(1, newRows)
            val heightDp = if (newSpanY != widget.spanY) {
                syncedHeightDp(newSpanY)
            } else {
                widget.heightDp.coerceIn(PlacedWidget.MIN_HEIGHT_DP, PlacedWidget.MAX_HEIGHT_DP)
            }
            widget.copy(
                spanX = newSpanX,
                spanY = newSpanY,
                heightDp = heightDp,
                shape = BuiltinWidgetShapes.sanitized(widget.shape, newSpanX, newSpanY),
            )
        }

        val occupied = mutableMapOf<Int, MutableList<CellRect>>()
        fun reserve(page: Int, rect: CellRect) {
            occupied.getOrPut(page) { mutableListOf() }.add(rect)
        }
        fun isFree(page: Int, rect: CellRect): Boolean = occupied[page].orEmpty().none { cell -> cell.overlaps(rect) }

        val placedTiles = arrayOfNulls<HomeTile>(tiles.size)
        val pendingTiles = mutableListOf<Int>()
        tiles.forEachIndexed { index, tile ->
            val rect = tile.rect
            if (rectFitsPage(spec, tile.page, rect) && isFree(tile.page, rect)) {
                reserve(tile.page, rect)
                placedTiles[index] = tile
            } else {
                pendingTiles += index
            }
        }

        val placedWidgets = arrayOfNulls<PlacedWidget>(adjustedWidgets.size)
        val pendingWidgets = mutableListOf<Int>()
        adjustedWidgets.forEachIndexed { index, widget ->
            val rect = CellRect(widget.x, widget.y, widget.spanX, widget.spanY)
            if (rectFitsPage(spec, widget.page, rect) && isFree(widget.page, rect)) {
                reserve(widget.page, rect)
                placedWidgets[index] = widget
            } else {
                pendingWidgets += index
            }
        }

        fun placeTile(preferredPage: Int, span: Int): GridPlacement? {
            if (preferredPage == HomeTile.DOCK_PAGE) {
                val dockRect = firstFreeSpot(spec, occupied[HomeTile.DOCK_PAGE].orEmpty().toSet(), HomeTile.DOCK_PAGE)
                if (dockRect != null) return GridPlacement(HomeTile.DOCK_PAGE, dockRect)
                for (page in 0 until workingPages) {
                    val rect = firstFreeSpot(spec, occupied[page].orEmpty().toSet(), page)
                    if (rect != null) return GridPlacement(page, rect)
                }
                if (workingPages < HomeSettings.MAX_PAGES) {
                    val page = workingPages
                    val rect = firstFreeSpot(spec, emptySet(), page)
                    if (rect != null) return GridPlacement(page, rect)
                }
                return null
            }
            for (page in candidatePages(preferredPage, workingPages)) {
                val rect = firstFreeSpot(spec, occupied[page].orEmpty().toSet(), page, span, span)
                if (rect != null) return GridPlacement(page, rect)
            }
            if (workingPages < HomeSettings.MAX_PAGES) {
                val page = workingPages
                val rect = firstFreeSpot(spec, emptySet(), page, span, span)
                if (rect != null) return GridPlacement(page, rect)
            }
            return null
        }

        fun placeWidget(preferredPage: Int, spanX: Int, spanY: Int): GridPlacement? {
            for (page in candidatePages(preferredPage, workingPages)) {
                val rect = firstFreeSpot(spec, occupied[page].orEmpty().toSet(), page, spanX, spanY)
                if (rect != null) return GridPlacement(page, rect)
            }
            if (workingPages < HomeSettings.MAX_PAGES) {
                val page = workingPages
                val rect = firstFreeSpot(spec, emptySet(), page, spanX, spanY)
                if (rect != null) return GridPlacement(page, rect)
            }
            return null
        }

        for (index in pendingTiles) {
            val tile = tiles[index]
            val placement = placeTile(tile.page, tile.spanX) ?: placeTile(tile.page, span = 1) ?: return HomeResult.NoRoom
            placedTiles[index] = tile.placedAt(placement)
            reserve(placement.page, placement.rect)
            if (placement.page >= 0) workingPages = maxOf(workingPages, placement.page + 1)
        }
        for (index in pendingWidgets) {
            val widget = adjustedWidgets[index]
            val placement = placeWidget(widget.page, widget.spanX, widget.spanY) ?: return HomeResult.NoRoom
            placedWidgets[index] = widget.copy(page = placement.page, x = placement.rect.x, y = placement.rect.y)
            reserve(placement.page, placement.rect)
            workingPages = maxOf(workingPages, placement.page + 1)
        }

        val resultTiles: List<HomeTile>? = if (sourceTiles == null) null else placedTiles.mapNotNull { tile -> tile }
        val result = base.copy(
            layout = newLayout,
            mediaRow = mediaRow,
            pageCount = workingPages.coerceIn(1, HomeSettings.MAX_PAGES),
            tiles = resultTiles,
            widgets = placedWidgets.mapNotNull { widget -> widget },
        )
        return HomeResult.Placed(result, page = 0, rect = CellRect(0, 0), addedPage = result.pageCount > base.pageCount)
    }

    /** Gives [appWidgetId] [shape], when that shape fits its span; an invalid shape stores Auto. */
    fun changingWidgetShape(home: HomeSettings, appWidgetId: Int, shape: WidgetShape): HomeSettings {
        val base = home.normalized(emptyList())
        val index = base.widgets.indexOfFirst { widget -> widget.appWidgetId == appWidgetId }
        if (index < 0) return home
        val widget = base.widgets[index]
        if (!widget.isBuiltin) return home
        val updated = widget.copy(shape = BuiltinWidgetShapes.sanitized(shape, widget.spanX, widget.spanY))
        if (updated == widget) return home
        val widgets = base.widgets.toMutableList().also { list -> list[index] = updated }
        return base.copy(widgets = widgets)
    }

    /** Cycles a built-in widget to its next face, following the clock setting when its face is Auto. */
    fun cyclingWidgetFace(home: HomeSettings, appWidgetId: Int): HomeSettings {
        val base = home.normalized(emptyList())
        val index = base.widgets.indexOfFirst { widget -> widget.appWidgetId == appWidgetId }
        if (index < 0) return home
        val widget = base.widgets[index]
        val next = BuiltinWidgetFaces.next(widget.builtinKind, widget.face, base.clockFace) ?: return home
        if (next == widget.face) return home
        val widgets = base.widgets.toMutableList().also { list -> list[index] = widget.copy(face = next) }
        return base.copy(widgets = widgets)
    }

    /** Chooses a face for [appWidgetId], if the kind shows that face. */
    fun changingWidgetFace(home: HomeSettings, appWidgetId: Int, face: WidgetFace): HomeSettings {
        val base = home.normalized(emptyList())
        val index = base.widgets.indexOfFirst { widget -> widget.appWidgetId == appWidgetId }
        if (index < 0) return home
        val widget = base.widgets[index]
        val allowed = widget.builtinKind?.let(BuiltinWidgetFaces::facesFor).orEmpty()
        if (face != WidgetFace.Auto && face !in allowed) return home
        // Picking the face already shown keeps an Auto clock following Home's clock.
        if (face == BuiltinWidgetFaces.effective(widget.builtinKind, widget.face, base.clockFace)) return home
        val updated = widget.copy(face = face)
        if (updated == widget) return home
        val widgets = base.widgets.toMutableList().also { list -> list[index] = updated }
        return base.copy(widgets = widgets)
    }

    /** Adds an empty page while fewer than [HomeSettings.MAX_PAGES] exist. */
    fun addingPage(home: HomeSettings): HomeSettings {
        val pages = home.pageCount.coerceIn(1, HomeSettings.MAX_PAGES)
        if (pages >= HomeSettings.MAX_PAGES) return home
        return home.copy(pageCount = pages + 1)
    }

    /** Removes [page] only when it is not page 0 and holds nothing, renumbering later pages. */
    fun removingEmptyPage(home: HomeSettings, page: Int): HomeSettings {
        val pageCount = home.pageCount.coerceIn(1, HomeSettings.MAX_PAGES)
        if (page <= 0 || page >= pageCount) return home
        if (home.tiles.orEmpty().any { tile -> tile.page == page }) return home
        if (home.widgets.any { widget -> widget.page == page }) return home
        val tiles = home.tiles?.map { tile -> if (tile.page > page) tile.copy(page = tile.page - 1) else tile }
        val widgets = home.widgets.map { widget -> if (widget.page > page) widget.copy(page = widget.page - 1) else widget }
        return home.copy(pageCount = pageCount - 1, tiles = tiles, widgets = widgets)
    }

    /**
     * True when [after] still holds every app (as a tile or a folder member) and every widget of
     * [before], each placed on a cell, with no two items on a page overlapping. A drop that would
     * break this is a bug, never a user intent, so the drag refuses it and the item stays put.
     */
    fun keepsEveryItem(before: HomeSettings, after: HomeSettings): Boolean {
        if (!after.appIds().containsAll(before.appIds())) return false
        val afterWidgets = after.widgets.map { widget -> widget.appWidgetId }.toSet()
        if (!afterWidgets.containsAll(before.widgets.map { widget -> widget.appWidgetId })) return false
        val unplacedBefore = before.unplacedCount()
        if (after.unplacedCount() > unplacedBefore) return false
        val pages = (after.tiles.orEmpty().map { tile -> tile.page } + after.widgets.map { widget -> widget.page }).toSet()
        return pages.none { page -> hasOverlap(after, page) }
    }

    /** [after] when it [keepsEveryItem] of [before], else [before] unchanged. */
    fun guardedDrop(before: HomeSettings, after: HomeSettings): HomeSettings =
        if (after === before || keepsEveryItem(before, after)) after else before

    /**
     * Puts a removed [tile] back: into its own cell or dock slot when that is still free, else
     * into the first free cells on any page, where a large folder shrinks only if none has room for
     * its size. Unchanged when the tile is already on Home or nothing has room.
     */
    fun restoringTile(home: HomeSettings, tile: HomeTile): HomeSettings {
        val key = tileKey(tile) ?: return home
        val tiles = home.tiles.orEmpty()
        if (findTileIndex(tiles, key) >= 0) return home
        val spec = GridSpec.of(home)
        val own = tile.rect
        val ownFree = rectFitsPage(spec, tile.page, own) && occupiedOn(home, tile.page).none { cell -> cell.overlaps(own) }
        if (ownFree) return home.copy(tiles = tiles + tile)
        if (tile.page == HomeTile.DOCK_PAGE) {
            firstFreeSpot(spec, occupiedOn(home, HomeTile.DOCK_PAGE), HomeTile.DOCK_PAGE)?.let { rect ->
                return home.copy(tiles = tiles + tile.placedAt(GridPlacement(tile.page, rect)))
            }
        }
        val preferredPage = tile.page.coerceAtLeast(0)
        val spot = firstFreePlacement(home, preferredPage, tile.spanX, tile.spanY)
            ?: firstFreePlacement(home, preferredPage, spanX = 1, spanY = 1)
            ?: return home
        return home.copy(
            tiles = tiles + tile.placedAt(spot),
            pageCount = maxOf(home.pageCount, spot.page + 1),
        )
    }

    /**
     * Puts [appId] back into [source], the folder tile as it was before the app was taken out: after
     * the members it used to follow. A folder that dissolved into its last app is made again around
     * that app, as large as it was while its cells are free, and with nothing left of it the app comes
     * back as a tile of its own. Unchanged when the app is already on Home or nothing has room.
     */
    fun restoringToFolder(home: HomeSettings, source: HomeTile, appId: String): HomeSettings {
        val folder = source.folder ?: return home
        if (findAppPage(home, appId) != null) return home
        val tiles = home.tiles.orEmpty()
        val folderIndex = findTileIndex(tiles, HomeItemKey.Folder(folder.id))
        val index = if (folderIndex >= 0) {
            folderIndex
        } else {
            tiles.indexOfFirst { tile -> tile.kind == TileKind.App && tile.appId in folder.appIds }
        }
        if (index < 0) return restoringTile(home, source.copy(kind = TileKind.App, appId = appId, folder = null, spanX = 1, spanY = 1))
        val tile = tiles[index]
        val current = tile.folder ?: folder.copy(appIds = listOfNotNull(tile.appId))
        val before = folder.appIds.takeWhile { member -> member != appId }
        val position = current.appIds.indexOfLast { member -> member in before } + 1
        val members = current.appIds.take(position) + appId + current.appIds.drop(position)
        val restored = tile.copy(kind = TileKind.Folder, appId = null, folder = current.copy(appIds = members))
        val whole = home.copy(tiles = tiles.toMutableList().also { list -> list[index] = restored })
        val wasDissolved = tile.kind == TileKind.App
        if (!wasDissolved || !source.isLargeFolder) return whole
        // Only from the cell it stands on: an undo never moves the tile somewhere it was not.
        val growsInPlace = folderRect(whole, folder.id, source.spanX)?.let { rect -> rect.x == tile.x && rect.y == tile.y } == true
        return if (growsInPlace) resizingFolder(whole, folder.id, source.spanX) else whole
    }

    /**
     * Adds a built-in widget of [kind] with a fresh negative id: at its default span where one is
     * free, trying [preferredPage] then the other pages; on each page it shrinks toward the kind's
     * minimum before moving on; a new page takes it at its default when no page has room.
     */
    fun addingBuiltin(home: HomeSettings, kind: BuiltinWidgetKind, preferredPage: Int = 0): HomeResult {
        val base = home.normalized(emptyList())
        val spec = BuiltinWidgetSpecs.of(kind)
        val columnRange = spec.columnRange(base.layout.columns)
        val rowRange = spec.rowRange(base.layout.rows)
        val defaultX = spec.default.columns.coerceIn(columnRange)
        val defaultY = spec.default.rows.coerceIn(rowRange)
        // Largest first, then widest, so a shrunken widget keeps as much of its shape as it can.
        val sizes = columnRange.filter { x -> x <= defaultX }
            .flatMap { x -> rowRange.filter { y -> y <= defaultY }.map { y -> x to y } }
            .sortedWith(compareByDescending<Pair<Int, Int>> { (x, y) -> x * y }.thenByDescending { (x, _) -> x })
        val widget = PlacedWidget(
            appWidgetId = PlacedWidget.nextBuiltinId(base.widgets),
            provider = PlacedWidget.builtinProvider(kind),
        )
        val gridSpec = GridSpec.of(base)
        val pageCount = base.pageCount.coerceIn(1, HomeSettings.MAX_PAGES)
        val preferred = preferredPage.coerceIn(0, HomeSettings.MAX_PAGES - 1)
        for (page in candidatePages(preferred, pageCount)) {
            val occupied = occupiedOn(base, page)
            for ((spanX, spanY) in sizes) {
                val rect = firstFreeSpot(gridSpec, occupied, page, spanX, spanY) ?: continue
                val placed = widget.copy(page = page, x = rect.x, y = rect.y, spanX = spanX, spanY = spanY, heightDp = syncedHeightDp(spanY))
                return HomeResult.Placed(base.copy(widgets = base.widgets + placed), page, rect)
            }
        }
        return addingWidget(base, widget.copy(spanX = defaultX, spanY = defaultY, heightDp = syncedHeightDp(defaultY)), preferred)
    }

    /**
     * Puts a removed [widget] back into its own cells when free, else the first rect that fits. A
     * built-in's id means nothing outside the launcher, so one whose id another built-in took
     * meanwhile comes back under a new id.
     */
    fun restoringWidget(home: HomeSettings, widget: PlacedWidget): HomeSettings {
        val holder = home.widgets.firstOrNull { placed -> placed.appWidgetId == widget.appWidgetId }
        if (holder != null && widget.isBuiltin && holder != widget) {
            return restoringWidget(home, widget.copy(appWidgetId = PlacedWidget.nextBuiltinId(home.widgets)))
        }
        if (holder != null) return home
        val spec = GridSpec.of(home)
        val own = CellRect(widget.x, widget.y, widget.spanX, widget.spanY)
        val ownFree = rectFitsPage(spec, widget.page, own) && occupiedOn(home, widget.page).none { cell -> cell.overlaps(own) }
        if (ownFree) return home.copy(widgets = home.widgets + widget)
        val spot = firstFreePlacement(home, widget.page.coerceAtLeast(0), widget.spanX, widget.spanY) ?: return home
        return home.copy(
            widgets = home.widgets + widget.copy(page = spot.page, x = spot.rect.x, y = spot.rect.y),
            pageCount = maxOf(home.pageCount, spot.page + 1),
        )
    }

    private fun firstFreePlacement(home: HomeSettings, preferredPage: Int, spanX: Int, spanY: Int): GridPlacement? {
        val spec = GridSpec.of(home)
        val pageCount = home.pageCount.coerceIn(1, HomeSettings.MAX_PAGES)
        for (page in candidatePages(preferredPage, pageCount)) {
            firstFreeSpot(spec, occupiedOn(home, page), page, spanX, spanY)?.let { rect -> return GridPlacement(page, rect) }
        }
        if (pageCount >= HomeSettings.MAX_PAGES) return null
        return firstFreeSpot(spec, emptySet(), pageCount, spanX, spanY)?.let { rect -> GridPlacement(pageCount, rect) }
    }

    private fun hasOverlap(home: HomeSettings, page: Int): Boolean {
        val rects = occupiedOn(home, page).toList() +
            // occupiedOn is a set, so two tiles on one cell collapse; count them separately.
            home.tiles.orEmpty().filter { tile -> tile.page == page }
                .groupBy { tile -> tile.x to tile.y }
                .filterValues { sameCell -> sameCell.size > 1 }
                .keys.map { (x, y) -> CellRect(x, y) }
        return rects.indices.any { i -> (i + 1 until rects.size).any { j -> rects[i].overlaps(rects[j]) } }
    }
}

private fun HomeSettings.appIds(): Set<String> = tiles.orEmpty().flatMap { tile ->
    when (tile.kind) {
        TileKind.App -> listOfNotNull(tile.appId?.takeIf { id -> id.isNotBlank() })
        TileKind.Folder -> tile.folder?.appIds.orEmpty()
    }
}.toSet()

private fun HomeSettings.unplacedCount(): Int =
    tiles.orEmpty().count { tile -> tile.page != HomeTile.DOCK_PAGE && (tile.page < 0 || tile.x < 0 || tile.y < 0) } +
        widgets.count { widget -> widget.page < 0 || widget.x < 0 || widget.y < 0 }

/**
 * Brings a stored home back into its invariants: legacy widgets and a missing dock seeded, layout
 * clamped, items kept on the grid without overlaps, and the header row clock of older builds
 * ([HomeSettings.showClock]) turned into a widget in that very row, once.
 */
internal fun HomeSettings.normalized(favoriteApps: List<String>): HomeSettings {
    val keptLayout = layout.clamped()
    val columns = keptLayout.columns
    val rows = keptLayout.rows
    val basePageCount = pageCount.coerceIn(1, HomeSettings.MAX_PAGES)
    val headerClock = if (showClock) headerClockWidget(widgets, columns) else null
    val keptMediaRow = if (showClock) HEADER_MEDIA_ROW else mediaRow.coerceIn(0, rows - 1)
    val spec = GridSpec(columns = columns, rows = rows, reservedRow = keptMediaRow.takeIf { showMedia })

    val shapedTiles = normalizeTiles(tiles ?: seededDock(favoriteApps, columns), columns)
    val shapedWidgets = normalizeWidgets(widgets, columns, rows)

    var workingPages = basePageCount
    shapedTiles.forEach { tile ->
        if (tile.page >= 0) workingPages = maxOf(workingPages, (tile.page + 1).coerceAtMost(HomeSettings.MAX_PAGES))
    }
    shapedWidgets.forEach { item ->
        if (!item.legacy) workingPages = maxOf(workingPages, (item.widget.page + 1).coerceAtMost(HomeSettings.MAX_PAGES))
    }

    val occupied = mutableMapOf<Int, MutableList<CellRect>>()
    fun reserve(page: Int, rect: CellRect) {
        occupied.getOrPut(page) { mutableListOf() }.add(rect)
    }
    fun isFree(page: Int, rect: CellRect): Boolean = occupied[page].orEmpty().none { cell -> cell.overlaps(rect) }
    // First, so nothing else can take the row the clock has always had.
    if (headerClock != null) reserve(headerClock.page, CellRect(headerClock.x, headerClock.y, headerClock.spanX, headerClock.spanY))

    val placedTiles = arrayOfNulls<HomeTile>(shapedTiles.size)
    val pendingTiles = mutableListOf<Int>()
    shapedTiles.forEachIndexed { index, tile ->
        val rect = tile.rect
        if (rectFitsPage(spec, tile.page, rect) && isFree(tile.page, rect)) {
            reserve(tile.page, rect)
            placedTiles[index] = tile
        } else {
            pendingTiles += index
        }
    }

    val placedWidgets = arrayOfNulls<PlacedWidget>(shapedWidgets.size)
    val pendingWidgets = mutableListOf<Int>()
    shapedWidgets.forEachIndexed { index, item ->
        val widget = item.widget
        val rect = CellRect(widget.x, widget.y, widget.spanX, widget.spanY)
        if (!item.legacy && rectFitsPage(spec, widget.page, rect) && isFree(widget.page, rect)) {
            reserve(widget.page, rect)
            placedWidgets[index] = widget
        } else {
            pendingWidgets += index
        }
    }

    fun placeTile(preferredPage: Int, span: Int): GridPlacement? {
        if (preferredPage == HomeTile.DOCK_PAGE) {
            val dockRect = HomeGrid.firstFreeSpot(spec, occupied[HomeTile.DOCK_PAGE].orEmpty().toSet(), HomeTile.DOCK_PAGE)
            if (dockRect != null) return GridPlacement(HomeTile.DOCK_PAGE, dockRect)
            for (page in 0 until workingPages) {
                val rect = HomeGrid.firstFreeSpot(spec, occupied[page].orEmpty().toSet(), page)
                if (rect != null) return GridPlacement(page, rect)
            }
            if (workingPages < HomeSettings.MAX_PAGES) {
                val page = workingPages
                val rect = HomeGrid.firstFreeSpot(spec, emptySet(), page)
                if (rect != null) return GridPlacement(page, rect)
            }
            return null
        }
        for (page in candidatePages(preferredPage, workingPages)) {
            val rect = HomeGrid.firstFreeSpot(spec, occupied[page].orEmpty().toSet(), page, span, span)
            if (rect != null) return GridPlacement(page, rect)
        }
        if (workingPages < HomeSettings.MAX_PAGES) {
            val page = workingPages
            val rect = HomeGrid.firstFreeSpot(spec, emptySet(), page, span, span)
            if (rect != null) return GridPlacement(page, rect)
        }
        return null
    }

    fun placeWidget(preferredPage: Int, spanX: Int, spanY: Int): GridPlacement? {
        for (page in candidatePages(preferredPage, workingPages)) {
            val rect = HomeGrid.firstFreeSpot(spec, occupied[page].orEmpty().toSet(), page, spanX, spanY)
            if (rect != null) return GridPlacement(page, rect)
        }
        if (workingPages < HomeSettings.MAX_PAGES) {
            val page = workingPages
            val rect = HomeGrid.firstFreeSpot(spec, emptySet(), page, spanX, spanY)
            if (rect != null) return GridPlacement(page, rect)
        }
        return null
    }

    for (index in pendingTiles) {
        val tile = shapedTiles[index]
        // A large folder keeps its size on another page before it gives it up to stay on Home.
        val placement = placeTile(tile.page, tile.spanX) ?: placeTile(tile.page, span = 1)
        if (placement == null) {
            placedTiles[index] = tile.copy(x = PlacedWidget.UNPLACED, y = PlacedWidget.UNPLACED)
            continue
        }
        placedTiles[index] = tile.placedAt(placement)
        reserve(placement.page, placement.rect)
        if (placement.page >= 0) workingPages = maxOf(workingPages, placement.page + 1)
    }
    for (index in pendingWidgets) {
        val item = shapedWidgets[index]
        val widget = item.widget
        val preferred = if (item.legacy) 0 else widget.page
        val placement = placeWidget(preferred, widget.spanX, widget.spanY)
        if (placement == null) {
            // A 1x1 widget at page 0 would look like an unmigrated legacy widget to the next read,
            // so keep a y marker that stops the legacy rule turning it full width.
            val looksLegacy = !item.legacy && widget.page == 0 && widget.spanX == 1 && widget.spanY == 1
            placedWidgets[index] = widget.copy(
                x = PlacedWidget.UNPLACED,
                y = if (looksLegacy) 0 else PlacedWidget.UNPLACED,
            )
            continue
        }
        placedWidgets[index] = widget.copy(page = placement.page, x = placement.rect.x, y = placement.rect.y)
        reserve(placement.page, placement.rect)
        workingPages = maxOf(workingPages, placement.page + 1)
    }

    return copy(
        showClock = false,
        mediaRow = keptMediaRow,
        layout = keptLayout,
        pageCount = workingPages.coerceIn(1, HomeSettings.MAX_PAGES),
        tiles = placedTiles.mapNotNull { tile -> tile },
        widgets = placedWidgets.mapNotNull { widget -> widget } + listOfNotNull(headerClock),
    )
}

private data class NormalizedWidget(val widget: PlacedWidget, val legacy: Boolean)

private fun normalizeTiles(source: List<HomeTile>, columns: Int): List<HomeTile> {
    val seenApps = mutableSetOf<String>()
    val result = mutableListOf<HomeTile>()
    for (tile in source) {
        val page = if (tile.page == HomeTile.DOCK_PAGE) HomeTile.DOCK_PAGE else tile.page.coerceIn(0, HomeSettings.MAX_PAGES - 1)
        when (tile.kind) {
            TileKind.App -> {
                val appId = tile.appId?.takeIf { id -> id.isNotBlank() } ?: continue
                if (!seenApps.add(appId)) continue
                result += tile.copy(page = page, appId = appId, folder = null, spanX = 1, spanY = 1)
            }
            TileKind.Folder -> {
                val folder = tile.folder ?: continue
                val keptIds = mutableListOf<String>()
                for (id in folder.appIds) {
                    if (id.isBlank()) continue
                    if (seenApps.add(id)) keptIds += id
                }
                when {
                    keptIds.isEmpty() -> Unit
                    keptIds.size == 1 -> {
                        result += tile.copy(kind = TileKind.App, page = page, appId = keptIds[0], folder = null, spanX = 1, spanY = 1)
                    }
                    else -> {
                        val title = folder.title?.trim()?.takeIf { value -> value.isNotEmpty() }
                        val isLarge = page != HomeTile.DOCK_PAGE && minOf(tile.spanX, tile.spanY) >= HomeTile.LARGE_FOLDER_SPAN
                        val span = if (isLarge) HomeTile.LARGE_FOLDER_SPAN else 1
                        result += tile.copy(
                            page = page,
                            appId = null,
                            folder = folder.copy(title = title, appIds = keptIds),
                            spanX = span,
                            spanY = span,
                        )
                    }
                }
            }
        }
    }
    return result
}

private fun normalizeWidgets(source: List<PlacedWidget>, columns: Int, rows: Int): List<NormalizedWidget> {
    val seenIds = mutableSetOf<Int>()
    return source.asSequence()
        .filter { widget -> widget.provider.isNotBlank() }
        .filter { widget -> seenIds.add(widget.appWidgetId) }
        .map { widget ->
            val heightDp = widget.heightDp.coerceIn(PlacedWidget.MIN_HEIGHT_DP, PlacedWidget.MAX_HEIGHT_DP)
            val legacy = widget.x == PlacedWidget.UNPLACED &&
                widget.y == PlacedWidget.UNPLACED &&
                widget.page == 0 &&
                widget.spanX == 1 &&
                widget.spanY == 1
            if (legacy) {
                NormalizedWidget(
                    widget = widget.copy(
                        heightDp = heightDp,
                        page = 0,
                        x = PlacedWidget.UNPLACED,
                        y = PlacedWidget.UNPLACED,
                        spanX = columns,
                        spanY = legacyRows(heightDp, rows),
                        shape = BuiltinWidgetShapes.sanitized(widget.shape, columns, legacyRows(heightDp, rows)),
                    ),
                    legacy = true,
                )
            } else {
                val spanX = widget.spanX.coerceIn(1, columns)
                val spanY = widget.spanY.coerceIn(1, rows)
                NormalizedWidget(
                    widget = widget.copy(
                        heightDp = heightDp,
                        page = widget.page.coerceIn(0, HomeSettings.MAX_PAGES - 1),
                        spanX = spanX,
                        spanY = spanY,
                        shape = BuiltinWidgetShapes.sanitized(widget.shape, spanX, spanY),
                    ),
                    legacy = false,
                )
            }
        }
        .toList()
}

/** The cells this tile covers. */
internal val HomeTile.rect: CellRect get() = CellRect(x, y, spanX, spanY)

private fun HomeTile.placedAt(placement: GridPlacement): HomeTile = with(placement.rect) {
    copy(page = placement.page, x = x, y = y, spanX = spanX, spanY = spanY)
}

internal fun CellRect.overlaps(other: CellRect): Boolean =
    x < other.x + other.spanX &&
        other.x < x + spanX &&
        y < other.y + other.spanY &&
        other.y < y + spanY

/** True while [key] is on a page or in the dock; an app inside a folder is not an item of its own. */
internal fun HomeSettings.holds(key: HomeItemKey): Boolean = when (key) {
    is HomeItemKey.Widget -> widgets.any { widget -> widget.appWidgetId == key.appWidgetId }
    is HomeItemKey.App, is HomeItemKey.Folder -> tiles.orEmpty().any { tile -> tileKey(tile) == key }
}

/** True while [key] is on Home in any way: [holds] it, or it is an app inside a folder. */
internal fun HomeSettings.shows(key: HomeItemKey): Boolean =
    holds(key) || (key is HomeItemKey.App && findAppPage(this, key.appId) != null)

internal fun tileKey(tile: HomeTile): HomeItemKey? = when (tile.kind) {
    TileKind.App -> tile.appId?.takeIf { id -> id.isNotBlank() }?.let { id -> HomeItemKey.App(id) }
    TileKind.Folder -> tile.folder?.let { folder -> HomeItemKey.Folder(folder.id) }
}

private fun findTileIndex(tiles: List<HomeTile>, key: HomeItemKey): Int = when (key) {
    is HomeItemKey.App -> tiles.indexOfFirst { tile -> tile.kind == TileKind.App && tile.appId == key.appId }
    is HomeItemKey.Folder -> tiles.indexOfFirst { tile -> tile.kind == TileKind.Folder && tile.folder?.id == key.folderId }
    is HomeItemKey.Widget -> -1
}

private fun findAppPage(home: HomeSettings, appId: String): Int? {
    home.tiles.orEmpty().forEach { tile ->
        val holds = when (tile.kind) {
            TileKind.App -> tile.appId == appId
            TileKind.Folder -> tile.folder?.appIds?.contains(appId) == true
        }
        if (holds) return tile.page
    }
    return null
}

internal fun rectFitsPage(spec: GridSpec, page: Int, rect: CellRect): Boolean {
    if (rect.spanX < 1 || rect.spanY < 1) return false
    if (page == HomeTile.DOCK_PAGE) {
        return rect.y == 0 && rect.spanY == 1 && rect.x >= 0 && rect.x + rect.spanX <= spec.columns
    }
    if (page !in 0 until HomeSettings.MAX_PAGES) return false
    return rect.x >= 0 && rect.x + rect.spanX <= spec.columns && spec.takesRows(page, rect.y, rect.spanY)
}

internal fun occupiedOn(home: HomeSettings, page: Int, exclude: HomeItemKey? = null): Set<CellRect> = buildSet {
    home.tiles.orEmpty().forEach { tile ->
        if (tile.page != page) return@forEach
        val key = tileKey(tile) ?: return@forEach
        if (key == exclude) return@forEach
        add(tile.rect)
    }
    if (page != HomeTile.DOCK_PAGE) {
        home.widgets.forEach { widget ->
            if (widget.page != page) return@forEach
            if (HomeItemKey.Widget(widget.appWidgetId) == exclude) return@forEach
            add(CellRect(widget.x, widget.y, widget.spanX, widget.spanY))
        }
    }
}

private fun candidatePages(preferred: Int, pageCount: Int): List<Int> {
    val start = preferred.coerceIn(0, HomeSettings.MAX_PAGES - 1)
    return buildList {
        if (start < pageCount) add(start)
        for (page in start + 1 until pageCount) add(page)
        for (page in 0 until minOf(start, pageCount)) add(page)
    }
}
