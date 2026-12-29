package com.vijayabaskar.nlauncher.homegrid

import com.vijayabaskar.nlauncher.settings.HomeFolder
import com.vijayabaskar.nlauncher.settings.HomeLayout
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.settings.SettingsJson
import com.vijayabaskar.nlauncher.settings.TileKind
import com.vijayabaskar.nlauncher.ui.home.DropOutcome
import com.vijayabaskar.nlauncher.ui.home.DropTarget
import com.vijayabaskar.nlauncher.ui.home.dropOutcome
import com.vijayabaskar.nlauncher.ui.home.homeAfterDrop
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** A folder of one cell or of two by two, under every edit the grid offers. */
class HomeGridFolderSizeTest {
    private val key = HomeItemKey.Folder("f")

    private fun app(id: String, x: Int, y: Int, page: Int = 0) =
        HomeTile(kind = TileKind.App, page = page, x = x, y = y, appId = id)

    private fun folder(x: Int, y: Int, span: Int = 1, page: Int = 0, apps: List<String> = listOf("m1", "m2")) = HomeTile(
        kind = TileKind.Folder,
        page = page,
        x = x,
        y = y,
        folder = HomeFolder(id = "f", appIds = apps),
        spanX = span,
        spanY = span,
    )

    private fun home(vararg tiles: HomeTile, pageCount: Int = 1, widgets: List<PlacedWidget> = emptyList()) = HomeSettings(
        showClock = false,
        showMedia = false,
        pageCount = pageCount,
        layout = HomeLayout(columns = 4, rows = 5),
        tiles = tiles.toList(),
        widgets = widgets,
    )

    private fun HomeSettings.folderTile(): HomeTile = tiles.orEmpty().single { tile -> tile.kind == TileKind.Folder }

    private fun HomeSettings.folderRect(): CellRect = folderTile().rect

    private fun HomeSettings.isStable(): Boolean = normalized(emptyList()) == this

    @Test
    fun `a folder stored before folders had sizes stays one cell where it was`() {
        val stored = """{"home":{"showClock":false,"showMedia":false,"tiles":[
            {"kind":"Folder","page":0,"x":2,"y":1,"folder":{"id":"f","appIds":["m1","m2"]}}]}}"""
        val read = SettingsJson.decode(stored).home.normalized(emptyList())
        assertEquals(CellRect(2, 1), read.folderRect())
    }

    @Test
    fun `only a folder on a page is large, and only two by two`() {
        val oneWay = home(folder(0, 0).copy(spanX = 2)).normalized(emptyList())
        assertEquals("a half grown folder is one cell", CellRect(0, 0), oneWay.folderRect())
        assertEquals(CellRect(0, 0, 2, 2), home(folder(0, 0, span = 5)).normalized(emptyList()).folderRect())
        assertEquals(CellRect(1, 0), home(folder(1, 0, span = 2, page = HomeTile.DOCK_PAGE)).normalized(emptyList()).folderRect())
        val app = home(app("a", 0, 0).copy(spanX = 2, spanY = 2)).normalized(emptyList())
        assertEquals(CellRect(0, 0), app.tiles.orEmpty().single().rect)
    }

    @Test
    fun `a large folder holds all four of its cells`() {
        val before = home(folder(0, 0, span = 2), app("a", 3, 0))
        assertEquals(CellRect(0, 0, 2, 2), HomeGrid.occupants(before, 0).first().placement.rect)
        val added = HomeGrid.addingApp(before, "b") as HomeResult.Placed
        assertEquals(CellRect(2, 0), added.rect)
        assertSame("a cell under it is taken", before, HomeGrid.moving(before, HomeItemKey.App("a"), 0, 1, 1))
        val read = home(folder(0, 0, span = 2), app("a", 1, 1)).normalized(emptyList())
        assertEquals("what lay under it makes way", CellRect(2, 0), read.tiles.orEmpty().last().rect)
        assertTrue(read.isStable())
    }

    @Test
    fun `resizing grows a folder into free cells and shrinks it back`() {
        val before = home(folder(1, 1), app("a", 3, 1))
        val large = HomeGrid.resizingFolder(before, "f", span = 2)
        assertEquals(CellRect(1, 1, 2, 2), large.folderRect())
        assertTrue(large.isStable())
        assertEquals(CellRect(1, 1), HomeGrid.resizingFolder(large, "f", span = 1).folderRect())
        assertEquals("no larger than two", CellRect(1, 1, 2, 2), HomeGrid.resizingFolder(before, "f", span = 4).folderRect())
    }

    @Test
    fun `a folder with no room after it grows towards the room before it`() {
        assertEquals(CellRect(2, 0, 2, 2), HomeGrid.resizingFolder(home(folder(3, 0)), "f", span = 2).folderRect())
        assertEquals(CellRect(2, 3, 2, 2), HomeGrid.resizingFolder(home(folder(3, 4)), "f", span = 2).folderRect())
        val blocked = home(folder(1, 1), app("right", 2, 1))
        assertEquals(CellRect(0, 1, 2, 2), HomeGrid.resizingFolder(blocked, "f", span = 2).folderRect())
        assertEquals(CellRect(0, 1, 2, 2), HomeGrid.folderRect(blocked, "f", span = 2))
    }

    @Test
    fun `a folder closed in on every side, or docked, cannot grow`() {
        val hemmedIn = home(folder(1, 1), app("a", 0, 1), app("b", 2, 1))
        assertSame(hemmedIn, HomeGrid.resizingFolder(hemmedIn, "f", span = 2))
        val docked = home(folder(0, 0, page = HomeTile.DOCK_PAGE))
        assertSame(docked, HomeGrid.resizingFolder(docked, "f", span = 2))
        val underTheCard = home(folder(0, 0)).copy(showMedia = true, mediaRow = 1)
        assertSame("the media card keeps its row", underTheCard, HomeGrid.resizingFolder(underTheCard, "f", span = 2))
    }

