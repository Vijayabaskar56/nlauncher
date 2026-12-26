package com.vijayabaskar.nlauncher.ui.settings

import com.vijayabaskar.nlauncher.homegrid.HomeGrid
import com.vijayabaskar.nlauncher.settings.BuiltinWidgetKind
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.settings.TileKind

/** How many tiles the Appearance preview shows in its row. */
internal const val APPEARANCE_PREVIEW_TILES = 4

/** The widgets on Home's first page, inside its grid. */
internal fun firstPageWidgets(home: HomeSettings): List<PlacedWidget> = home.widgets.filter { widget ->
    widget.page == 0 && widget.x in 0 until home.layout.columns && widget.y in 0 until home.layout.rows
}

/** The tiles on [page] that its grid has a cell for. */
internal fun previewTiles(home: HomeSettings, page: Int): List<HomeTile> = home.tiles.orEmpty().filter { tile ->
    tile.page == page && tile.x in 0 until home.layout.columns && (page == HomeTile.DOCK_PAGE || tile.y in 0 until home.layout.rows)
}

/**
 * The row where the preview draws a clock that is not on Home, so that the clock's settings still show
 * what they do: the first page's topmost empty row. Null when the page has a clock, or no empty row.
 */
internal fun standInClockRow(home: HomeSettings): Int? {
    if (firstPageWidgets(home).any { widget -> widget.builtinKind == BuiltinWidgetKind.Clock }) return null
    val taken = buildSet {
        HomeGrid.reservedRow(home)?.let(::add)
        previewTiles(home, page = 0).forEach { tile -> add(tile.y) }
        firstPageWidgets(home).forEach { widget -> addAll(widget.y until widget.y + widget.spanY) }
    }
    return (0 until home.layout.rows).firstOrNull { row -> row !in taken }
}

/**
 * Home's tiles in the order the Appearance preview wants them: a folder first, since only a folder's
 * corners follow the corner radius, then apps from the dock and the first page.
 */
internal fun appearancePreviewOrder(home: HomeSettings): List<HomeTile> {
    val tiles = previewTiles(home, HomeTile.DOCK_PAGE).sortedBy { tile -> tile.x } +
        previewTiles(home, page = 0).sortedWith(compareBy({ tile -> tile.y }, { tile -> tile.x }))
    val folder = tiles.firstOrNull { tile -> tile.kind == TileKind.Folder }
    return listOfNotNull(folder) + tiles.filter { tile -> tile.kind == TileKind.App }
}
