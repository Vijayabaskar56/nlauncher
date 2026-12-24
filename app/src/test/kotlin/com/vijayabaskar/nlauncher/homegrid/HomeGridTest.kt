package com.vijayabaskar.nlauncher.homegrid

import com.vijayabaskar.nlauncher.settings.HomeFolder
import com.vijayabaskar.nlauncher.settings.HomeLayout
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.settings.TileKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeGridTest {
    private fun home(
        layout: HomeLayout = HomeLayout(columns = 4, rows = 5),
        showClock: Boolean = false,
        showMedia: Boolean = false,
        pageCount: Int = 1,
        tiles: List<HomeTile>? = emptyList(),
        widgets: List<PlacedWidget> = emptyList(),
    ): HomeSettings = HomeSettings(
        showClock = showClock,
        showMedia = showMedia,
        pageCount = pageCount,
        layout = layout,
        tiles = tiles,
        widgets = widgets,
    )

    private fun appTile(appId: String, page: Int = 0, x: Int = 0, y: Int = 0): HomeTile =
        HomeTile(kind = TileKind.App, page = page, x = x, y = y, appId = appId)

    private fun folderTile(id: String, appIds: List<String>, page: Int = 0, x: Int = 0, y: Int = 0): HomeTile =
        HomeTile(kind = TileKind.Folder, page = page, x = x, y = y, folder = HomeFolder(id = id, appIds = appIds))

    private fun widget(
        id: Int,
        page: Int = 0,
        x: Int = 0,
        y: Int = 0,
        spanX: Int = 1,
        spanY: Int = 1,
        heightDp: Int = PlacedWidget.DEFAULT_HEIGHT_DP,
    ): PlacedWidget = PlacedWidget(
        appWidgetId = id,
        provider = "p/.W$id",
        heightDp = heightDp,
        page = page,
        x = x,
        y = y,
        spanX = spanX,
        spanY = spanY,
    )

    private fun fullPage(page: Int, layout: HomeLayout, prefix: String): List<HomeTile> =
        (0 until layout.rows).flatMap { y ->
            (0 until layout.columns).map { x ->
                appTile("$prefix-$page-$x-$y", page = page, x = x, y = y)
            }
        }

    @Test
    fun `firstFreeSpot is row-major and respects the media row and the dock`() {
        val spec = GridSpec(columns = 3, rows = 4, reservedRow = 1)

        assertEquals(CellRect(0, 0), HomeGrid.firstFreeSpot(spec, emptySet(), 0))
        assertEquals("two rows never straddle the card", CellRect(0, 2, spanY = 2), HomeGrid.firstFreeSpot(spec, emptySet(), 0, spanX = 1, spanY = 2))
        assertEquals(CellRect(0, 0), HomeGrid.firstFreeSpot(spec, emptySet(), 1))
        assertNull(HomeGrid.firstFreeSpot(spec, emptySet(), 0, spanX = 1, spanY = 3))
        assertEquals(CellRect(0, 0), HomeGrid.firstFreeSpot(spec, emptySet(), HomeTile.DOCK_PAGE))
        assertEquals(CellRect(1, 0), HomeGrid.firstFreeSpot(spec, setOf(CellRect(0, 0)), HomeTile.DOCK_PAGE))
        assertNull(HomeGrid.firstFreeSpot(spec, emptySet(), HomeTile.DOCK_PAGE, spanX = 1, spanY = 2))
    }

    @Test
    fun `occupants lists tiles and widgets on a page in row-major order`() {
        val page = home(
            tiles = listOf(appTile("a", page = 0, x = 2, y = 1), appTile("b", page = 0, x = 0, y = 0)),
            widgets = listOf(widget(3, page = 0, x = 1, y = 0)),
        )

        val occupants = HomeGrid.occupants(page, 0)

        assertEquals(
            listOf(
                GridOccupant(HomeItemKey.App("b"), GridPlacement(0, CellRect(0, 0))),
                GridOccupant(HomeItemKey.Widget(3), GridPlacement(0, CellRect(1, 0))),
                GridOccupant(HomeItemKey.App("a"), GridPlacement(0, CellRect(2, 1))),
            ),
            occupants,
        )
    }

    @Test
    fun `normalized clamps layout, pages, tile pages and widget spans`() {
        val home = HomeSettings(
            showClock = false,
            showMedia = false,
            pageCount = 99,
            layout = HomeLayout(columns = 2, rows = 20, iconScalePercent = 118),
            tiles = listOf(
                appTile("high", page = 99, x = 0, y = 0),
                appTile("low", page = -5, x = 1, y = 1),
            ),
            widgets = listOf(widget(1, page = -4, x = 0, y = 2, spanX = 99, spanY = 0)),
        )

        val normalized = home.normalized(emptyList())

        assertEquals(HomeLayout(columns = 3, rows = 7, iconScalePercent = 120), normalized.layout)
        assertEquals(HomeSettings.MAX_PAGES, normalized.pageCount)
        val tiles = normalized.tiles!!
        assertEquals(7, tiles.first { it.appId == "high" }.page)
        assertEquals(0, tiles.first { it.appId == "low" }.page)
        val placed = normalized.widgets.single()
        assertEquals(0, placed.page)
        assertEquals(3, placed.spanX)
        assertEquals(1, placed.spanY)
    }

    @Test
    fun `duplicate app ids keep the earlier tile or folder member`() {
        val home = home(
            tiles = listOf(
                appTile("a", page = 0, x = 0, y = 0),
                appTile("a", page = 0, x = 1, y = 0),
                folderTile("f", listOf("b", "a"), page = 0, x = 2, y = 0),
                folderTile("g", listOf("c", "b"), page = 0, x = 3, y = 0),
            ),
        )

        val tiles = home.normalized(emptyList()).tiles!!

        assertEquals(3, tiles.size)
        assertEquals(listOf("a", "b", "c"), tiles.map { tile -> tile.appId })
        assertTrue(tiles.all { tile -> tile.kind == TileKind.App && tile.folder == null })
        assertEquals(listOf(0, 2, 3), tiles.map { tile -> tile.x })
    }

    @Test
    fun `overlaps are repaired by spilling the later item to the first free spot`() {
        val overlappingTiles = home(
            tiles = listOf(
                appTile("a", page = 0, x = 0, y = 0),
                appTile("b", page = 0, x = 0, y = 0),
                appTile("c", page = 0, x = 1, y = 0),
            ),
        )

        val tiles = overlappingTiles.normalized(emptyList()).tiles!!.associateBy { tile -> tile.appId }
        assertEquals(0, tiles.getValue("a").x)
        assertEquals(0, tiles.getValue("a").y)
        assertEquals(1, tiles.getValue("c").x)
        assertEquals(0, tiles.getValue("c").y)
        assertEquals(2, tiles.getValue("b").x)
        assertEquals(0, tiles.getValue("b").y)

        val tileOverWidget = home(
            tiles = listOf(appTile("a", page = 0, x = 0, y = 0)),
            widgets = listOf(widget(1, page = 0, x = 0, y = 0, spanX = 2, spanY = 1)),
        )
        val placedWidget = tileOverWidget.normalized(emptyList()).widgets.single()
        assertEquals(1, placedWidget.x)
        assertEquals(0, placedWidget.y)
    }

    @Test
    fun `the clock and the media card take their rows and turning the card on spills colliding items`() {
        val before = home(
            showClock = true,
            showMedia = false,
            tiles = listOf(appTile("a", page = 0, x = 0, y = 1)),
        )
        assertEquals(1, before.normalized(emptyList()).tiles!!.single().y)

        val after = before.copy(showMedia = true)
        val moved = after.normalized(emptyList()).tiles!!.single()
        assertEquals(0, moved.x)
        assertEquals(2, moved.y)

        val added = HomeGrid.addingApp(home(tiles = emptyList()), "new", preferredPage = 0) as HomeResult.Placed
        assertEquals(CellRect(0, 0), added.rect)

        val withHeader = home(showClock = true, showMedia = true, tiles = emptyList())
        val placedBelowHeader = HomeGrid.addingApp(withHeader, "new", preferredPage = 0) as HomeResult.Placed
        assertEquals(CellRect(0, 2), placedBelowHeader.rect)
    }

    @Test
    fun `addingApp tries the preferred page, then later, then earlier, then appends`() {
        val layout = HomeLayout(columns = 3, rows = 4)
        val emptyTwoPages = home(layout = layout, pageCount = 2, tiles = emptyList())

        val preferred = HomeGrid.addingApp(emptyTwoPages, "x", preferredPage = 1) as HomeResult.Placed
        assertEquals(1, preferred.page)
        assertEquals(CellRect(0, 0), preferred.rect)
        assertEquals(false, preferred.addedPage)

        val later = HomeGrid.addingApp(
            home(layout = layout, pageCount = 3, tiles = fullPage(0, layout, "a")),
            "x",
            preferredPage = 0,
        ) as HomeResult.Placed
        assertEquals(1, later.page)
        assertEquals(false, later.addedPage)

        val earlier = HomeGrid.addingApp(
            home(layout = layout, pageCount = 2, tiles = fullPage(1, layout, "a")),
            "x",
            preferredPage = 1,
        ) as HomeResult.Placed
        assertEquals(0, earlier.page)
        assertEquals(false, earlier.addedPage)

        val appended = HomeGrid.addingApp(
            home(
                layout = layout,
                pageCount = 2,
                tiles = fullPage(0, layout, "a") + fullPage(1, layout, "a"),
            ),
            "x",
            preferredPage = 0,
        ) as HomeResult.Placed
        assertEquals(2, appended.page)
        assertEquals(true, appended.addedPage)
        assertEquals(3, appended.home.pageCount)
        assertEquals(2, appended.home.tiles!!.last().page)
    }

    @Test
    fun `addingApp refuses at eight full pages and reports an app already on Home`() {
        val layout = HomeLayout(columns = 3, rows = 4)
        val full = (0 until HomeSettings.MAX_PAGES).flatMap { page -> fullPage(page, layout, "a") }
        val home = home(layout = layout, pageCount = HomeSettings.MAX_PAGES, tiles = full)
        assertEquals(HomeResult.NoRoom, HomeGrid.addingApp(home, "new", preferredPage = 0))

        val existing = home(
            layout = layout,
            pageCount = 2,
            tiles = listOf(
                appTile("a", page = 0, x = 0, y = 0),
                folderTile("f", listOf("b", "c"), page = 1, x = 0, y = 0),
                appTile("d", page = HomeTile.DOCK_PAGE, x = 0, y = 0),
            ),
        )
        assertEquals(HomeResult.AlreadyThere(0), HomeGrid.addingApp(existing, "a"))
        assertEquals(HomeResult.AlreadyThere(1), HomeGrid.addingApp(existing, "c"))
        assertEquals(HomeResult.AlreadyThere(HomeTile.DOCK_PAGE), HomeGrid.addingApp(existing, "d"))
    }

    @Test
    fun `addingWidget needs a contiguous rectangle and can spill to another page`() {
        val layout = HomeLayout(columns = 3, rows = 4)
        val widget = PlacedWidget(appWidgetId = 7, provider = "p/.W", heightDp = 160, spanX = 2, spanY = 2)

        val first = HomeGrid.addingWidget(
            home(layout = layout, tiles = listOf(appTile("a", page = 0, x = 0, y = 0))),
            widget,
            preferredPage = 0,
        ) as HomeResult.Placed
        assertEquals(0, first.page)
        assertEquals(CellRect(1, 0, 2, 2), first.rect)
        assertEquals(7, first.home.widgets.single().appWidgetId)

        val topRowsFull = (0 until 3).flatMap { y ->
            (0 until layout.columns).map { x -> appTile("a-$x-$y", page = 0, x = x, y = y) }
        }
        val spilled = HomeGrid.addingWidget(
            home(layout = layout, pageCount = 2, tiles = topRowsFull),
            widget,
            preferredPage = 0,
        ) as HomeResult.Placed
        assertEquals(1, spilled.page)
        assertEquals(CellRect(0, 0, 2, 2), spilled.rect)
        assertEquals(false, spilled.addedPage)

        val appended = HomeGrid.addingWidget(
            home(layout = layout, pageCount = 1, tiles = topRowsFull),
            widget,
            preferredPage = 0,
        ) as HomeResult.Placed
        assertEquals(1, appended.page)
        assertEquals(true, appended.addedPage)
        assertEquals(2, appended.home.pageCount)
    }

    @Test
    fun `moving moves a tile to a free cell and refuses widgets or out of bounds`() {
        val layout = HomeLayout(columns = 4, rows = 4)
        val home = home(
            layout = layout,
            tiles = listOf(appTile("a", 0, 0, 0), appTile("b", 0, 1, 0)),
            widgets = listOf(widget(1, page = 0, x = 2, y = 2, spanX = 2, spanY = 2)),
        )

        val moved = HomeGrid.moving(home, HomeItemKey.App("a"), page = 0, x = 1, y = 1)
        assertEquals(
            GridPlacement(0, CellRect(1, 1)),
            HomeGrid.occupants(moved, 0).first { occupant -> occupant.key == HomeItemKey.App("a") }.placement,
        )

        assertEquals(home, HomeGrid.moving(home, HomeItemKey.App("a"), page = 0, x = 2, y = 2))
        assertEquals(home, HomeGrid.moving(home, HomeItemKey.App("a"), page = 0, x = 4, y = 0))
        assertEquals(home, HomeGrid.moving(home, HomeItemKey.App("a"), page = 0, x = 0, y = 4))
        assertEquals(home, HomeGrid.moving(home, HomeItemKey.App("a"), page = 0, x = 1, y = 0))
    }

    @Test
    fun `moving works across pages, into and out of the dock, and for widgets`() {
        val layout = HomeLayout(columns = 4, rows = 4)
        val home = home(
            layout = layout,
            pageCount = 2,
            tiles = listOf(
                appTile("a", page = 0, x = 0, y = 0),
                appTile("d", page = HomeTile.DOCK_PAGE, x = 1, y = 0),
            ),
        )

        val toPage = HomeGrid.moving(home, HomeItemKey.App("a"), page = 1, x = 2, y = 3)
        val onPage = toPage.tiles!!.first { tile -> tile.appId == "a" }
        assertEquals(1, onPage.page)
        assertEquals(2, onPage.x)
        assertEquals(3, onPage.y)

        val toDock = HomeGrid.moving(home, HomeItemKey.App("a"), page = HomeTile.DOCK_PAGE, x = 0, y = 0)
        val inDock = toDock.tiles!!.first { tile -> tile.appId == "a" }
        assertEquals(HomeTile.DOCK_PAGE, inDock.page)
        assertEquals(0, inDock.x)

        val fromDock = HomeGrid.moving(home, HomeItemKey.App("d"), page = 0, x = 3, y = 3)
        val outOfDock = fromDock.tiles!!.first { tile -> tile.appId == "d" }
        assertEquals(0, outOfDock.page)
        assertEquals(3, outOfDock.x)
        assertEquals(3, outOfDock.y)

        assertEquals(home, HomeGrid.moving(home, HomeItemKey.App("a"), page = HomeTile.DOCK_PAGE, x = 1, y = 0))
        assertEquals(home, HomeGrid.moving(home, HomeItemKey.App("a"), page = HomeTile.DOCK_PAGE, x = 0, y = 1))

        val widgetHome = home(
            layout = layout,
            pageCount = 2,
            tiles = emptyList(),
            widgets = listOf(widget(1, page = 0, x = 0, y = 0, spanX = 2, spanY = 2)),
        )
        val movedWidget = HomeGrid.moving(widgetHome, HomeItemKey.Widget(1), page = 1, x = 1, y = 1)
        val widget = movedWidget.widgets.single()
        assertEquals(1, widget.page)
        assertEquals(1, widget.x)
        assertEquals(1, widget.y)
        assertEquals(2, widget.spanX)
        assertEquals(2, widget.spanY)
    }

    @Test
    fun `dropping an app on an app makes a folder and on a folder appends`() {
        val layout = HomeLayout(columns = 4, rows = 4)
        val home = home(
            layout = layout,
            pageCount = 2,
            tiles = listOf(
                appTile("target", page = 0, x = 1, y = 1),
                appTile("dragged", page = 1, x = 2, y = 2),
                folderTile("f", listOf("x", "y"), page = 0, x = 0, y = 0),
                appTile("third", page = 0, x = 3, y = 0),
            ),
        )

        val addedFolder = HomeGrid.droppingOnTile(home, HomeItemKey.App("dragged"), HomeItemKey.App("target"))
        val tiles = addedFolder.tiles!!
        assertEquals(3, tiles.size)
        val newFolder = tiles.first { tile -> tile.folder?.appIds == listOf("target", "dragged") }
        assertEquals(TileKind.Folder, newFolder.kind)
        assertEquals(0, newFolder.page)
        assertEquals(1, newFolder.x)
        assertEquals(1, newFolder.y)
        val newFolderValue = newFolder.folder!!
        assertTrue(newFolderValue.id.isNotBlank())
        assertNull(newFolderValue.title)
        assertTrue(tiles.none { tile -> tile.appId == "dragged" })

        val appended = HomeGrid.droppingOnTile(home, HomeItemKey.App("third"), HomeItemKey.Folder("f"))
        val appendedTiles = appended.tiles!!
        val folder = appendedTiles.first { tile -> tile.folder?.id == "f" }.folder!!
        assertEquals(listOf("x", "y", "third"), folder.appIds)
        assertTrue(appendedTiles.none { tile -> tile.appId == "third" })

        assertEquals(home, HomeGrid.droppingOnTile(home, HomeItemKey.Folder("f"), HomeItemKey.App("target")))
        assertEquals(home, HomeGrid.droppingOnTile(home, HomeItemKey.App("target"), HomeItemKey.App("target")))
        assertEquals(home, HomeGrid.droppingOnTile(home, HomeItemKey.Widget(1), HomeItemKey.App("target")))
    }

    @Test
    fun `removing from a folder dissolves it into an app tile when one member is left`() {
        val layout = HomeLayout(columns = 4, rows = 4)
        val home = home(
            layout = layout,
            tiles = listOf(
                folderTile("two", listOf("a", "b"), page = 0, x = 2, y = 3),
                folderTile("three", listOf("c", "d", "e"), page = 0, x = 0, y = 0),
            ),
        )

        val dissolved = HomeGrid.removingFromFolder(home, "two", "a")
        val tile = dissolved.tiles!!.first { tile -> tile.x == 2 && tile.y == 3 }
        assertEquals(TileKind.App, tile.kind)
        assertEquals("b", tile.appId)
        assertNull(tile.folder)

        val stillFolder = HomeGrid.removingFromFolder(home, "three", "d")
        val folder = stillFolder.tiles!!.first { tile -> tile.folder?.id == "three" }.folder!!
        assertEquals(listOf("c", "e"), folder.appIds)

        assertEquals(home, HomeGrid.removingFromFolder(home, "two", "missing"))
        assertEquals(home, HomeGrid.removingFromFolder(home, "missing", "a"))
    }

    @Test
    fun `resizing a widget grows, refuses overlap, clamps and syncs heightDp`() {
        val layout = HomeLayout(columns = 4, rows = 5)
        val home = home(
            layout = layout,
            widgets = listOf(
                widget(1, page = 0, x = 0, y = 0, spanX = 1, spanY = 1, heightDp = 160),
                widget(2, page = 0, x = 2, y = 0, spanX = 2, spanY = 2, heightDp = 200),
            ),
        )

        val grown = HomeGrid.resizingWidget(home, 1, spanX = 2, spanY = 2)
        val grownA = grown.widgets.first { widget -> widget.appWidgetId == 1 }
        assertEquals(2, grownA.spanX)
        assertEquals(2, grownA.spanY)
        assertEquals(syncedHeightDp(2), grownA.heightDp)

        assertEquals(grown, HomeGrid.resizingWidget(grown, 1, spanX = 3, spanY = 1))

        val alone = home(widgets = listOf(widget(3, page = 0, x = 0, y = 0)))
        val clamped = HomeGrid.resizingWidget(alone, 3, spanX = 99, spanY = 99).widgets.single()
        assertEquals(4, clamped.spanX)
        assertEquals(5, clamped.spanY)
        assertEquals(syncedHeightDp(5), clamped.heightDp)
    }

    @Test
    fun `withGrid shrink keeps every item and spills displaced ones to new pages`() {
        val oldLayout = HomeLayout(columns = 4, rows = 5)
        val tiles = (0 until 20).map { index ->
            appTile("app$index", page = 0, x = index % 4, y = index / 4)
        }
        val home = home(layout = oldLayout, pageCount = 1, tiles = tiles)

        val result = HomeGrid.withGrid(home, columns = 3, rows = 4)
        val placed = result as HomeResult.Placed

        assertEquals(HomeLayout(columns = 3, rows = 4), placed.home.layout)
        val all = placed.home.tiles!!
        assertEquals(20, all.size)
        assertEquals(20, all.map { tile -> tile.appId }.toSet().size)
        assertEquals(2, placed.home.pageCount)
        val cells = mutableSetOf<Triple<Int, Int, Int>>()
        all.forEach { tile ->
            assertTrue(tile.x in 0 until 3 && tile.y in 0 until 4 && tile.page in 0..1)
            assertTrue(cells.add(Triple(tile.page, tile.x, tile.y)))
        }
        (0 until 20)
            .filter { index -> (index % 4) < 3 && (index / 4) < 4 }
            .forEach { index ->
                val kept = all.first { tile -> tile.appId == "app$index" }
                assertEquals(0, kept.page)
            }
    }

    @Test
    fun `withGrid clamps widget spans and spills extra dock tiles to a page`() {
        val widgetHome = home(
            layout = HomeLayout(columns = 4, rows = 5),
            widgets = listOf(widget(1, page = 0, x = 0, y = 0, spanX = 4, spanY = 1, heightDp = 110)),
        )
        val resized = HomeGrid.withGrid(widgetHome, columns = 3, rows = 4) as HomeResult.Placed
        val resizedWidget = resized.home.widgets.single()
        assertEquals(3, resizedWidget.spanX)
        assertEquals(1, resizedWidget.spanY)
        assertEquals(0, resizedWidget.x)
        assertEquals(0, resizedWidget.y)
        assertEquals(110, resizedWidget.heightDp)

        val dockHome = home(
            layout = HomeLayout(columns = 4, rows = 5),
            tiles = (0 until 4).map { index ->
                appTile("dock$index", page = HomeTile.DOCK_PAGE, x = index, y = 0)
            },
        )
        val narrowed = HomeGrid.withGrid(dockHome, columns = 3, rows = 4) as HomeResult.Placed
        val narrowedTiles = narrowed.home.tiles!!
        assertEquals(3, narrowedTiles.count { tile -> tile.page == HomeTile.DOCK_PAGE })
        val spilled = narrowedTiles.single { tile -> tile.page != HomeTile.DOCK_PAGE }
        assertEquals("dock3", spilled.appId)
        assertEquals(0, spilled.page)
        assertEquals(0, spilled.x)
        assertEquals(0, spilled.y)
    }

    @Test
    fun `withGrid returns NoRoom when the items cannot fit on eight pages`() {
        val columns = 4
        val rows = 5
        val tiles = (0 until 100).map { index ->
            val inPage = index % (columns * rows)
            appTile(
                "app$index",
                page = index / (columns * rows),
                x = inPage % columns,
                y = inPage / columns,
            )
        }
        val home = home(layout = HomeLayout(columns = columns, rows = rows), pageCount = 5, tiles = tiles)

        assertEquals(HomeResult.NoRoom, HomeGrid.withGrid(home, columns = 3, rows = 4))
    }

    @Test
    fun `turning the clock or media on with full pages keeps every item`() {
        val layout = HomeLayout(columns = 4, rows = 5)
        val pageZeroTiles = (0 until 20)
            .filter { index -> index != 0 }
            .map { index -> appTile("p0-$index", page = 0, x = index % 4, y = index / 4) }
        val otherTiles = (1 until HomeSettings.MAX_PAGES).flatMap { page ->
            fullPage(page, layout, "p")
        }
        val base = home(
            layout = layout,
            showClock = false,
            showMedia = false,
            pageCount = HomeSettings.MAX_PAGES,
            tiles = pageZeroTiles + otherTiles,
            widgets = listOf(widget(1, page = 0, x = 0, y = 0)),
        )
        val tileCount = base.tiles!!.size

        listOf(base.copy(showClock = true), base.copy(showMedia = true)).forEach { toggled ->
            val normalized = toggled.normalized(emptyList())

            assertEquals(tileCount, normalized.tiles!!.size)
            assertTrue(normalized.widgets.any { widget -> widget.appWidgetId == 1 })
            assertTrue(normalized.tiles!!.any { tile -> tile.x == PlacedWidget.UNPLACED })
            assertEquals(PlacedWidget.UNPLACED, normalized.widgets.first { widget -> widget.appWidgetId == 1 }.x)
            assertEquals(normalized, normalized.normalized(emptyList()))
        }
    }

    @Test
    fun `an unplaced item is retried when room opens on the next read`() {
        val layout = HomeLayout(columns = 3, rows = 4)
        val full = (0 until HomeSettings.MAX_PAGES).flatMap { page -> fullPage(page, layout, "a") }
        val crowded = home(
            layout = layout,
            showClock = true,
            showMedia = false,
            pageCount = HomeSettings.MAX_PAGES,
            tiles = full,
            widgets = listOf(widget(1, page = 0, x = 0, y = 0)),
        )
        val first = crowded.normalized(emptyList())
        val unplaced = first.widgets.single { widget -> !widget.isBuiltin }
        assertEquals(PlacedWidget.UNPLACED, unplaced.x)

        val room = first.copy(tiles = first.tiles!!.drop(HomeSettings.MAX_PAGES), widgets = listOf(unplaced))
        val second = room.normalized(emptyList())
        assertEquals(0, second.widgets.single().page)
        assertEquals(0, second.widgets.single().x)
        assertEquals(0, second.widgets.single().y)
    }

    @Test
    fun `removingEmptyPage refuses page zero and non-empty pages and renumbers later pages`() {
        val layout = HomeLayout(columns = 4, rows = 4)
        val home = home(
            layout = layout,
            pageCount = 3,
            tiles = listOf(
                appTile("dock", page = HomeTile.DOCK_PAGE, x = 0, y = 0),
                appTile("p2", page = 2, x = 1, y = 1),
            ),
            widgets = listOf(widget(1, page = 2, x = 2, y = 2)),
        )

        assertEquals(home, HomeGrid.removingEmptyPage(home, 0))
        assertEquals(home, HomeGrid.removingEmptyPage(home, 2))

        val removed = HomeGrid.removingEmptyPage(home, 1)
        val removedTiles = removed.tiles!!
        assertEquals(2, removed.pageCount)
        assertEquals(HomeTile.DOCK_PAGE, removedTiles.first { tile -> tile.appId == "dock" }.page)
        assertEquals(1, removedTiles.first { tile -> tile.appId == "p2" }.page)
        assertEquals(1, removed.widgets.single().page)
        assertEquals(removed, HomeGrid.removingEmptyPage(removed, 1))

        val lastEmpty = home(layout = layout, pageCount = 2, tiles = emptyList())
        assertEquals(1, HomeGrid.removingEmptyPage(lastEmpty, 1).pageCount)
    }

    @Test
    fun `pages, removal and folder renaming follow the model rules`() {
        val layout = HomeLayout(columns = 4, rows = 4)
        val fullPages = home(layout = layout, pageCount = HomeSettings.MAX_PAGES, tiles = emptyList())
        assertEquals(fullPages, HomeGrid.addingPage(fullPages))
        val onePage = home(layout = layout, pageCount = 1, tiles = emptyList())
        assertEquals(2, HomeGrid.addingPage(onePage).pageCount)

        val folderHome = home(
            layout = layout,
            tiles = listOf(
                folderTile("f", listOf("a", "b"), page = 0, x = 1, y = 1),
                appTile("c", page = 0, x = 2, y = 2),
                appTile("d", page = HomeTile.DOCK_PAGE, x = 0, y = 0),
            ),
            widgets = listOf(widget(5, page = 0, x = 3, y = 3)),
        )

        assertEquals(
            "Work",
            HomeGrid.renamingFolder(folderHome, "f", " Work ").tiles!!
                .first { tile -> tile.folder?.id == "f" }.folder!!.title,
        )
        assertNull(
            HomeGrid.renamingFolder(folderHome, "f", "   ").tiles!!
                .first { tile -> tile.folder?.id == "f" }.folder!!.title,
        )
        assertEquals(folderHome, HomeGrid.renamingFolder(folderHome, "missing", "x"))

        val removedWidget = HomeGrid.removing(folderHome, HomeItemKey.Widget(5))
        assertTrue(removedWidget.widgets.isEmpty())
        assertEquals(folderHome.tiles, removedWidget.tiles)
        assertTrue(
            HomeGrid.removing(folderHome, HomeItemKey.Folder("f")).tiles!!
                .none { tile -> tile.folder?.id == "f" },
        )
        assertTrue(
            HomeGrid.removing(folderHome, HomeItemKey.App("c")).tiles!!
                .none { tile -> tile.appId == "c" },
        )
        assertEquals(folderHome, HomeGrid.removing(folderHome, HomeItemKey.App("missing")))
    }
}
