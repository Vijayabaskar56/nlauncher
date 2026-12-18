package com.vijayabaskar.nlauncher.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetMenuRulesTest {
    private fun place(
        widgetLeft: Float = 24f,
        widgetTop: Float = 400f,
        widgetWidth: Float = 176f,
        widgetHeight: Float = 176f,
    ) = widgetMenuPlacement(
        widgetLeft = widgetLeft,
        widgetTop = widgetTop,
        widgetWidth = widgetWidth,
        widgetHeight = widgetHeight,
        menuWidth = 240f,
        menuHeight = 110f,
        screenWidth = 412f,
        screenHeight = 915f,
        gap = 8f,
        margin = 24f,
    )

    @Test
    fun sitsAboveTheWidgetWhenThereIsRoom() {
        val placement = place()

        assertEquals(24f, placement.x)
        assertEquals(282f, placement.y)
        assertTrue(placement.y + 110f <= 400f)
    }

    @Test
    fun sitsBelowTheWidgetWhenThereIsNoRoomAbove() {
        val placement = place(widgetTop = 80f)

        assertEquals(24f, placement.x)
        assertEquals(264f, placement.y)
        assertTrue(placement.y >= 80f + 176f)
    }

    @Test
    fun alignsToTheWidgetEdgeAndStaysInsideTheSides() {
        val placement = place(widgetLeft = 212f, widgetTop = 400f, widgetWidth = 176f)

        assertEquals(148f, placement.x)
        assertTrue(placement.x + 240f <= 412f - 24f)
    }

    @Test
    fun splitsTheGapWithTheWidgetOnEitherSide() {
        val above = place(widgetTop = 300f)
        val below = place(widgetTop = 100f)

        assertEquals(300f - 8f - 110f, above.y)
        assertEquals(100f + 176f + 8f, below.y)
    }
}
