package com.vijayabaskar.nlauncher.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DragRulesTest {
    private val originX = 10f
    private val originY = 20f
    private val cellWidth = 90f
    private val cellHeight = 100f
    private val gap = 8f

    private fun cellAt(x: Float, y: Float, columns: Int = 4, rows: Int = 5): GridCell? =
        cellAt(x, y, originX, originY, cellWidth, cellHeight, gap, columns, rows)

    @Test
    fun `cellAt finds cells with floor division`() {
        assertEquals(GridCell(0, 0), cellAt(originX, originY))

        val x = originX + 2 * (cellWidth + gap) + 45f
        val y = originY + 3 * (cellHeight + gap) + 50f
        assertEquals(GridCell(2, 3), cellAt(x, y))

        // A point in the gap after column 0 still floors to column 0.
        assertEquals(GridCell(0, 0), cellAt(originX + cellWidth + gap / 2f, originY))
    }

    @Test
    fun `cellAt includes the far edges and is null outside the grid`() {
        val lastRight = originX + 4 * cellWidth + 3 * gap
        val lastBottom = originY + 5 * cellHeight + 4 * gap
        assertEquals(GridCell(3, 4), cellAt(lastRight, lastBottom))

        assertNull(cellAt(lastRight + 0.1f, lastBottom))
        assertNull(cellAt(originX, lastBottom + 0.1f))
        assertNull(cellAt(originX - 0.1f, originY))
        assertNull(cellAt(originX, originY - 0.1f))
        assertNull(cellAt(originX, originY, columns = 0, rows = 5))
    }

    @Test
    fun `targetAt prefers the drag bar over the dock and the dock over a cell`() {
        val bar = BarHit(DragBarAction.Remove, left = 50f, top = 50f, right = 70f, bottom = 70f)
        val overlapping = DropLayout(
            barHits = listOf(bar),
            dockLeft = 0f,
            dockTop = 0f,
            dockCellPitch = 100f,
            dockSlots = 3,
            dockHeight = 100f,
            page = 0,
            pageLeft = 0f,
            pageTop = 0f,
            cellWidth = 100f,
            cellHeight = 100f,
            gap = 0f,
            columns = 3,
            rows = 3,
        )
        assertEquals(DropTarget.Bar(DragBarAction.Remove), DropRules.targetAt(60f, 60f, overlapping))
        val noBar = overlapping.copy(barHits = emptyList())
        assertEquals(DropTarget.Dock(0), DropRules.targetAt(60f, 60f, noBar))
        assertEquals(DropTarget.Cell(page = 0, x = 0, y = 1), DropRules.targetAt(60f, 160f, noBar))
        assertEquals(DropTarget.None, DropRules.targetAt(400f, 60f, noBar))
    }

    @Test
    fun `a bar hit includes its edges and only its action`() {
        val bar = BarHit(DragBarAction.Uninstall, left = 10f, top = 20f, right = 50f, bottom = 40f)
        val layout = DropLayout(barHits = listOf(bar), columns = 0, rows = 0)
        assertEquals(DropTarget.Bar(DragBarAction.Uninstall), DropRules.targetAt(10f, 20f, layout))
        assertEquals(DropTarget.Bar(DragBarAction.Uninstall), DropRules.targetAt(50f, 40f, layout))
        assertEquals(DropTarget.None, DropRules.targetAt(50.1f, 40f, layout))
        assertEquals(DropTarget.None, DropRules.targetAt(10f, 40.1f, layout))
    }

    @Test
    fun `the dock is one row of slots with inclusive edges`() {
        val layout = DropLayout(
            dockLeft = 16f,
            dockTop = 500f,
            dockCellPitch = 98f,
            dockSlots = 4,
            dockHeight = 100f,
            pageLeft = 16f,
            pageTop = 0f,
            cellWidth = 90f,
            cellHeight = 100f,
            gap = 8f,
            columns = 4,
            rows = 4,
        )
        assertEquals(DropTarget.Dock(0), DropRules.targetAt(16f, 500f, layout))
        assertEquals(DropTarget.Dock(0), DropRules.targetAt(61f, 550f, layout))
        assertEquals(DropTarget.Dock(2), DropRules.targetAt(16f + 2 * 98f + 45f, 550f, layout))
        assertEquals(DropTarget.Dock(3), DropRules.targetAt(16f + 3 * 98f + 90f, 600f, layout))
        assertEquals(DropTarget.None, DropRules.targetAt(16f + 3 * 98f + 90.1f, 550f, layout))
        assertEquals(DropTarget.None, DropRules.targetAt(61f, 600.1f, layout))
    }

    @Test
    fun `the dock drop area uses dockHeight rather than cellHeight`() {
        val layout = DropLayout(
            dockLeft = 16f,
            dockTop = 500f,
            dockCellPitch = 98f,
            dockSlots = 4,
            dockHeight = 120f,
            pageLeft = 16f,
            pageTop = 0f,
            cellWidth = 90f,
            cellHeight = 90f,
            gap = 8f,
            columns = 4,
            rows = 4,
        )
        // The dock is taller than a page cell: past cellHeight is still a dock slot.
        assertEquals(DropTarget.Dock(0), DropRules.targetAt(20f, 500f + 90f, layout))
        assertEquals(DropTarget.Dock(0), DropRules.targetAt(20f, 500f + 110f, layout))
        assertEquals(DropTarget.None, DropRules.targetAt(20f, 500f + 120.1f, layout))

        // And a shorter dock stops at its own height, before the cell height runs out.
        val short = layout.copy(dockHeight = 70f)
        assertEquals(DropTarget.None, DropRules.targetAt(20f, 500f + 75f, short))
    }

    @Test
    fun `the media card's row on page 0 is no drop cell`() {
        val layout = DropLayout(
            page = 0,
            pageLeft = 0f,
            pageTop = 0f,
            cellWidth = 100f,
            cellHeight = 100f,
            gap = 0f,
            columns = 3,
            rows = 5,
            reservedRow = 1,
        )
        assertEquals(DropTarget.Cell(page = 0, x = 0, y = 0), DropRules.targetAt(50f, 50f, layout))
        assertEquals(DropTarget.None, DropRules.targetAt(50f, 150f, layout))
        assertEquals(DropTarget.Cell(page = 0, x = 0, y = 2), DropRules.targetAt(50f, 250f, layout))
        assertEquals(DropTarget.Cell(page = 1, x = 0, y = 0), DropRules.targetAt(50f, 50f, layout.copy(page = 1)))
    }

    /** A 4 x 5 page of 100 px cells, a dock of four 80 px slots under it, and one bar action. */
    private val heldLayout = DropLayout(
        barHits = listOf(BarHit(DragBarAction.Remove, left = 0f, top = 0f, right = 100f, bottom = 40f)),
        dockLeft = 0f,
        dockTop = 550f,
        dockCellPitch = 110f,
        dockSlots = 4,
        dockHeight = 90f,
        dockSlotWidth = 80f,
        page = 1,
        pageLeft = 0f,
        pageTop = 0f,
        cellWidth = 100f,
        cellHeight = 100f,
        gap = 10f,
        columns = 4,
        rows = 5,
        reservedRow = 1,
    )

    private fun held(
        center: Pair<Float, Float>,
        finger: Pair<Float, Float> = center,
        spanX: Int = 1,
        spanY: Int = 1,
        layout: DropLayout = heldLayout,
    ): DropTarget = DropRules.targetFor(finger.first, finger.second, center.first, center.second, spanX, spanY, layout)

    @Test
    fun `a held item lands on the cell its own centre is over, wherever the finger holds it`() {
        assertEquals(DropTarget.Cell(1, 1, 2), held(center = 160f to 270f))
        assertEquals(DropTarget.Cell(1, 1, 2), held(center = 160f to 270f, finger = 205f to 315f))
    }

    @Test
    fun `a wide item lands on the cells it is nearest to`() {
        // 2 x 2 over cells (1,1)..(2,2): its middle is the corner they share.
        assertEquals(DropTarget.Cell(1, 1, 1), held(center = 215f to 215f, spanX = 2, spanY = 2))
        assertEquals(DropTarget.Cell(1, 1, 1), held(center = 265f to 170f, spanX = 2, spanY = 2))
        assertEquals(DropTarget.Cell(1, 2, 1), held(center = 275f to 215f, spanX = 2, spanY = 2))
    }

    @Test
    fun `a wide item held near an edge stays inside the grid`() {
        assertEquals(DropTarget.Cell(1, 0, 0), held(center = 20f to 60f, spanX = 2, spanY = 2))
        assertEquals(DropTarget.Cell(1, 2, 3), held(center = 430f to 535f, spanX = 2, spanY = 2))
        assertEquals(DropTarget.None, held(center = 215f to 215f, spanX = 5))
    }

    @Test
    fun `an item held over a side margin takes the column beside it`() {
        val inset = heldLayout.copy(pageLeft = 24f)
        assertEquals(DropTarget.Cell(1, 3, 2), held(center = 470f to 270f, layout = inset))
        assertEquals(DropTarget.Cell(1, 0, 2), held(center = 4f to 270f, layout = inset))
        assertEquals("not above or below the page", DropTarget.None, held(center = 470f to -20f, layout = inset))
    }

    @Test
    fun `the margin takes a drop whatever size the cells round to`() {
        for (columns in 3..6) {
            for (tenths in 1200..3400) {
                val phone = heldLayout.copy(pageLeft = 63f, cellWidth = tenths / 10f, gap = 26.25f, columns = columns)
                val target = held(center = 5000f to 270f, layout = phone)
                assertEquals("$columns columns of ${phone.cellWidth}", DropTarget.Cell(1, columns - 1, 2), target)
            }
        }
    }

    @Test
    fun `the finger picks a bar action even when the item hangs below it`() {
        assertEquals(DropTarget.Bar(DragBarAction.Remove), held(center = 60f to 160f, finger = 50f to 20f))
        // The item under the bar without the finger on it is still over the page.
        assertEquals(DropTarget.Cell(1, 0, 0), held(center = 50f to 20f, finger = 50f to 60f))
    }

    @Test
    fun `an item over the dock takes the slot nearest its centre`() {
        assertEquals(DropTarget.Dock(0), held(center = 40f to 600f))
        assertEquals(DropTarget.Dock(0), held(center = 90f to 600f))
        assertEquals(DropTarget.Dock(1), held(center = 100f to 600f))
        assertEquals(DropTarget.Dock(3), held(center = 409f to 600f))
    }

    @Test
    fun `an item whose top row would cover the header has no target`() {
        val first = heldLayout.copy(page = 0)
        assertEquals(DropTarget.None, held(center = 215f to 230f, spanX = 2, spanY = 2, layout = first))
        assertEquals(DropTarget.Cell(0, 1, 2), held(center = 215f to 325f, spanX = 2, spanY = 2, layout = first))
    }

    private fun edgeRules() =EdgeFlipRules(bandWidth = 32f, dwellMs = 500L, rearmDistance = 8f, width = 1000f)

    private fun EdgeFlipRules.at(
        x: Float,
        nowMs: Long,
        page: Int = 1,
        pageCount: Int = 3,
        hasPendingPage: Boolean = false,
    ): EdgeFlip? = onDrag(x, page, pageCount, hasPendingPage, nowMs)

    @Test
    fun `edge flips dwell 500ms in the left band and fire once per arming`() {
        val rules = edgeRules()
        assertNull(rules.at(x = 10f, nowMs = 1000L))
        assertNull(rules.at(x = 12f, nowMs = 1499L))
        assertEquals(EdgeFlip.Previous, rules.at(x = 12f, nowMs = 1500L))
        assertNull(rules.at(x = 12f, nowMs = 2000L))
    }

    @Test
    fun `a drag that lifts as it reaches the band never flips`() {
        // A scripted swipe moves straight to the edge and lifts: the band arms but never dwells.
        val rules = edgeRules()
        assertNull(rules.at(x = 600f, nowMs = 0L, page = 1))
        assertNull(rules.at(x = 990f, nowMs = 120L, page = 1))
        rules.onEnd()
        assertNull(rules.at(x = 990f, nowMs = 900L, page = 1))
    }

    @Test
    fun `edge flips dwell 500ms in the right band`() {
        val rules = edgeRules()
        assertNull(rules.at(x = 990f, nowMs = 0L))
        assertNull(rules.at(x = 988f, nowMs = 499L))
        assertEquals(EdgeFlip.Next, rules.at(x = 988f, nowMs = 500L))
        assertNull(rules.at(x = 988f, nowMs = 900L))
    }

    @Test
    fun `no flip past the first page or past the last committed page`() {
        val rules = edgeRules()
        assertNull(rules.at(x = 10f, nowMs = 0L, page = 0))
        assertNull(rules.at(x = 10f, nowMs = 1000L, page = 0))

        val pending = edgeRules()
        assertNull(pending.at(x = 990f, nowMs = 0L, page = 2, hasPendingPage = true))
        assertNull(pending.at(x = 990f, nowMs = 1000L, page = 2, hasPendingPage = true))
    }

    @Test
    fun `the last committed page can ask for the pending page`() {
        val rules = edgeRules()
        assertNull(rules.at(x = 990f, nowMs = 100L, page = 2, hasPendingPage = false))
        assertEquals(EdgeFlip.Next, rules.at(x = 990f, nowMs = 600L, page = 2, hasPendingPage = false))
        assertNull(rules.at(x = 990f, nowMs = 700L, page = 2, hasPendingPage = true))
    }

    @Test
    fun `leaving the band by 8dp rearms after a flip`() {
        val rules = edgeRules()
        assertNull(rules.at(10f, 0L))
        assertEquals(EdgeFlip.Previous, rules.at(10f, 500L))

        // Still armed within 3 dp outside the band.
        assertNull(rules.at(35f, 600L))
        assertNull(rules.at(10f, 700L))

        // 8 dp past the band edge rearms; a fresh 500 ms dwell is needed.
        assertNull(rules.at(40f, 800L))
        assertNull(rules.at(10f, 900L))
        assertNull(rules.at(10f, 1399L))
        assertEquals(EdgeFlip.Previous, rules.at(10f, 1400L))
    }

    @Test
    fun `a finished flip rearms the band for a new dwell`() {
        val rules = edgeRules()
        assertNull(rules.at(10f, 0L))
        assertEquals(EdgeFlip.Previous, rules.at(10f, 500L))
        assertNull(rules.at(10f, 600L))
        rules.onFlipEnded()
        assertNull(rules.at(10f, 700L))
        assertNull(rules.at(10f, 1199L))
        assertEquals(EdgeFlip.Previous, rules.at(10f, 1200L))
    }

    @Test
    fun `ending the drag clears both the dwell and the fired state`() {
        val rules = edgeRules()
        assertNull(rules.at(10f, 0L))
        rules.onEnd()
        assertNull(rules.at(10f, 100L))
        assertNull(rules.at(10f, 599L))
        assertEquals(EdgeFlip.Previous, rules.at(10f, 600L))
        rules.onEnd()
        assertNull(rules.at(10f, 700L))
        assertNull(rules.at(10f, 1199L))
        assertEquals(EdgeFlip.Previous, rules.at(10f, 1200L))
    }

    @Test
    fun `spanFor rounds at half a cell`() {
        assertEquals(1, ResizeRules.spanFor(1, 0.49f, spans = 1..8))
        assertEquals(2, ResizeRules.spanFor(1, 0.5f, spans = 1..8))
        assertEquals(2, ResizeRules.spanFor(2, -0.5f, spans = 1..8))
        assertEquals(1, ResizeRules.spanFor(2, -0.51f, spans = 1..8))
        assertEquals(4, ResizeRules.spanFor(2, 1.5f, spans = 1..8))
    }

    @Test
    fun `spanFor clamps to the provider limits and the grid`() {
        assertEquals(4, ResizeRules.spanFor(1, 5f, ResizeRules.spansWithin(2..4, room = 6)))
        assertEquals(2, ResizeRules.spanFor(3, -5f, ResizeRules.spansWithin(2..4, room = 6)))
        assertEquals(3, ResizeRules.spanFor(2, 5f, ResizeRules.spansWithin(1..8, room = 3)))
    }

    @Test
    fun `spansWithin leaves what the grid has room for, over the provider's minimum`() {
        assertEquals(1..3, ResizeRules.spansWithin(1..8, room = 3))
        assertEquals(2..4, ResizeRules.spansWithin(2..4, room = 6))
        assertEquals(2..2, ResizeRules.spansWithin(3..5, room = 2))
        assertEquals(1..1, ResizeRules.spansWithin(1..4, room = 0))
    }

    @Test
    fun `the resize Done pill sits above the widget when there is room`() {
        val top = ResizeRules.donePillTop(widgetTop = 200f, widgetBottom = 400f, handleReach = 24f, pillHeight = 48f, gap = 8f, areaHeight = 700f)
        assertEquals(144f, top, 0f)
    }

    @Test
    fun `the resize Done pill goes below the widget and its handle when the widget is at the top`() {
        val top = ResizeRules.donePillTop(widgetTop = 0f, widgetBottom = 200f, handleReach = 24f, pillHeight = 48f, gap = 8f, areaHeight = 700f)
        assertEquals(232f, top, 0f)
    }

    @Test
    fun `the resize Done pill stays on screen when the widget fills the page`() {
        val top = ResizeRules.donePillTop(widgetTop = 0f, widgetBottom = 700f, handleReach = 24f, pillHeight = 48f, gap = 8f, areaHeight = 700f)
        assertEquals(0f, top, 0f)
    }

    @Test
    fun `the resize Done pill starts at the widget but never runs off the end`() {
        assertEquals(94f, ResizeRules.donePillStart(widgetStart = 94f, pillWidth = 100f, areaWidth = 364f), 0f)
        assertEquals(264f, ResizeRules.donePillStart(widgetStart = 282f, pillWidth = 100f, areaWidth = 364f), 0f)
        assertEquals(0f, ResizeRules.donePillStart(widgetStart = 10f, pillWidth = 400f, areaWidth = 364f), 0f)
    }

    @Test
    fun `a drop commits the moved value once for the owning pointer`() {
        val drag = DragLifecycle("start")
        assertFalse(drag.isDragging)
        assertTrue(drag.onDown("finger"))
        assertTrue(drag.isDragging)
        drag.onMove("finger", "moved")
        assertEquals("moved", drag.value)

        val commits = mutableListOf<String>()
        assertTrue(drag.onDrop("finger") { commits += it })
        assertFalse(drag.isDragging)
        assertEquals(listOf("moved"), commits)
        assertEquals("moved", drag.value)

        assertFalse(drag.onDrop("finger") { commits += it })
        assertEquals(listOf("moved"), commits)
    }

    @Test
    fun `a second finger is ignored while a drag is active`() {
        val drag = DragLifecycle("start")
        assertTrue(drag.onDown("first"))
        assertFalse(drag.onDown("second"))
        drag.onMove("second", "other")
        assertEquals("start", drag.value)

        val commits = mutableListOf<String>()
        assertFalse(drag.onDrop("second") { commits += it })
        assertTrue(commits.isEmpty())
        assertFalse(drag.onCancel("second"))
        assertTrue(drag.isDragging)

        drag.onMove("first", "next")
        assertEquals("next", drag.value)
        assertTrue(drag.onDrop("first") { commits += it })
        assertEquals(listOf("next"), commits)
    }

    @Test
    fun `cancel restores the value from before the drag`() {
        val drag = DragLifecycle(1)
        assertTrue(drag.onDown("first"))
        drag.onMove("first", 5)
        assertTrue(drag.onCancel("first"))
        assertEquals(1, drag.value)
        assertFalse(drag.isDragging)
        assertFalse(drag.onCancel("first"))
        val commits = mutableListOf<Int>()
        assertFalse(drag.onDrop("first") { commits += it })
        assertTrue(commits.isEmpty())

        // A later drag restores the last committed value, not the constructor's initial one.
        assertTrue(drag.onDown("first"))
        drag.onMove("first", 7)
        assertTrue(drag.onDrop("first") { })
        assertTrue(drag.onDown("second"))
        drag.onMove("second", 9)
        assertTrue(drag.onCancel("second"))
        assertEquals(7, drag.value)
    }
}
