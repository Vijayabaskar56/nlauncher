package com.vijayabaskar.nlauncher.ui.home

import com.vijayabaskar.nlauncher.homegrid.HomeItemKey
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

class HomeDropRulesTest {
    private fun home(
        pageCount: Int = 1,
        tiles: List<HomeTile> = emptyList(),
        widgets: List<PlacedWidget> = emptyList(),
    ): HomeSettings = HomeSettings(
        showClock = false,
        showMedia = false,
        pageCount = pageCount,
        layout = HomeLayout(columns = 4, rows = 5),
        tiles = tiles,
        widgets = widgets,
    )

    private fun appTile(appId: String, page: Int = 0, x: Int = 0, y: Int = 0): HomeTile =
        HomeTile(kind = TileKind.App, page = page, x = x, y = y, appId = appId)

    private fun folderTile(id: String, appIds: List<String>, page: Int = 0, x: Int = 0, y: Int = 0): HomeTile =
        HomeTile(kind = TileKind.Folder, page = page, x = x, y = y, folder = HomeFolder(id = id, appIds = appIds))

    private fun widget(id: Int, page: Int = 0, x: Int = 0, y: Int = 0): PlacedWidget = PlacedWidget(
        appWidgetId = id,
        provider = "p/.W$id",
        heightDp = PlacedWidget.DEFAULT_HEIGHT_DP,
        page = page,
        x = x,
        y = y,
        spanX = 1,
        spanY = 1,
    )

    @Test
    fun `dropping a member on an empty cell moves it out to that cell`() {
        val home = home(tiles = listOf(folderTile("f", listOf("a", "b", "c"))))

        val result = dropFromFolder(home, "f", "b", DropTarget.Cell(0, 3, 4), targetTileKey = null)

        val tiles = result.tiles!!
        val folder = tiles.single { it.folder?.id == "f" }
        assertEquals(listOf("a", "c"), folder.folder!!.appIds)
        val moved = tiles.single { it.appId == "b" && it.folder == null }
        assertEquals(0, moved.page)
        assertEquals(3, moved.x)
        assertEquals(4, moved.y)
    }

    @Test
    fun `dropping a member on the page's first free cell moves it out to that cell`() {
        val home = home(tiles = listOf(folderTile("f", listOf("a", "b", "c"))))

        val result = dropFromFolder(home, "f", "b", DropTarget.Cell(0, 1, 0), targetTileKey = null)

        val tiles = result.tiles!!
        assertEquals(listOf("a", "c"), tiles.single { it.folder?.id == "f" }.folder!!.appIds)
        val moved = tiles.single { it.appId == "b" && it.folder == null }
        assertEquals(0, moved.page)
        assertEquals(1, moved.x)
        assertEquals(0, moved.y)
    }

    @Test
    fun `dragging the last member of a two-member folder dissolves it in place`() {
        val home = home(tiles = listOf(folderTile("f", listOf("a", "b"), x = 1, y = 2)))

        val result = dropFromFolder(home, "f", "b", DropTarget.Cell(0, 2, 2), targetTileKey = null)

        val tiles = result.tiles!!
        assertNull(tiles.firstOrNull { it.folder != null })
        val remaining = tiles.single { it.appId == "a" }
        assertEquals(TileKind.App, remaining.kind)
        assertEquals(1, remaining.x)
        assertEquals(2, remaining.y)
        val moved = tiles.single { it.appId == "b" }
        assertEquals(2, moved.x)
        assertEquals(2, moved.y)
    }

    @Test
    fun `dropping on a dock slot places the app in the dock`() {
        val home = home(tiles = listOf(folderTile("f", listOf("a", "b", "c"))))

        val result = dropFromFolder(home, "f", "b", DropTarget.Dock(slot = 2), targetTileKey = null)

        val tiles = result.tiles!!
        val moved = tiles.single { it.appId == "b" }
        assertEquals(HomeTile.DOCK_PAGE, moved.page)
        assertEquals(2, moved.x)
        assertEquals(0, moved.y)
        val folder = tiles.single { it.folder?.id == "f" }
        assertEquals(listOf("a", "c"), folder.folder!!.appIds)
    }

    @Test
    fun `dropping on another app tile makes a folder in that tile's cell`() {
        val home = home(
            tiles = listOf(
                folderTile("f", listOf("a", "b", "c"), x = 0, y = 0),
                appTile("x", x = 1, y = 0),
            ),
        )

        val result = dropFromFolder(
            home = home,
            folderId = "f",
            appId = "b",
            target = DropTarget.Cell(0, 1, 0),
            targetTileKey = HomeItemKey.App("x"),
        )

        val tiles = result.tiles!!
        val source = tiles.single { it.folder?.id == "f" }
        assertEquals(listOf("a", "c"), source.folder!!.appIds)
        val created = tiles.single { it.kind == TileKind.Folder && it.folder?.id != "f" }
        assertEquals(1, created.x)
        assertEquals(0, created.y)
        assertEquals(listOf("x", "b"), created.folder!!.appIds)
        assertTrue(tiles.none { it.appId == "b" })
    }

