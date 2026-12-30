package com.vijayabaskar.nlauncher.homegrid

import com.vijayabaskar.nlauncher.settings.BuiltinWidgetKind
import com.vijayabaskar.nlauncher.settings.HomeFolder
import com.vijayabaskar.nlauncher.settings.HomeLayout
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.settings.TileKind
import com.vijayabaskar.nlauncher.settings.WidgetShape
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Moving and resizing an item makes room by shifting the items it covers to the nearest free
 * cells, rather than refusing the move. These rules are what the drag preview and the committed
 * write both run, so they always agree.
 */
class HomeReflowTest {
    private fun app(id: String, x: Int, y: Int, page: Int = 0) =
        HomeTile(kind = TileKind.App, page = page, x = x, y = y, appId = id)

    private fun folder(id: String, x: Int, y: Int, vararg apps: String, span: Int = 1) = HomeTile(
        kind = TileKind.Folder,
        page = 0,
        x = x,
        y = y,
        spanX = span,
        spanY = span,
        folder = HomeFolder(id = id, title = null, appIds = apps.toList()),
    )

    private fun widget(
        id: Int,
        x: Int,
        y: Int,
        spanX: Int = 2,
        spanY: Int = 2,
        shape: WidgetShape = WidgetShape.Auto,
    ) = PlacedWidget(
        appWidgetId = id,
        provider = "com.example/.Widget",
        heightDp = 176,
        page = 0,
        x = x,
        y = y,
        spanX = spanX,
        spanY = spanY,
        shape = shape,
    )

    private fun home(
        tiles: List<HomeTile>,
        widgets: List<PlacedWidget> = emptyList(),
        columns: Int = 4,
        rows: Int = 5,
        pageCount: Int = 1,
        mediaRow: Int = 1,
        showMedia: Boolean = false,
    ) = HomeSettings(
        showClock = false,
        showMedia = showMedia,
        mediaRow = mediaRow,
        pageCount = pageCount,
        layout = HomeLayout(columns = columns, rows = rows, iconScalePercent = 100, showLabels = true),
        tiles = tiles,
        widgets = widgets,
    ).normalized(emptyList())

    private fun HomeSettings.at(id: String): HomeTile = tiles.orEmpty().single { tile -> tile.appId == id }

    private fun HomeSettings.widget(id: Int): PlacedWidget = widgets.single { widget -> widget.appWidgetId == id }

    private fun assertNoOverlap(home: HomeSettings, page: Int) {
        val rects = HomeGrid.occupants(home, page).map { occupant -> occupant.placement.rect }
        for (i in rects.indices) for (j in i + 1 until rects.size) {
            assertFalse("${rects[i]} overlaps ${rects[j]}", rects[i].overlaps(rects[j]))
        }
    }

    @Test
    fun `moving a widget onto occupied cells shifts the covered items into free cells`() {
        val start = home(
            tiles = listOf(app("chrome", 0, 0), app("maps", 1, 0), app("files", 3, 0)),
            widgets = listOf(widget(7, 0, 2)),
        )
        val after = HomeReflow.drop(start, HomeItemKey.Widget(7), null, page = 0, target = CellRect(0, 0))
        assertNotNull("the move should make room", after)
        after!!
        assertTrue(HomeGrid.keepsEveryItem(start, after))
        assertNoOverlap(after, 0)
        val w = after.widget(7)
        assertEquals(CellRect(0, 0, 2, 2), CellRect(w.x, w.y, w.spanX, w.spanY))
        // Each displaced app takes the nearest free cell, ties broken in reading order.
        assertEquals(2 to 0, after.at("chrome").x to after.at("chrome").y)
        assertEquals(2 to 1, after.at("maps").x to after.at("maps").y)
        assertEquals(3 to 0, after.at("files").x to after.at("files").y)
    }

    @Test
    fun `a moved item takes a full page's cell only when the displaced item fits`() {
        // A full 4x4 page: a 2x2 widget at (2,0) and twelve 1x1 apps around it.
        val tiles = buildList {
            add(app("a", 0, 0))
            add(app("b", 1, 0))
            add(app("c", 0, 1))
            add(app("d", 1, 1))
            for (y in 2 until 4) for (x in 0 until 4) add(app("t$x$y", x, y))
        }
        val start = home(tiles = tiles, widgets = listOf(widget(7, 2, 0)), columns = 4, rows = 4)
        // The freed 1x1 cell cannot hold the 2x2 widget the app lands on, so the move is refused.
        assertNull(HomeReflow.drop(start, HomeItemKey.App("a"), null, page = 0, target = CellRect(2, 0)))
        // Moving a 1x1 app onto another 1x1's cell rolls the occupant into the freed cell.
        val rolled = HomeReflow.drop(start, HomeItemKey.App("a"), null, page = 0, target = CellRect(1, 0))!!
        assertTrue(HomeGrid.keepsEveryItem(start, rolled))
        assertNoOverlap(rolled, 0)
        assertEquals(1 to 0, rolled.at("a").x to rolled.at("a").y)
        assertEquals(0 to 0, rolled.at("b").x to rolled.at("b").y)
    }

