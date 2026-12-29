package com.vijayabaskar.nlauncher.ui.home

import com.vijayabaskar.nlauncher.apps.parseShortcutTileId
import com.vijayabaskar.nlauncher.homegrid.CellRect
import com.vijayabaskar.nlauncher.homegrid.HomeReflow
import com.vijayabaskar.nlauncher.homegrid.HomeGrid
import com.vijayabaskar.nlauncher.homegrid.HomeItemKey
import com.vijayabaskar.nlauncher.homegrid.overlaps
import com.vijayabaskar.nlauncher.homegrid.rect
import com.vijayabaskar.nlauncher.homegrid.tileKey
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.HomeTile
import java.util.UUID
import kotlin.math.floor
import kotlin.math.roundToInt

/*
 * The decisions behind dragging tiles and widgets on Home, as plain Kotlin with no Android or
 * Compose imports, so they run in JVM tests.
 */

/** The actions the drag bar offers while an app tile is dragged. */
internal enum class DragBarAction { Remove, AppInfo, Uninstall }

/** Where a drag at a point lands. A bar action beats the dock, which beats a page cell. */
internal sealed interface DropTarget {
    data object None : DropTarget
    data class Bar(val action: DragBarAction) : DropTarget
    data class Dock(val slot: Int) : DropTarget
    data class Cell(val page: Int, val x: Int, val y: Int) : DropTarget
}

/** One grid cell on a page. */
internal data class GridCell(val x: Int, val y: Int)

/**
 * The cell at ([x], [y]) in page coordinates: [columns] x [rows] cells of [cellWidth] x
 * [cellHeight] with [gap] between them, starting at ([left], [top]). Uses floor division, edges
 * inclusive, and null outside the grid.
 */
internal fun cellAt(
    x: Float,
    y: Float,
    left: Float,
    top: Float,
    cellWidth: Float,
    cellHeight: Float,
    gap: Float,
    columns: Int,
    rows: Int,
): GridCell? {
    if (columns <= 0 || rows <= 0 || cellWidth <= 0f || cellHeight <= 0f || gap < 0f) return null
    val right = gridRight(left, cellWidth, gap, columns)
    val bottom = top + rows * cellHeight + (rows - 1) * gap
    if (x < left || x > right || y < top || y > bottom) return null
    val column = floor((x - left) / (cellWidth + gap)).toInt().coerceIn(0, columns - 1)
    val row = floor((y - top) / (cellHeight + gap)).toInt().coerceIn(0, rows - 1)
    return GridCell(column, row)
}

/** The grid's last pixel across. One sum for every caller: two that round apart lose a drop on the edge itself. */
private fun gridRight(left: Float, cellWidth: Float, gap: Float, columns: Int): Float =
    left + columns * cellWidth + (columns - 1) * gap

