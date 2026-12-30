package com.vijayabaskar.nlauncher.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class OverflowMenuRulesTest {
    private val button = PixelRect(left = 336, top = 837, right = 384, bottom = 885)

    @Test
    fun opensAboveTheButtonWithItsTrailingEdgeAligned() {
        val placement = overflowMenuPlacement(
            anchor = button,
            menuWidth = 240,
            menuHeight = 162,
            boundsWidth = 412,
            boundsHeight = 915,
            gap = 8,
            margin = 16,
        )

        assertEquals(MenuPlacement(x = 144, y = 667), placement)
    }

    @Test
    fun fallsBelowWhenThereIsNoRoomAbove() {
        val topButton = PixelRect(left = 336, top = 36, right = 384, bottom = 84)

        val placement = overflowMenuPlacement(
            anchor = topButton,
            menuWidth = 240,
            menuHeight = 162,
            boundsWidth = 412,
            boundsHeight = 915,
            gap = 8,
            margin = 16,
        )

        assertEquals(MenuPlacement(x = 144, y = 92), placement)
    }

    @Test
    fun clampsTheMenuInsideTheSideMarginsWhenTheButtonIsAtTheEdge() {
        val edgeButton = PixelRect(left = 376, top = 400, right = 404, bottom = 448)

        val placement = overflowMenuPlacement(
            anchor = edgeButton,
            menuWidth = 240,
            menuHeight = 110,
            boundsWidth = 412,
            boundsHeight = 915,
            gap = 8,
            margin = 16,
        )

        assertEquals(156, placement.x)
        assertEquals(282, placement.y)
    }

    @Test
    fun aHeldRowsMenuLinesUpWithItsLeftEdge() {
        val row = PixelRect(left = 70, top = 400, right = 396, bottom = 452)

        val placement = overflowMenuPlacement(
            anchor = row,
            menuWidth = 240,
            menuHeight = 162,
            boundsWidth = 412,
            boundsHeight = 915,
            gap = 8,
            margin = 16,
            alignLeft = true,
        )

        assertEquals(MenuPlacement(x = 70, y = 230), placement)
    }

    @Test
    fun aMenuWiderThanTheBoundsStillStartsAtTheMargin() {
        val placement = overflowMenuPlacement(
            anchor = button,
            menuWidth = 500,
            menuHeight = 110,
            boundsWidth = 412,
            boundsHeight = 915,
            gap = 8,
            margin = 16,
        )

        assertEquals(16, placement.x)
    }
}
