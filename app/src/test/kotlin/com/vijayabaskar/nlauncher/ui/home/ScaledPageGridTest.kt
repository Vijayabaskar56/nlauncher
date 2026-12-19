package com.vijayabaskar.nlauncher.ui.home

import org.junit.Assert.assertEquals
import org.junit.Test

class ScaledPageGridTest {
    private val frame = PageFrame(left = 0f, top = 100f, width = 400f, height = 600f, padH = 20f)
    private val cells = PageCells(cellWidth = 80f, cellHeight = 100f, gap = 10f, columns = 4, rows = 5)

    @Test
    fun atRestTheGridSitsAtThePagesInset() {
        val grid = scaledPageGrid(frame, cells, 1f)
        assertEquals(20f, grid.left, 0.001f)
        assertEquals(100f, grid.top, 0.001f)
        assertEquals(80f, grid.cellWidth, 0.001f)
    }

    @Test
    fun theEditZoomShrinksTheGridAboutThePageCentre() {
        val grid = scaledPageGrid(frame, cells, 0.5f)
        assertEquals(200f + (20f - 200f) * 0.5f, grid.left, 0.001f)
        assertEquals(400f + (100f - 400f) * 0.5f, grid.top, 0.001f)
        assertEquals(40f, grid.cellWidth, 0.001f)
        assertEquals(50f, grid.cellHeight, 0.001f)
        assertEquals(5f, grid.gap, 0.001f)
    }

    @Test
    fun aFingerOnAZoomedCellFindsThatCell() {
        val grid = scaledPageGrid(frame, cells, EditCardScale)
        val layout = DropLayout(
            pageLeft = grid.left,
            pageTop = grid.top,
            cellWidth = grid.cellWidth,
            cellHeight = grid.cellHeight,
            gap = grid.gap,
            columns = 4,
            rows = 5,
        )
        // The centre of cell (2, 3) in the unscaled page, mapped through the zoom.
        val unscaledX = 20f + 2 * 90f + 40f
        val unscaledY = 100f + 3 * 110f + 50f
        val x = 200f + (unscaledX - 200f) * EditCardScale
        val y = 400f + (unscaledY - 400f) * EditCardScale
        assertEquals(DropTarget.Cell(0, 2, 3), DropRules.targetAt(x, y, layout))
    }
}