    @Test
    fun `moving into free cells matches HomeGrid moving`() {
        val start = home(
            tiles = listOf(app("a", 0, 0), app("b", 1, 0)),
            widgets = listOf(widget(7, 2, 2)),
        )
        val moved = HomeReflow.drop(start, HomeItemKey.App("a"), null, page = 0, target = CellRect(3, 4))!!
        assertEquals(HomeGrid.moving(start, HomeItemKey.App("a"), 0, 3, 4), moved)
        val widgetMoved = HomeReflow.drop(start, HomeItemKey.Widget(7), null, page = 0, target = CellRect(0, 3))!!
        assertEquals(HomeGrid.moving(start, HomeItemKey.Widget(7), 0, 0, 3), widgetMoved)
    }

    @Test
    fun `a folder pushed by a widget keeps its size and finds a free cell`() {
        val start = home(
            tiles = listOf(
                folder("f", 1, 1, "m1", "m2", "m3", span = 2),
                app("a", 3, 0),
                app("b", 0, 0),
            ),
            widgets = listOf(widget(7, 0, 3)),
        )
        val after = HomeReflow.drop(start, HomeItemKey.Widget(7), null, page = 0, target = CellRect(1, 0))!!
        assertTrue(HomeGrid.keepsEveryItem(start, after))
        assertNoOverlap(after, 0)
        val moved = after.tiles.orEmpty().single { tile -> tile.folder?.id == "f" }
        assertEquals(2 to 2, moved.spanX to moved.spanY)
        assertTrue("moved out of the widget's way", !moved.rect.overlaps(CellRect(1, 0, 2, 2)))
    }

    @Test
    fun `a folder member dropped on a widget's cell moves the widget out of the way`() {
        val start = home(
            tiles = listOf(folder("f", 0, 0, "m1", "m2", "m3")),
            widgets = listOf(widget(7, 2, 0)),
        )
        val after = HomeReflow.drop(start, HomeItemKey.App("m1"), "f", page = 0, target = CellRect(2, 0))!!
        assertTrue(HomeGrid.keepsEveryItem(start, after))
        assertNoOverlap(after, 0)
        assertEquals(2 to 0, after.at("m1").x to after.at("m1").y)
        val w = after.widget(7)
        assertTrue("the widget moved out of the member's cell", !CellRect(w.x, w.y, w.spanX, w.spanY).overlaps(CellRect(2, 0)))
        assertEquals(listOf(2, 2), listOf(w.spanX, w.spanY))
        assertEquals(listOf("m2", "m3"), after.tiles.orEmpty().single { it.folder?.id == "f" }.folder?.appIds)
    }

    @Test
    fun `a member leaving a two-app folder dissolves it before making room`() {
        val start = home(
            tiles = listOf(folder("f", 0, 0, "m1", "m2")),
            widgets = emptyList(),
        )
        val after = HomeReflow.drop(start, HomeItemKey.App("m1"), "f", page = 0, target = CellRect(1, 0))!!
        assertTrue(HomeGrid.keepsEveryItem(start, after))
        assertEquals(1 to 0, after.at("m1").x to after.at("m1").y)
        assertEquals(0 to 0, after.at("m2").x to after.at("m2").y)
        assertTrue("the folder dissolved", after.tiles.orEmpty().none { it.folder != null })
    }

    @Test
    fun `resizing a widget moves its neighbours out of the new span`() {
        val start = home(
            tiles = listOf(app("files", 2, 0), app("maps", 0, 2), app("chrome", 3, 0)),
            widgets = listOf(widget(7, 0, 0)),
        )
        val after = HomeReflow.resize(start, HomeItemKey.Widget(7), spanX = 4, spanY = 2)!!
        assertTrue(HomeGrid.keepsEveryItem(start, after))
        assertNoOverlap(after, 0)
        val grown = after.widget(7)
        assertEquals(listOf(4, 2), listOf(grown.spanX, grown.spanY))
        // Files at (2,0) and Chrome at (3,0) are covered by the new span.
        assertEquals(2 to 2, after.at("files").x to after.at("files").y)
        assertEquals(3 to 2, after.at("chrome").x to after.at("chrome").y)
        assertEquals(0 to 2, after.at("maps").x to after.at("maps").y)
    }

    @Test
    fun `a resize with no room returns null rather than losing an item`() {
        val full = buildList {
            for (y in 0 until 4) for (x in 0 until 4) {
                if (x < 2 && y < 2) continue
                add(app("a$x$y", x, y))
            }
        }
        val start = home(tiles = full, widgets = listOf(widget(7, 0, 0)), columns = 4, rows = 4)
        assertNull(HomeReflow.resize(start, HomeItemKey.Widget(7), spanX = 4, spanY = 2))
    }