    @Test
    fun `a large folder moves whole, over its own cells too, and shrinks into the dock`() {
        val before = home(folder(0, 0, span = 2), app("a", 3, 0))
        assertEquals(CellRect(1, 1, 2, 2), HomeGrid.moving(before, key, 0, 1, 1).folderRect())
        assertSame("one of its cells is taken", before, HomeGrid.moving(before, key, 0, 2, 0))
        assertSame("off the grid", before, HomeGrid.moving(before, key, 0, 3, 3))
        val docked = HomeGrid.moving(before, key, HomeTile.DOCK_PAGE, 2, 0)
        assertEquals(HomeTile.DOCK_PAGE, docked.folderTile().page)
        assertEquals(CellRect(2, 0), docked.folderRect())
    }

    @Test
    fun `an app joins a large folder over any of its cells, and the folder stays large`() {
        val before = home(folder(0, 0, span = 2), app("a", 3, 0))
        val target = DropTarget.Cell(0, 1, 1)
        assertEquals(DropOutcome.Accepted(joins = key), dropOutcome(before, HomeItemKey.App("a"), null, target))
        val after = homeAfterDrop(before, HomeItemKey.App("a"), null, target)
        assertEquals(listOf("m1", "m2", "a"), after.folderTile().folder?.appIds)
        assertEquals(CellRect(0, 0, 2, 2), after.folderRect())
        assertEquals("a member over its own folder goes back", DropOutcome.PutBack, dropOutcome(before, HomeItemKey.App("m1"), "f", target))
    }

    @Test
    fun `a large folder dropped a cell along moves, reflows what it covers, and stays on the grid`() {
        val before = home(folder(0, 0, span = 2), app("a", 3, 0))
        assertEquals(DropOutcome.Accepted(), dropOutcome(before, key, null, DropTarget.Cell(0, 1, 1)))
        assertEquals(CellRect(1, 1, 2, 2), homeAfterDrop(before, key, null, DropTarget.Cell(0, 1, 1)).folderRect())
        assertEquals(DropOutcome.PutBack, dropOutcome(before, key, null, DropTarget.Cell(0, 0, 0)))
        val reflowed = homeAfterDrop(before, key, null, DropTarget.Cell(0, 2, 0))
        assertTrue("an app it lands on makes room", HomeGrid.keepsEveryItem(before, reflowed))
        assertEquals(CellRect(2, 0, 2, 2), reflowed.folderRect())
        assertEquals("off the grid", DropOutcome.Refused, dropOutcome(before, key, null, DropTarget.Cell(0, 3, 0)))
        assertEquals("a tile that is not drawn makes way", DropOutcome.Accepted(), dropOutcome(before, key, null, DropTarget.Cell(0, 2, 0)) { tile -> tile.appId != "a" })
    }

    @Test
    fun `a large folder left with one app becomes that app in its first cell, and undo makes it large again`() {
        val before = home(folder(1, 1, span = 2))
        val dissolved = HomeGrid.removingFromFolder(before, "f", "m1")
        val left = dissolved.tiles.orEmpty().single()
        assertEquals("m2", left.appId)
        assertEquals(CellRect(1, 1), left.rect)
        assertTrue(dissolved.isStable())
        val source = before.folderTile()
        assertEquals(CellRect(1, 1, 2, 2), HomeGrid.restoringToFolder(dissolved, source, "m1").folderRect())
        val filled = dissolved.copy(tiles = dissolved.tiles.orEmpty() + app("a", 2, 2))
        assertEquals("small where its cells were taken meanwhile", CellRect(1, 1), HomeGrid.restoringToFolder(filled, source, "m1").folderRect())
    }

    @Test
    fun `a removed large folder comes back large, elsewhere if it must`() {
        val before = home(folder(0, 0, span = 2))
        val gone = HomeGrid.removing(before, key)
        assertEquals(before, HomeGrid.restoringTile(gone, before.folderTile()))
        val taken = gone.copy(tiles = listOf(app("a", 1, 1)))
        assertEquals(CellRect(2, 0, 2, 2), HomeGrid.restoringTile(taken, before.folderTile()).folderRect())
    }

    @Test
    fun `a new grid keeps a large folder large while a page has room`() {
        val before = home(folder(2, 3, span = 2), app("a", 0, 0))
        val smaller = HomeGrid.withGrid(before, columns = 3, rows = 4) as HomeResult.Placed
        assertEquals(2, smaller.home.folderTile().spanX)
        assertTrue(smaller.home.isStable())
        assertTrue(HomeGrid.keepsEveryItem(before, smaller.home))
    }

    @Test
    fun `a large folder with no room left at its size shrinks before it goes unplaced`() {
        val pages = HomeSettings.MAX_PAGES
        // Every page is full but for one free cell, and the folder sits off the grid.
        val apps = (0 until pages).flatMap { page ->
            (0 until 5).flatMap { y -> (0 until 4).map { x -> app("a-$page-$x-$y", x, y, page) } }
        }.filterNot { tile -> tile.x == 3 && tile.y == 4 }
        val read = home(folder(3, 4, span = 2), *apps.toTypedArray(), pageCount = pages).normalized(emptyList())
        assertEquals(CellRect(3, 4), read.folderRect())
        assertTrue(read.isStable())
    }
}
