package com.vijayabaskar.nlauncher.homegrid

import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.settings.PlacedWidget

/*
 * The rules of the home grid as plain Kotlin, so they run in JVM tests. F0 holds the signatures
 * and identity stubs; WP-A fills the rules in.
 */

/** The cells a home page offers: [columns] wide, [rows] tall; page 0 starts below [headerRows]. */
data class GridSpec(
    val columns: Int,
    val rows: Int,
    val headerRows: Int,
) {
    fun rowsOn(page: Int): IntRange = if (page == 0) headerRows until rows else 0 until rows

    companion object {
        fun of(home: HomeSettings): GridSpec = GridSpec(
            columns = home.layout.columns,
            rows = home.layout.rows,
            headerRows = HomeGrid.headerRows(home),
        )
    }
}

/** A rectangle of home cells; [spanX] and [spanY] are 1 for a tile. */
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
    /** The header rows page 0 reserves: one for the clock and one for the media card. */
    fun headerRows(home: HomeSettings): Int = (if (home.showClock) 1 else 0) + (if (home.showMedia) 1 else 0)

    /** Every item on [page], in the order the grid puts them. Stub in F0. */
    fun occupants(home: HomeSettings, page: Int): List<GridOccupant> = emptyList()

    /**
     * The first free [spanX] x [spanY] rectangle on [page] in row-major order, or null when none
     * fits. Stub in F0.
     */
    fun firstFreeSpot(
        spec: GridSpec,
        occupied: Set<CellRect>,
        page: Int,
        spanX: Int = 1,
        spanY: Int = 1,
    ): CellRect? = null

    /** Adds [appId] as an app tile, trying [preferredPage] then the other pages. Stub in F0. */
    fun addingApp(home: HomeSettings, appId: String, preferredPage: Int = 0): HomeResult = HomeResult.NoRoom

    /** Adds [widget] at its spans, trying [preferredPage] then the other pages. Stub in F0. */
    fun addingWidget(home: HomeSettings, widget: PlacedWidget, preferredPage: Int = 0): HomeResult = HomeResult.NoRoom

    /** Moves the item named by [key] to ([page], [x], [y]), or leaves [home] unchanged. Stub in F0. */
    fun moving(home: HomeSettings, key: HomeItemKey, page: Int, x: Int, y: Int): HomeSettings = home

    /**
     * Drops [dragged] on the tile named by [target]: app on app makes a folder in the target's
     * cell, app on folder appends a member, anything else leaves [home] unchanged. Stub in F0.
     */
    fun droppingOnTile(home: HomeSettings, dragged: HomeItemKey, target: HomeItemKey): HomeSettings = home

    /** Removes the tile or widget named by [key]; apps stay searchable. Stub in F0. */
    fun removing(home: HomeSettings, key: HomeItemKey): HomeSettings = home

    /** Takes [appId] out of folder [folderId], dissolving a folder left with one member. Stub in F0. */
    fun removingFromFolder(home: HomeSettings, folderId: String, appId: String): HomeSettings = home

    /** Sets the folder's title; null or blank shows "Folder". Stub in F0. */
    fun renamingFolder(home: HomeSettings, folderId: String, title: String?): HomeSettings = home

    /** Resizes [appWidgetId] to the new spans, clamping and syncing heightDp. Stub in F0. */
    fun resizingWidget(home: HomeSettings, appWidgetId: Int, spanX: Int, spanY: Int): HomeSettings = home

    /** Changes the grid to [columns] x [rows], keeping every item or returning [HomeResult.NoRoom]. Stub in F0. */
    fun withGrid(home: HomeSettings, columns: Int, rows: Int): HomeResult = HomeResult.NoRoom

    /** Adds an empty page while fewer than [HomeSettings.MAX_PAGES] exist. Stub in F0. */
    fun addingPage(home: HomeSettings): HomeSettings = home

    /** Removes [page] only when it is not page 0 and holds nothing, renumbering later pages. Stub in F0. */
    fun removingEmptyPage(home: HomeSettings, page: Int): HomeSettings = home
}

/**
 * Brings a stored home back into its invariants: legacy widgets and a missing dock seeded, layout
 * clamped, and items kept on the grid without overlaps. F0 identity stub.
 */
internal fun HomeSettings.normalized(favoriteApps: List<String>): HomeSettings = this