    @Test
    fun `resizing without overlap matches HomeGrid's own resize`() {
        val start = home(
            tiles = listOf(app("a", 3, 4)),
            widgets = listOf(widget(7, 0, 0)),
        )
        for (spanX in 1..3) for (spanY in 1..2) {
            assertEquals(
                "resize to $spanX x $spanY",
                HomeGrid.resizingWidget(start, 7, spanX, spanY),
                HomeReflow.resize(start, HomeItemKey.Widget(7), spanX, spanY),
            )
        }
    }

    @Test
    fun `resizing a circle to a wide flat span falls back to Auto`() {
        val start = home(tiles = emptyList(), widgets = listOf(widget(7, 0, 0, shape = WidgetShape.Circle)))
        val after = HomeReflow.resize(start, HomeItemKey.Widget(7), spanX = 4, spanY = 1)!!
        assertEquals(listOf(4, 1), listOf(after.widget(7).spanX, after.widget(7).spanY))
        assertEquals(WidgetShape.Auto, after.widget(7).shape)
    }

    @Test
    fun `a growing clock pushes the media card down when it would cover its row`() {
        val clock = PlacedWidget(
            appWidgetId = -100,
            provider = PlacedWidget.builtinProvider(BuiltinWidgetKind.Clock),
            heightDp = 110,
            page = 0,
            x = 0,
            y = 0,
            spanX = 4,
            spanY = 1,
        )
        val start = home(
            tiles = listOf(app("a", 0, 3)),
            widgets = listOf(clock),
            mediaRow = 1,
            showMedia = true,
        )
        val after = HomeReflow.resize(start, HomeItemKey.Widget(-100), spanX = 4, spanY = 2)!!
        assertEquals(2, after.mediaRow)
        assertEquals(2, after.widget(-100).spanY)
        assertTrue(HomeGrid.keepsEveryItem(start, after))
    }

    @Test
    fun `growing a folder pushes the tiles it covers into free cells`() {
        val start = home(
            tiles = listOf(
                folder("f", 0, 0, "m1", "m2", "m3"),
                app("chrome", 1, 0),
                app("maps", 0, 1),
                app("files", 1, 1),
            ),
        )
        val after = HomeReflow.resize(start, HomeItemKey.Folder("f"), spanX = 2, spanY = 2)!!
        assertTrue(HomeGrid.keepsEveryItem(start, after))
        assertNoOverlap(after, 0)
        val grown = after.tiles.orEmpty().single { it.folder?.id == "f" }
        assertEquals(CellRect(0, 0, 2, 2), grown.rect)
        // The displaced 1x1 tiles each take the nearest free cell, in reading order.
        val moved = setOf(after.at("chrome").rect, after.at("maps").rect, after.at("files").rect)
        assertEquals(setOf(CellRect(2, 0), CellRect(0, 2), CellRect(2, 1)), moved)
    }

    @Test
    fun `no random move or resize ever loses or overlaps an item`() {
        val base = home(
            tiles = listOf(
                app("a", 0, 0),
                app("b", 1, 0),
                folder("f", 2, 0, "m1", "m2", "m3"),
                app("c", 0, 1),
                app("d", 1, 1),
                app("e", 3, 1),
                app("g", 0, 3),
                app("h", 3, 4),
            ),
            widgets = listOf(widget(7, 1, 2)),
            pageCount = 2,
        )
        for (seed in 0 until 30) {
            val random = Random(seed)
            repeat(40) {
                val keys = HomeGrid.occupants(base, 0).map { occupant -> occupant.key }
                val key = keys[random.nextInt(keys.size)]
                val target = CellRect(random.nextInt(-1, 5), random.nextInt(-1, 6))
                val page = random.nextInt(-1, 3)
                val moved = HomeReflow.drop(base, key, null, page = page, target = target)
                if (moved != null) {
                    assertTrue("seed $seed drop $key $target", HomeGrid.keepsEveryItem(base, moved))
                    for (p in 0 until base.pageCount) assertNoOverlap(moved, p)
                    fun keysOn(home: HomeSettings) = (0 until home.pageCount).flatMap { p ->
                        HomeGrid.occupants(home, p).map { it.key }
                    }.toSet()
                    assertEquals("no item is lost", keysOn(base), keysOn(moved))
                }
                val resized = if (key is HomeItemKey.Widget) {
                    HomeReflow.resize(base, key, random.nextInt(1, 5), random.nextInt(1, 4))
                } else {
                    HomeReflow.resize(base, key, random.nextInt(1, 3), random.nextInt(1, 3))
                }
                if (resized != null) {
                    assertTrue("seed $seed resize $key", HomeGrid.keepsEveryItem(base, resized))
                    assertNoOverlap(resized, 0)
                    assertFalse("seed $seed resize must not be the same home", resized === base)
                }
            }
        }
    }
}
