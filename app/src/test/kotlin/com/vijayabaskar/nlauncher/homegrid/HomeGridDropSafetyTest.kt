package com.vijayabaskar.nlauncher.homegrid

import com.vijayabaskar.nlauncher.settings.HomeFolder
import com.vijayabaskar.nlauncher.settings.HomeLayout
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.settings.TileKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeGridDropSafetyTest {
    private fun app(id: String, page: Int, x: Int, y: Int) =
        HomeTile(kind = TileKind.App, page = page, x = x, y = y, appId = id)

    private fun widget(id: Int, page: Int, x: Int, y: Int, spanX: Int = 2, spanY: Int = 2) = PlacedWidget(
        appWidgetId = id,
        provider = "com.example/.W$id",
        heightDp = 120,
        page = page,
        x = x,
        y = y,
        spanX = spanX,
        spanY = spanY,
    )

    private fun home(
        tiles: List<HomeTile> = listOf(app("a", 0, 0, 2), app("b", 0, 1, 2), app("d", HomeTile.DOCK_PAGE, 0, 0)),
        widgets: List<PlacedWidget> = listOf(widget(7, 0, 0, 3)),
    ) = HomeSettings(
        showClock = true,
        showMedia = false,
        pageCount = 2,
        layout = HomeLayout(columns = 4, rows = 6, iconScalePercent = 100, showLabels = true),
        tiles = tiles,
        widgets = widgets,
    ).normalized(emptyList())

    @Test
    fun aMoveKeepsEveryItem() {
        val before = home()
        val after = HomeGrid.moving(before, HomeItemKey.Widget(7), 1, 0, 0)
        assertTrue(HomeGrid.keepsEveryItem(before, after))
        assertSame(after, HomeGrid.guardedDrop(before, after))
    }

    @Test
    fun aFolderMergeKeepsEveryApp() {
        val before = home()
        val after = HomeGrid.droppingOnTile(before, HomeItemKey.App("b"), HomeItemKey.App("a"))
        assertTrue(HomeGrid.keepsEveryItem(before, after))
    }

    @Test
    fun aResultMissingAnAppOrAWidgetIsRefused() {
        val before = home()
        val lostApp = before.copy(tiles = before.tiles.orEmpty().filterNot { it.appId == "b" })
        val lostWidget = before.copy(widgets = emptyList())
        assertFalse(HomeGrid.keepsEveryItem(before, lostApp))
        assertFalse(HomeGrid.keepsEveryItem(before, lostWidget))
        assertSame(before, HomeGrid.guardedDrop(before, lostApp))
        assertSame(before, HomeGrid.guardedDrop(before, lostWidget))
    }

    @Test
    fun aResultThatUnplacesAnItemIsRefused() {
        val before = home()
        val unplaced = before.copy(widgets = listOf(widget(7, 0, -1, -1)))
        assertFalse(HomeGrid.keepsEveryItem(before, unplaced))
    }

    @Test
    fun aResultWithOverlappingItemsIsRefused() {
        val before = home()
        val overlapping = before.copy(tiles = before.tiles.orEmpty().map { if (it.appId == "b") it.copy(x = 0, y = 3) else it })
        assertFalse(HomeGrid.keepsEveryItem(before, overlapping))
    }

    @Test
    fun restoringATilePutsItBackInItsOwnCell() {
        val before = home()
        val removed = HomeGrid.removing(before, HomeItemKey.App("b"))
        val tile = before.tiles.orEmpty().first { it.appId == "b" }
        val restored = HomeGrid.restoringTile(removed, tile)
        assertEquals(tile, restored.tiles.orEmpty().first { it.appId == "b" })
    }

    @Test
    fun restoringATileWhoseCellWasTakenFindsAFreeOne() {
        val before = home()
        val tile = before.tiles.orEmpty().first { it.appId == "b" }
        val removed = HomeGrid.removing(before, HomeItemKey.App("b"))
        val taken = removed.copy(tiles = removed.tiles.orEmpty() + app("c", 0, 1, 2))
        val restored = HomeGrid.restoringTile(taken, tile)
        val back = restored.tiles.orEmpty().first { it.appId == "b" }
        assertTrue(back.x >= 0 && back.y >= 0)
        assertFalse(back.page == 0 && back.x == 1 && back.y == 2)
        assertTrue(HomeGrid.keepsEveryItem(taken, restored))
    }

    @Test
    fun restoringAFolderKeepsItsMembers() {
        val folder = HomeTile(
            kind = TileKind.Folder,
            page = 0,
            x = 2,
            y = 2,
            folder = HomeFolder(id = "f", title = "Tools", appIds = listOf("x", "y")),
        )
        val before = home(tiles = home().tiles.orEmpty() + folder)
        val removed = HomeGrid.removing(before, HomeItemKey.Folder("f"))
        val restored = HomeGrid.restoringTile(removed, folder)
        assertEquals(folder, restored.tiles.orEmpty().first { it.folder?.id == "f" })
    }

    @Test
    fun restoringADockTileGoesBackToItsSlot() {
        val before = home()
        val tile = before.tiles.orEmpty().first { it.appId == "d" }
        val removed = HomeGrid.removing(before, HomeItemKey.App("d"))
        assertEquals(tile, HomeGrid.restoringTile(removed, tile).tiles.orEmpty().first { it.appId == "d" })
    }

    @Test
    fun restoringAWidgetPutsItBackOrFindsRoom() {
        val before = home()
        val placed = before.widgets.first { it.appWidgetId == 7 }
        val removed = HomeGrid.removing(before, HomeItemKey.Widget(7))
        assertEquals(placed, HomeGrid.restoringWidget(removed, placed).widgets.first { it.appWidgetId == 7 })

        val blocked = removed.copy(tiles = removed.tiles.orEmpty() + app("z", 0, 0, 3))
        val moved = HomeGrid.restoringWidget(blocked, placed).widgets.first { it.appWidgetId == 7 }
        assertTrue(moved.x >= 0 && moved.y >= 0)
        assertTrue(HomeGrid.keepsEveryItem(blocked, HomeGrid.restoringWidget(blocked, placed)))
    }

    @Test
    fun restoringSomethingAlreadyOnHomeChangesNothing() {
        val before = home()
        val tile = before.tiles.orEmpty().first { it.appId == "a" }
        assertSame(before, HomeGrid.restoringTile(before, tile))
        assertSame(before, HomeGrid.restoringWidget(before, before.widgets.first { it.appWidgetId == 7 }))
    }
}