/** One hit area of the drag bar, in the same pixel coordinates as the drag position. */
internal data class BarHit(
    val action: DragBarAction,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

/**
 * Where the drag bar, dock and current page are, in pixels. The dock is one row of [dockSlots]
 * slots [cellWidth] wide and [dockHeight] tall, starting at ([dockLeft], [dockTop]) and spaced
 * [dockCellPitch] apart. Page 0's [reservedRow] belongs to the media card, so nothing drops there.
 */
internal data class DropLayout(
    val barHits: List<BarHit> = emptyList(),
    val dockLeft: Float = 0f,
    val dockTop: Float = 0f,
    val dockCellPitch: Float = 0f,
    val dockSlots: Int = 0,
    val dockHeight: Float = 0f,
    val page: Int = 0,
    val pageLeft: Float = 0f,
    val pageTop: Float = 0f,
    val cellWidth: Float = 0f,
    /** The width of one dock slot; defaults to a cell so older geometry stays identical. */
    val dockSlotWidth: Float = cellWidth,
    val cellHeight: Float = 0f,
    val gap: Float = 0f,
    val columns: Int = 0,
    val rows: Int = 0,
    val reservedRow: Int? = null,
)

internal object DropRules {
    /**
     * Where a drag at ([x], [y]) lands: a bar action wins over the dock, the dock over a page
     * cell, and outside all of them is [DropTarget.None]. The far edges of each hit area are
     * inclusive.
     */
    fun targetAt(x: Float, y: Float, layout: DropLayout): DropTarget = barAt(x, y, layout) ?: surfaceAt(x, y, layout)

    /** The dock slot or page cell at a point, whatever the drag bar covers. */
    private fun surfaceAt(x: Float, y: Float, layout: DropLayout): DropTarget {
        dockSlotAt(x, y, layout)?.let { slot -> return DropTarget.Dock(slot) }
        val cell = cellAt(
            x = x,
            y = y,
            left = layout.pageLeft,
            top = layout.pageTop,
            cellWidth = layout.cellWidth,
            cellHeight = layout.cellHeight,
            gap = layout.gap,
            columns = layout.columns,
            rows = layout.rows,
        ) ?: return DropTarget.None
        if (layout.page == 0 && cell.y == layout.reservedRow) return DropTarget.None
        return DropTarget.Cell(layout.page, cell.x, cell.y)
    }

    /**
     * Where a held item lands. The finger at ([fingerX], [fingerY]) picks a bar action, as for a
     * button; the item itself, centred at ([centerX], [centerY]), picks the dock slot or the
     * [spanX] x [spanY] cells it is nearest to, so the preview is always under the item and not
     * under the finger, which may hold it by a corner.
     */
    fun targetFor(
        fingerX: Float,
        fingerY: Float,
        centerX: Float,
        centerY: Float,
        spanX: Int,
        spanY: Int,
        layout: DropLayout,
    ): DropTarget {
        barAt(fingerX, fingerY, layout)?.let { bar -> return bar }
        // The side margins belong to the column beside them: an item held at the edge to turn the
        // page has its middle there.
        val pageRight = gridRight(layout.pageLeft, layout.cellWidth, layout.gap, layout.columns)
        val besideColumn = centerX.coerceAtMost(pageRight).coerceAtLeast(layout.pageLeft)
        return when (val under = surfaceAt(besideColumn, centerY, layout)) {
            DropTarget.None, is DropTarget.Bar -> under
            is DropTarget.Dock -> DropTarget.Dock(
                nearestIndex(centerX - layout.dockLeft - layout.dockSlotWidth / 2f, layout.dockCellPitch, layout.dockSlots),
            )
            is DropTarget.Cell -> {
                if (spanX > layout.columns || spanY > layout.rows) return DropTarget.None
                val pitchX = layout.cellWidth + layout.gap
                val pitchY = layout.cellHeight + layout.gap
                val firstCellX = centerX - layout.pageLeft - (spanX * pitchX - layout.gap) / 2f
                val firstCellY = centerY - layout.pageTop - (spanY * pitchY - layout.gap) / 2f
                val y = nearestIndex(firstCellY, pitchY, layout.rows - spanY + 1)
                if (layout.page == 0 && layout.reservedRow != null && layout.reservedRow in y until y + spanY) return DropTarget.None
                DropTarget.Cell(layout.page, nearestIndex(firstCellX, pitchX, layout.columns - spanX + 1), y)
            }
        }
    }

    private fun barAt(x: Float, y: Float, layout: DropLayout): DropTarget.Bar? = layout.barHits
        .firstOrNull { hit -> x >= hit.left && x <= hit.right && y >= hit.top && y <= hit.bottom }
        ?.let { hit -> DropTarget.Bar(hit.action) }

    private fun nearestIndex(offset: Float, pitch: Float, count: Int): Int =
        (offset / pitch).roundToInt().coerceIn(0, count - 1)

    private fun dockSlotAt(x: Float, y: Float, layout: DropLayout): Int? {
        if (layout.dockSlots <= 0 || layout.dockCellPitch <= 0f) return null
        if (layout.cellWidth <= 0f || layout.dockHeight <= 0f) return null
        if (y < layout.dockTop || y > layout.dockTop + layout.dockHeight) return null
        val dockRight = layout.dockLeft + (layout.dockSlots - 1) * layout.dockCellPitch + layout.dockSlotWidth
        if (x < layout.dockLeft || x > dockRight) return null
        return floor((x - layout.dockLeft) / layout.dockCellPitch).toInt().coerceIn(0, layout.dockSlots - 1)
    }
}

/** What letting go would do. The preview, the haptics and the drop itself all ask [dropOutcome]. */
internal sealed interface DropOutcome {
    /** The item is over its own place, or over the folder it came from: it only goes back. */
    data object PutBack : DropOutcome

    /** Nothing here takes the item. */
    data object Refused : DropOutcome

    /** The drop is written. [joins] is the app it makes a folder with, or the folder it goes into. */
    data class Accepted(val joins: HomeItemKey? = null) : DropOutcome
}

/**
 * What a drop of [key], or of a member of folder [fromFolderId], on [target] would do to [home]. A
 * tile that is not [drawn], such as a hidden app's, leaves its cell looking empty, so it takes a drop
 * like an empty one.
 */
internal fun dropOutcome(
    home: HomeSettings,
    key: HomeItemKey,
    fromFolderId: String?,
    target: DropTarget,
    drawn: (HomeTile) -> Boolean = { true },
): DropOutcome {
    val under = (target as? DropTarget.Cell)?.let { cell -> home.tileAt(cell, except = key) }?.takeIf(drawn)?.let(::tileKey)
    val ownPlace = if (fromFolderId != null) under == HomeItemKey.Folder(fromFolderId) else isDropOnSource(home, key, target)
    if (ownPlace) return DropOutcome.PutBack
    // Only an app that can make or join a folder announces a join; every other item over a
    // covered cell reflows it out of the way.
    val joins = when {
        under == null -> null
        key !is HomeItemKey.App -> null
        parseShortcutTileId(key.appId) != null -> null
        under is HomeItemKey.App && parseShortcutTileId(under.appId) != null -> null
        else -> under
    }
    return when {
        homeAfterDrop(home, key, fromFolderId, target, drawn = drawn) == home -> DropOutcome.Refused
        else -> DropOutcome.Accepted(joins = joins)
    }
}

/**
 * [home] after dropping [key] on [target]: on a tile it makes a folder named [newFolderId] or joins
 * one, on a free cell or dock slot it moves there. A tile that is not [drawn] makes way and takes the
 * nearest free cell instead. Anything else, and any result that would lose an item, returns [home] itself.
 */
internal fun homeAfterDrop(
    home: HomeSettings,
    key: HomeItemKey,
    fromFolderId: String?,
    target: DropTarget,
    newFolderId: String = UUID.randomUUID().toString(),
    drawn: (HomeTile) -> Boolean = { true },
): HomeSettings {
    val aside = home.tilesUnder(key, target).filterNot(drawn)
    if (aside.isNotEmpty()) {
        val cleared = home.copy(tiles = home.tiles.orEmpty() - aside.toSet())
        val moved = homeAfterDrop(cleared, key, fromFolderId, target, newFolderId)
        return if (moved == cleared) home else HomeGrid.guardedDrop(home, aside.fold(moved, HomeGrid::restoringTile))
    }
    val under = (target as? DropTarget.Cell)?.let { cell -> home.tileAt(cell, except = key) }?.let(::tileKey)
    val joined = if (target is DropTarget.Cell && under != null && key !is HomeItemKey.Widget) {
        HomeGrid.droppingOnTile(home, key, under, newFolderId)
    } else {
        home
    }
    val after = when {
        fromFolderId != null -> {
            val member = key as? HomeItemKey.App
            when {
                member == null -> home
                target is DropTarget.Cell && under != null ->
                    dropFromFolder(home, fromFolderId, member.appId, target, under, newFolderId)
                target is DropTarget.Cell -> HomeReflow.drop(
                    home = home,
                    key = key,
                    fromFolderId = fromFolderId,
                    page = target.page,
                    target = CellRect(target.x, target.y, 1, 1),
                ) ?: home
                target is DropTarget.Dock -> dropFromFolder(home, fromFolderId, member.appId, target, under, newFolderId)
                else -> home
            }
        }
        isDropOnSource(home, key, target) -> home
        joined != home -> joined
        target is DropTarget.Dock -> HomeGrid.moving(home, key, HomeTile.DOCK_PAGE, target.slot, 0)
        target is DropTarget.Cell -> {
            val (spanX, spanY) = home.spanOf(key)
            HomeReflow.drop(home, key, null, target.page, CellRect(target.x, target.y, spanX, spanY)) ?: home
        }
        else -> home
    }
    return HomeGrid.guardedDrop(home, after)
}

/** The tile over [cell], other than [except] itself: a large folder may move onto its own cells. */
private fun HomeSettings.tileAt(cell: DropTarget.Cell, except: HomeItemKey): HomeTile? = tiles.orEmpty()
    .firstOrNull { tile -> tile.page == cell.page && tile.rect.overlaps(CellRect(cell.x, cell.y)) && tileKey(tile) != except }

/** The tiles, other than [key]'s own, in the cells or dock slot [key] would cover on [target]. */
private fun HomeSettings.tilesUnder(key: HomeItemKey, target: DropTarget): List<HomeTile> {
    val (page, covered) = when (target) {
        is DropTarget.Cell -> {
            val (spanX, spanY) = spanOf(key)
            target.page to CellRect(target.x, target.y, spanX, spanY)
        }
        is DropTarget.Dock -> HomeTile.DOCK_PAGE to CellRect(target.slot, 0)
        else -> return emptyList()
    }
    return tiles.orEmpty().filter { tile -> tile.page == page && tile.rect.overlaps(covered) && tileKey(tile) != key }
}

/** How many cells [key] covers across and down on a page. One each for an item that is not placed, such as a folder's member. */
internal fun HomeSettings.spanOf(key: HomeItemKey): Pair<Int, Int> = when (key) {
    is HomeItemKey.Widget -> widgets.firstOrNull { widget -> widget.appWidgetId == key.appWidgetId }?.let { widget -> widget.spanX to widget.spanY }
    else -> tiles.orEmpty().firstOrNull { tile -> tileKey(tile) == key }?.let { tile -> tile.spanX to tile.spanY }
} ?: (1 to 1)

/** A page flip asked for by dwelling in an edge band. */
internal enum class EdgeFlip { Previous, Next }

/**
 * Decides when holding a drag in a side band flips the page: [bandWidth] wide at each edge of a
 * surface [width] pixels wide, after [dwellMs] of dwelling, re-armed once the drag leaves the
 * band by [rearmDistance] or the flip ends. With no finite [width] the right band never arms.
 */
internal class EdgeFlipRules(
    private val bandWidth: Float,
    private val dwellMs: Long = 500L,
    private val rearmDistance: Float = 8f,
    private val width: Float = Float.POSITIVE_INFINITY,
) {
    private var armedFlip: EdgeFlip? = null
    private var armedAtMs = 0L
    private var fired = false

    /**
     * Feeds the drag position [x] on [page] of [pageCount] committed pages. [hasPendingPage] is
     * true while the empty page past the last one is already showing. Returns the flip to run,
     * or null.
     */
    fun onDrag(x: Float, page: Int, pageCount: Int, hasPendingPage: Boolean, nowMs: Long): EdgeFlip? {
        val inLeftBand = x <= bandWidth
        val inRightBand = width.isFinite() && x >= width - bandWidth
        val insideLeftRearm = x < bandWidth + rearmDistance
        val insideRightRearm = width.isFinite() && x > width - bandWidth - rearmDistance
        val band = when {
            inLeftBand -> EdgeFlip.Previous
            inRightBand -> EdgeFlip.Next
            armedFlip == EdgeFlip.Previous && insideLeftRearm -> EdgeFlip.Previous
            armedFlip == EdgeFlip.Next && insideRightRearm -> EdgeFlip.Next
            else -> null
        }
        if (band == null || !canFlip(band, page, pageCount, hasPendingPage)) {
            clear()
            return null
        }
        if (band != armedFlip) {
            armedFlip = band
            armedAtMs = nowMs
            fired = false
            return null
        }
        if (fired || nowMs - armedAtMs < dwellMs) return null
        fired = true
        return band
    }

    /** The drag left the screen or lifted. */
    fun onEnd() = clear()

    /** The flip finished or was cancelled; the bands can arm again. */
    fun onFlipEnded() = clear()

    private fun canFlip(flip: EdgeFlip, page: Int, pageCount: Int, hasPendingPage: Boolean): Boolean = when (flip) {
        EdgeFlip.Previous -> page > 0
        EdgeFlip.Next -> page < pageCount - 1 || (page == pageCount - 1 && !hasPendingPage)
    }

    private fun clear() {
        armedFlip = null
        armedAtMs = 0L
        fired = false
    }
}

internal object ResizeRules {
    /**
     * The span a resize becomes after dragging [deltaCells] cells in one axis: rounded at half a
     * cell, then clamped to [spans].
     */
    fun spanFor(startSpan: Int, deltaCells: Float, spans: IntRange): Int = (startSpan + deltaCells).roundToInt().coerceIn(spans)

    /** [spans] cut to the [room] cells left on the grid, which wins over a minimum larger than it. */
    fun spansWithin(spans: IntRange, room: Int): IntRange {
        val most = room.coerceAtLeast(1)
        return spans.first.coerceIn(1, most)..spans.last.coerceIn(1, most)
    }

    /**
     * Where the resize frame's Done pill goes, so it never covers the widget: [gap] above it,
     * or below it and its bottom handle's [handleReach] when there is no room above. When the
     * widget fills the page it stays at the top, on screen. All values are in one unit.
     */
    fun donePillTop(
        widgetTop: Float,
        widgetBottom: Float,
        handleReach: Float,
        pillHeight: Float,
        gap: Float,
        areaHeight: Float,
    ): Float {
        val above = widgetTop - gap - pillHeight
        if (above >= 0f) return above
        val below = widgetBottom + handleReach + gap
        if (below + pillHeight <= areaHeight) return below
        return 0f
    }

    /** The Done pill's start: lined up with the widget, pulled back so it ends on screen. */
    fun donePillStart(widgetStart: Float, pillWidth: Float, areaWidth: Float): Float =
        widgetStart.coerceIn(0f, (areaWidth - pillWidth).coerceAtLeast(0f))
}

/**
 * Guards one drag: the first pointer owns it, a second finger is ignored, cancel restores the
 * pre-drag state, and a drop commits at most one mutation.
 */
internal class DragLifecycle<T>(initial: T) {
    var value: T = initial
        private set

    var isDragging: Boolean = false
        private set

    private var owner: Any? = null
    private var valueAtDown: T = initial

    /** A finger went down; true only for the first pointer while idle. */
    fun onDown(pointerId: Any): Boolean {
        if (isDragging) return false
        owner = pointerId
        valueAtDown = value
        isDragging = true
        return true
    }

    /** Tracks the dragged value without committing it. */
    fun onMove(pointerId: Any, next: T) {
        if (!isDragging || pointerId != owner) return
        value = next
    }

    /** The finger lifted; runs [commit] once for the owning pointer. */
    fun onDrop(pointerId: Any, commit: (T) -> Unit): Boolean {
        if (!isDragging || pointerId != owner) return false
        val dropped = value
        owner = null
        isDragging = false
        commit(dropped)
        return true
    }

    /** The drag was cancelled; restores the value from before [onDown]. */
    fun onCancel(pointerId: Any): Boolean {
        if (!isDragging || pointerId != owner) return false
        value = valueAtDown
        owner = null
        isDragging = false
        return true
    }
}

/** The page area's unscaled window bounds and the grid's side inset, in pixels. */
internal data class PageFrame(
    val left: Float = 0f,
    val top: Float = 0f,
    val width: Float = 0f,
    val height: Float = 0f,
    val padH: Float = 0f,
)

/** The grid's unscaled cells, in pixels. */
internal data class PageCells(
    val cellWidth: Float = 0f,
    val cellHeight: Float = 0f,
    val gap: Float = 0f,
    val columns: Int = 0,
    val rows: Int = 0,
    val reservedRow: Int? = null,
)

/** Where the grid's first cell starts and how big cells are once the page is zoomed. */
internal data class ScaledPageGrid(
    val left: Float,
    val top: Float,
    val cellWidth: Float,
    val cellHeight: Float,
    val gap: Float,
)

/**
 * The grid of [frame] and [cells] seen through a [scale] about the page's centre, as edit mode
 * draws it, so a drop lands on the cell under the finger at any zoom.
 */
internal fun scaledPageGrid(frame: PageFrame, cells: PageCells, scale: Float): ScaledPageGrid {
    val centerX = frame.left + frame.width / 2f
    val centerY = frame.top + frame.height / 2f
    return ScaledPageGrid(
        left = centerX + (frame.left + frame.padH - centerX) * scale,
        top = centerY + (frame.top - centerY) * scale,
        cellWidth = cells.cellWidth * scale,
        cellHeight = cells.cellHeight * scale,
        gap = cells.gap * scale,
    )
}
