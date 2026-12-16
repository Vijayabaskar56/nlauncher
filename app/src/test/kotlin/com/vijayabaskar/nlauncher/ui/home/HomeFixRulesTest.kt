package com.vijayabaskar.nlauncher.ui.home

import com.vijayabaskar.nlauncher.homegrid.HomeItemKey
import com.vijayabaskar.nlauncher.settings.HomeLayout
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.settings.TileKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeFixRulesTest {
    @Test
    fun `grab offset is the finger cell minus the item's cell`() {
        assertEquals(GridCell(1, 1), grabCellOffset(GridCell(3, 2), itemX = 2, itemY = 1))
        assertEquals(GridCell(0, 0), grabCellOffset(GridCell(2, 1), itemX = 2, itemY = 1))
        assertEquals(GridCell(0, 0), grabCellOffset(null, itemX = 2, itemY = 1))
    }

    @Test
    fun `a grabbed cell target shifts back by the grab offset before the drop`() {
        val layout = DropLayout(
            page = 0,
            pageLeft = 10f,
            pageTop = 20f,
            cellWidth = 90f,
            cellHeight = 100f,
            gap = 10f,
            columns = 4,
            rows = 4,
        )

        val finger = GridCell(3, 2)
        val raw = DropRules.targetAt(
            x = layout.pageLeft + 3 * (layout.cellWidth + layout.gap) + 5f,
            y = layout.pageTop + 2 * (layout.cellHeight + layout.gap) + 5f,
            layout = layout,
        )
        assertEquals(DropTarget.Cell(page = 0, x = 3, y = 2), raw)

        val offset = grabCellOffset(finger, itemX = 2, itemY = 1)
        assertEquals(DropTarget.Cell(page = 0, x = 2, y = 1), raw.withGrabOffset(offset))
        assertEquals(DropTarget.Dock(1), DropTarget.Dock(1).withGrabOffset(offset))
        assertEquals(DropTarget.Bar(DragBarAction.Remove), DropTarget.Bar(DragBarAction.Remove).withGrabOffset(offset))
        assertEquals(DropTarget.None, DropTarget.None.withGrabOffset(offset))
    }

    @Test
    fun `fingerCellAt reads the grid cell at the point`() {
        val layout = DropLayout(
            pageLeft = 10f,
            pageTop = 20f,
            cellWidth = 90f,
            cellHeight = 100f,
            gap = 10f,
            columns = 4,
            rows = 4,
        )
        assertEquals(GridCell(1, 2), layout.fingerCellAt(10f + 1 * 100f + 50f, 20f + 2 * 110f + 50f))
        assertEquals(null, layout.fingerCellAt(5f, 20f))
    }

    @Test
    fun `dropTargetAt returns raw bar and dock hits but shifts cell targets by the grab offset`() {
        val layout = DropLayout(
            dockLeft = 0f,
            dockTop = 300f,
            dockCellPitch = 100f,
            dockSlots = 3,
            dockHeight = 100f,
            page = 0,
            pageLeft = 0f,
            pageTop = 0f,
            cellWidth = 90f,
            cellHeight = 90f,
            gap = 10f,
            columns = 4,
            rows = 4,
        )
        val offset = GridCell(1, 1)
        assertEquals(
            DropTarget.Cell(page = 0, x = 1, y = 1),
            dropTargetAt(x = 2 * 100f + 5f, y = 2 * 100f + 5f, layout = layout, grabOffset = offset),
        )
        assertEquals(DropTarget.Dock(1), dropTargetAt(x = 105f, y = 305f, layout = layout, grabOffset = offset))
    }

    @Test
    fun `provider resize bounds are converted from px before the span math`() {
        // 220 px at density 2.75 is 80 dp; with an 8 dp gap and 98 dp stride that is one cell.
        // Treating the raw pixels as dp would have asked for two cells.
        assertEquals(
            1..1,
            ResizeSpanRules.spanRange(
                minResizePx = 0,
                maxResizePx = 220,
                gapDp = 8f,
                strideDp = 98f,
                density = 2.75f,
                gridSpan = 4,
            ),
        )

        // 150 px min is 54.5 dp (one cell); 600 px max is 218.2 dp (two cells).
        assertEquals(
            1..2,
            ResizeSpanRules.spanRange(
                minResizePx = 150,
                maxResizePx = 600,
                gapDp = 8f,
                strideDp = 98f,
                density = 2.75f,
                gridSpan = 4,
            ),
        )

        // 300 px min is 109.1 dp, which needs a second cell.
        assertEquals(
            2..2,
            ResizeSpanRules.spanRange(
                minResizePx = 300,
                maxResizePx = 600,
                gapDp = 8f,
                strideDp = 98f,
                density = 2.75f,
                gridSpan = 4,
            ),
        )
    }

    @Test
    fun `provider resize bounds fall back to the grid without a density or bounds`() {
        assertEquals(
            1..4,
            ResizeSpanRules.spanRange(
                minResizePx = 0,
                maxResizePx = 0,
                gapDp = 8f,
                strideDp = 98f,
                density = 2.75f,
                gridSpan = 4,
            ),
        )
        assertEquals(
            1..4,
            ResizeSpanRules.spanRange(
                minResizePx = 300,
                maxResizePx = 600,
                gapDp = 8f,
                strideDp = 98f,
                density = 0f,
                gridSpan = 4,
            ),
        )
        assertEquals(
            1..4,
            ResizeSpanRules.spanRange(
                minResizePx = 100,
                maxResizePx = 5000,
                gapDp = 8f,
                strideDp = 98f,
                density = 2.75f,
                gridSpan = 4,
            ),
        )
    }

    @Test
    fun `a rejected gesture never drives or ends the owning drag`() {
        val owner = DragGestureOwner()
        val second = DragGestureOwner()

        assertTrue(owner.onDragStart(owned = true))
        assertTrue(owner.ownsDrag)

        assertFalse(second.onDragStart(owned = false))
        assertFalse(second.ownsDrag)
        assertFalse(second.onDragEnd())
        assertFalse(second.onDragCancel())
        assertTrue(owner.ownsDrag)

        assertTrue(owner.onDragEnd())
        assertFalse(owner.ownsDrag)
        assertFalse(owner.onDragEnd())

        assertTrue(owner.onDragStart(owned = true))
        assertTrue(owner.onDragCancel())
        assertFalse(owner.ownsDrag)
    }

    @Test
    fun `a drop on the item's own cell or dock slot is not a drop`() {
        val home = HomeSettings(
            showClock = false,
            showMedia = false,
            pageCount = 1,
            layout = HomeLayout(columns = 4, rows = 5),
            tiles = listOf(
                HomeTile(kind = TileKind.App, page = 0, x = 2, y = 3, appId = "com.example.app@0"),
                HomeTile(kind = TileKind.App, page = HomeTile.DOCK_PAGE, x = 1, y = 0, appId = "com.example.dock@0"),
            ),
            widgets = listOf(
                PlacedWidget(
                    appWidgetId = 7,
                    provider = "com.example/.Widget",
                    page = 0,
                    x = 1,
                    y = 2,
                    spanX = 2,
                    spanY = 1,
                ),
            ),
        )
        val tileKey = HomeItemKey.App("com.example.app@0")
        val dockKey = HomeItemKey.App("com.example.dock@0")
        val widgetKey = HomeItemKey.Widget(7)

        assertTrue(isDropOnSource(home, tileKey, DropTarget.Cell(page = 0, x = 2, y = 3)))
        assertFalse(isDropOnSource(home, tileKey, DropTarget.Cell(page = 0, x = 3, y = 3)))
        assertFalse(isDropOnSource(home, tileKey, DropTarget.Dock(0)))

        assertTrue(isDropOnSource(home, dockKey, DropTarget.Dock(1)))
        assertFalse(isDropOnSource(home, dockKey, DropTarget.Dock(0)))
        assertFalse(isDropOnSource(home, dockKey, DropTarget.Cell(page = 0, x = 1, y = 0)))

        assertTrue(isDropOnSource(home, widgetKey, DropTarget.Cell(page = 0, x = 1, y = 2)))
        assertFalse(isDropOnSource(home, widgetKey, DropTarget.Cell(page = 0, x = 2, y = 2)))
    }

    @Test
    fun `move to dock finds a free dock slot and move to page finds a free page cell`() {
        val home = HomeSettings(
            showClock = false,
            showMedia = false,
            pageCount = 1,
            layout = HomeLayout(columns = 4, rows = 2),
            tiles = listOf(
                HomeTile(kind = TileKind.App, page = 0, x = 0, y = 0, appId = "com.example.page@0"),
                HomeTile(kind = TileKind.App, page = HomeTile.DOCK_PAGE, x = 1, y = 0, appId = "com.example.dock@0"),
            ),
        )
        val pageKey = HomeItemKey.App("com.example.page@0")
        val dockKey = HomeItemKey.App("com.example.dock@0")

        assertEquals(0, HomeTileMoves.firstFreeDockSlot(home, pageKey))
        val spot = HomeTileMoves.firstFreePageSpot(home, dockKey)
        assertEquals(0, spot?.page)
        assertEquals(1, spot?.rect?.x)
        assertEquals(0, spot?.rect?.y)

        val fullDock = home.copy(
            tiles = listOf(
                HomeTile(kind = TileKind.App, page = 0, x = 0, y = 0, appId = "com.example.page@0"),
            ) + (0 until 4).map { x ->
                HomeTile(kind = TileKind.App, page = HomeTile.DOCK_PAGE, x = x, y = 0, appId = "com.example.dock$x@0")
            },
        )
        assertEquals(null, HomeTileMoves.firstFreeDockSlot(fullDock, pageKey))
    }
}
