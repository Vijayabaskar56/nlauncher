package com.vijayabaskar.nlauncher.homegrid

import com.vijayabaskar.nlauncher.settings.HomeLayout
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.settings.TileKind
import com.vijayabaskar.nlauncher.settings.sanitized
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/**
 * Only [HomeGrid.removing] takes a widget off the stored list. Every other grid rule, and the
 * sanitizing each write goes through, keeps every widget id, whatever the drop: off the grid, on
 * an edge, into the header, onto a new page or after a page was pruned.
 */
class HomeGridWidgetKeepTest {
    private val search = PlacedWidget(appWidgetId = 7, provider = "search/.Widget", page = 0, x = 0, y = 3, spanX = 4, spanY = 1)
    private val clock = PlacedWidget(appWidgetId = 8, provider = "clock/.Widget", page = 1, x = 0, y = 0, spanX = 2, spanY = 2)
    private val home = HomeSettings(
        showClock = true,
        showMedia = true,
        pageCount = 2,
        layout = HomeLayout(columns = 4, rows = 5),
        tiles = listOf(
            HomeTile(kind = TileKind.App, page = 0, x = 0, y = 2, appId = "a"),
            HomeTile(kind = TileKind.App, page = HomeTile.DOCK_PAGE, x = 0, y = 0, appId = "d"),
        ),
        widgets = listOf(search, clock),
    ).normalized(emptyList())
    private val ids = home.widgets.map { widget -> widget.appWidgetId }.toSet()

    private fun HomeSettings.widgetIds() = widgets.map { widget -> widget.appWidgetId }.toSet()

    private fun assertKeepsWidgets(result: HomeSettings, what: String) {
        assertEquals(what, ids, result.widgetIds())
        assertEquals(what, ids, LauncherSettings(home = result).sanitized().home.widgetIds())
    }

    @Test
    fun `no move of a widget, anywhere, drops it`() {
        val key = HomeItemKey.Widget(search.appWidgetId)
        for (page in listOf(-5, HomeTile.DOCK_PAGE, 0, 1, 2, HomeSettings.MAX_PAGES - 1, HomeSettings.MAX_PAGES, 99)) {
            for (x in -2..5) {
                for (y in -2..6) {
                    assertKeepsWidgets(HomeGrid.moving(home, key, page, x, y), "move to p$page ($x,$y)")
                }
            }
        }
    }

    @Test
    fun `page edits, resizes and grid changes keep every widget`() {
        assertKeepsWidgets(HomeGrid.addingPage(home), "add page")
        for (page in -1..HomeSettings.MAX_PAGES) {
            assertKeepsWidgets(HomeGrid.removingEmptyPage(home, page), "remove page $page")
        }
        for (spanX in -1..7) {
            for (spanY in -1..8) {
                assertKeepsWidgets(HomeGrid.resizingWidget(home, search.appWidgetId, spanX, spanY), "resize ${spanX}x$spanY")
            }
        }
        for (columns in HomeLayout.MIN_COLUMNS..HomeLayout.MAX_COLUMNS) {
            for (rows in HomeLayout.MIN_ROWS..HomeLayout.MAX_ROWS) {
                val result = HomeGrid.withGrid(home, columns, rows)
                if (result is HomeResult.Placed) assertKeepsWidgets(result.home, "grid ${columns}x$rows")
            }
        }
    }

    @Test
    fun `a widget moved to the page past the last keeps it and adds the page`() {
        val moved = HomeGrid.moving(home, HomeItemKey.Widget(clock.appWidgetId), page = 2, x = 0, y = 0)
        assertEquals(3, moved.pageCount)
        assertKeepsWidgets(moved, "move to new page")
        // The page it left is now empty but still holds nothing to prune away.
        assertKeepsWidgets(HomeGrid.removingEmptyPage(moved, 1), "prune the page it left")
    }

    @Test
    fun `sanitizing overlapping, off-grid and header widgets keeps them all`() {
        val messy = home.copy(
            widgets = listOf(
                search.copy(y = 0),
                clock.copy(page = 0, x = 3, y = 3),
                PlacedWidget(appWidgetId = 9, provider = "notes/.Widget", page = 12, x = 9, y = -4, spanX = 9, spanY = 9),
            ),
        )
        val sanitized = LauncherSettings(home = messy).sanitized().home
        assertEquals(setOf(7, 8, 9), sanitized.widgetIds())
    }

    @Test
    fun `a full-width widget has no sideways move, so a sideways drag is refused, not lost`() {
        val key = HomeItemKey.Widget(search.appWidgetId)
        assertSame(home, HomeGrid.moving(home, key, page = 0, x = 1, y = 3))
        assertSame(home, HomeGrid.moving(home, key, page = 0, x = -1, y = 3))
    }

    @Test
    fun `page zero's clock and media card refuse a widget dragged up into them`() {
        val key = HomeItemKey.Widget(search.appWidgetId)
        // The clock widget covers row 0, the media card keeps row 1 and row 2 has an app.
        assertSame(home, HomeGrid.moving(home, key, page = 0, x = 0, y = 0))
        assertSame(home, HomeGrid.moving(home, key, page = 0, x = 0, y = 1))
        assertSame(home, HomeGrid.moving(home, key, page = 0, x = 0, y = 2))
        assertEquals(4, HomeGrid.moving(home, key, page = 0, x = 0, y = 4).widgets.first { it.appWidgetId == 7 }.y)
    }
}