    @Test
    fun `dropping on another folder appends to it`() {
        val home = home(
            tiles = listOf(
                folderTile("f", listOf("a", "b", "c"), x = 0, y = 0),
                folderTile("g", listOf("x", "y"), x = 2, y = 0),
            ),
        )

        val result = dropFromFolder(
            home = home,
            folderId = "f",
            appId = "b",
            target = DropTarget.Cell(0, 2, 0),
            targetTileKey = HomeItemKey.Folder("g"),
        )

        val tiles = result.tiles!!
        assertEquals(listOf("a", "c"), tiles.single { it.folder?.id == "f" }.folder!!.appIds)
        assertEquals(listOf("x", "y", "b"), tiles.single { it.folder?.id == "g" }.folder!!.appIds)
    }

    @Test
    fun `dropping on the source folder is refused`() {
        val home = home(tiles = listOf(folderTile("f", listOf("a", "b", "c"))))

        val result = dropFromFolder(
            home = home,
            folderId = "f",
            appId = "b",
            target = DropTarget.Cell(0, 0, 0),
            targetTileKey = HomeItemKey.Folder("f"),
        )

        assertEquals(home, result)
    }

    @Test
    fun `dropping on a widget leaves the folder unchanged`() {
        val home = home(
            tiles = listOf(folderTile("f", listOf("a", "b", "c"))),
            widgets = listOf(widget(1, page = 0, x = 2, y = 2)),
        )

        val result = dropFromFolder(home, "f", "b", DropTarget.Cell(0, 2, 2), targetTileKey = null)

        assertEquals(home, result)
    }

    @Test
    fun `dropping on a new page grows the page count`() {
        val home = home(pageCount = 1, tiles = listOf(folderTile("f", listOf("a", "b", "c"))))

        val result = dropFromFolder(home, "f", "b", DropTarget.Cell(1, 2, 3), targetTileKey = null)

        assertEquals(2, result.pageCount)
        val moved = result.tiles!!.single { it.appId == "b" }
        assertEquals(1, moved.page)
        assertEquals(2, moved.x)
        assertEquals(3, moved.y)
    }

    /** Every cell of every page taken: folder f at (0, 0), folder g and app x beside it, the rest apps. */
    private fun fullHome(): HomeSettings {
        val named = listOf(
            folderTile("f", listOf("a", "b", "c"), x = 0),
            folderTile("g", listOf("y", "z"), x = 1),
            appTile("x", x = 2),
        )
        val fill = (0 until HomeSettings.MAX_PAGES).flatMap { page ->
            (0 until 5).flatMap { y -> (0 until 4).map { x -> appTile("fill-$page-$x-$y", page, x, y) } }
        }.filterNot { tile -> tile.page == 0 && tile.y == 0 && tile.x < 3 }
        return home(pageCount = HomeSettings.MAX_PAGES, tiles = named + fill)
    }

    @Test
    fun `with every cell taken a member still moves into another folder`() {
        val home = fullHome()

        val result = dropFromFolder(home, "f", "b", DropTarget.Cell(0, 1, 0), targetTileKey = HomeItemKey.Folder("g"))

        val tiles = result.tiles!!
        assertEquals(listOf("a", "c"), tiles.single { it.folder?.id == "f" }.folder!!.appIds)
        assertEquals(listOf("y", "z", "b"), tiles.single { it.folder?.id == "g" }.folder!!.appIds)
        assertEquals(home.tiles!!.size, tiles.size)
    }

    @Test
    fun `with every cell taken a member still makes a folder with an app, under the id it is given`() {
        val result = dropFromFolder(
            fullHome(),
            "f",
            "b",
            DropTarget.Cell(0, 2, 0),
            targetTileKey = HomeItemKey.App("x"),
            newFolderId = "new",
        )

        val made = result.tiles!!.single { it.folder?.id == "new" }
        assertEquals(listOf("x", "b"), made.folder!!.appIds)
        assertEquals(2, made.x)
    }

    @Test
    fun `with every page full a member still moves to a free dock slot`() {
        val home = fullHome()

        val moved = dropFromFolder(home, "f", "b", DropTarget.Dock(1), targetTileKey = null).tiles!!.single { it.appId == "b" }

        assertEquals(HomeTile.DOCK_PAGE, moved.page)
        assertEquals(1, moved.x)
        val taken = home.copy(tiles = home.tiles!! + appTile("d", HomeTile.DOCK_PAGE, x = 1))
        assertEquals(taken, dropFromFolder(taken, "f", "b", DropTarget.Dock(1), targetTileKey = null))
    }

    @Test
    fun `joining a tile on a full page adds no page`() {
        val full = fullHome()
        val home = full.copy(pageCount = 1, tiles = full.tiles!!.filter { it.page == 0 })

        val result = dropFromFolder(home, "f", "b", DropTarget.Cell(0, 1, 0), targetTileKey = HomeItemKey.Folder("g"))

        assertEquals(listOf("y", "z", "b"), result.tiles!!.single { it.folder?.id == "g" }.folder!!.appIds)
        assertEquals(1, result.pageCount)
    }

    @Test
    fun `a target off any handled area is refused`() {
        val home = home(tiles = listOf(folderTile("f", listOf("a", "b", "c"))))

        assertEquals(home, dropFromFolder(home, "f", "b", DropTarget.None, targetTileKey = null))
        assertEquals(
            home,
            dropFromFolder(home, "f", "b", DropTarget.Bar(DragBarAction.Remove), targetTileKey = null),
        )
    }
}
