package com.vijayabaskar.nlauncher.ui.home

import com.vijayabaskar.nlauncher.homegrid.HomeGrid
import com.vijayabaskar.nlauncher.homegrid.HomeItemKey
import com.vijayabaskar.nlauncher.homegrid.normalized
import com.vijayabaskar.nlauncher.settings.HomeFolder
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.settings.TileKind
import org.junit.Assert.assertEquals
import org.junit.Test

class UndoRulesTest {
    private val widget = PlacedWidget(appWidgetId = 7, provider = "search/.Widget", page = 0, x = 0, y = 3, spanX = 4, spanY = 1)
    private val home = HomeSettings(showClock = true, showMedia = true, tiles = emptyList(), widgets = listOf(widget)).normalized(emptyList())

    private fun pending(widget: PlacedWidget) = PendingUndo(label = "Search", tile = null, widget = widget, sequence = 1)

    @Test
    fun `Undo before the removal's write lands restores rather than freeing the widget id`() {
        // Home still shows the widget: the removal was asked for but DataStore has not emitted yet.
        assertEquals(UndoOutcome.Restore, undoOutcome(latest = home, pending = pending(widget)))
    }

    @Test
    fun `Undo after the removal landed restores into the widget's own cells`() {
        val removed = HomeGrid.removing(home, HomeItemKey.Widget(widget.appWidgetId))
        assertEquals(UndoOutcome.Restore, undoOutcome(latest = removed, pending = pending(widget)))
    }

    private fun folderOf(vararg apps: String) = HomeTile(
        kind = TileKind.Folder,
        page = 0,
        x = 2,
        y = 3,
        folder = HomeFolder(id = "f", title = "Tools", appIds = apps.toList()),
    )

    private fun homeOf(vararg tiles: HomeTile) =
        HomeSettings(showClock = false, showMedia = false, pageCount = 1, tiles = tiles.toList(), widgets = emptyList())

    private fun app(id: String, x: Int, y: Int, page: Int = 0) = HomeTile(TileKind.App, page = page, x = x, y = y, appId = id)

    private fun removedMember(folder: HomeTile, appId: String) =
        PendingUndo(label = appId, tile = null, widget = null, sequence = 1, member = RemovedMember(folder, appId))

    @Test
    fun `a member taken out of a folder comes back to its own place in it`() {
        val before = homeOf(folderOf("a", "b", "c"))
        val pending = removedMember(folderOf("a", "b", "c"), "b")

        val removed = pending.removedFrom(before)
        assertEquals(listOf("a", "c"), removed.tiles.orEmpty().single().folder?.appIds)
        assertEquals(before, pending.restoredTo(removed))
        assertEquals("while it is still there, nothing is added", before, pending.restoredTo(before))
        assertEquals(UndoOutcome.Restore, undoOutcome(before, pending))
    }

    @Test
    fun `a member keeps its order among those still there`() {
        val pending = removedMember(folderOf("a", "b", "c", "d"), "c")
        val edited = homeOf(folderOf("d", "a", "new"))
        assertEquals(listOf("d", "a", "c", "new"), pending.restoredTo(edited).tiles.orEmpty().single().folder?.appIds)
        val first = removedMember(folderOf("a", "b", "c"), "a")
        assertEquals(listOf("a", "b", "c"), first.restoredTo(homeOf(folderOf("b", "c"))).tiles.orEmpty().single().folder?.appIds)
    }

    @Test
    fun `a folder that dissolved comes back as it was`() {
        val before = homeOf(folderOf("a", "b"))
        val pending = removedMember(folderOf("a", "b"), "a")

        val removed = pending.removedFrom(before)
        assertEquals(listOf("b"), removed.tiles.orEmpty().map { tile -> tile.appId })
        assertEquals(before, pending.restoredTo(removed))
        assertEquals(UndoOutcome.Restore, undoOutcome(removed, pending))
    }

    @Test
    fun `a dissolved folder comes back around its last app wherever that is now`() {
        val pending = removedMember(folderOf("a", "b"), "a")
        val restored = pending.restoredTo(homeOf(app("b", x = 1, y = 1)))
        val folder = restored.tiles.orEmpty().single()
        assertEquals(listOf("a", "b"), folder.folder?.appIds)
        assertEquals(1 to 1, folder.x to folder.y)
    }

    @Test
    fun `with the whole folder gone the member comes back as a tile, or not at all on a full Home`() {
        val pending = removedMember(folderOf("a", "b"), "a")
        val restored = pending.restoredTo(homeOf(app("other", x = 0, y = 0)))
        assertEquals(app("a", x = 2, y = 3), restored.tiles.orEmpty().last())

        val full = (0 until HomeSettings.MAX_PAGES).flatMap { page ->
            (0 until 5).flatMap { y -> (0 until 4).map { x -> app("fill-$page-$x-$y", x, y, page) } }
        }
        val latest = homeOf(*full.toTypedArray()).copy(pageCount = HomeSettings.MAX_PAGES)
        assertEquals(UndoOutcome.NoRoom, undoOutcome(latest, pending))
    }

    @Test
    fun `Undo with every page full has no room`() {
        val full = (0 until HomeSettings.MAX_PAGES).flatMap { page ->
            // Page 0 keeps row 1 for the media card.
            (0 until 5).filterNot { row -> page == 0 && row == 1 }.map { row ->
                PlacedWidget(appWidgetId = 100 + page * 10 + row, provider = "other/.Widget", page = page, x = 0, y = row, spanX = 4, spanY = 1)
            }
        }
        val latest = home.copy(widgets = full, pageCount = HomeSettings.MAX_PAGES)
        assertEquals(UndoOutcome.NoRoom, undoOutcome(latest = latest, pending = pending(widget)))
    }
}
