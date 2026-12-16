package com.vijayabaskar.nlauncher.widgets

import com.vijayabaskar.nlauncher.settings.PlacedWidget
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetRulesTest {
    private val first = PlacedWidget(appWidgetId = 1, provider = "a/.One", heightDp = 100)
    private val second = PlacedWidget(appWidgetId = 2, provider = "b/.Two", heightDp = 200)
    private val third = PlacedWidget(appWidgetId = 3, provider = "c/.Three", heightDp = 300)
    private val placed = listOf(first, second, third)

    @Test
    fun `adding puts the widget last`() {
        val added = PlacedWidget(appWidgetId = 4, provider = "d/.Four")
        assertEquals(placed + added, placed.adding(added))
    }

    @Test
    fun `adding an id that is already placed changes nothing`() {
        assertEquals(placed, placed.adding(second.copy(provider = "other/.Widget")))
    }

    @Test
    fun `moving up swaps with the widget above`() {
        assertEquals(listOf(first, third, second), placed.moving(3, MoveDirection.Up))
    }

    @Test
    fun `moving down swaps with the widget below`() {
        assertEquals(listOf(second, first, third), placed.moving(1, MoveDirection.Down))
    }

    @Test
    fun `moving past either end changes nothing`() {
        assertEquals(placed, placed.moving(1, MoveDirection.Up))
        assertEquals(placed, placed.moving(3, MoveDirection.Down))
    }

    @Test
    fun `moving an id that is not placed changes nothing`() {
        assertEquals(placed, placed.moving(9, MoveDirection.Down))
    }

    @Test
    fun `resizing sets only that widget's height`() {
        assertEquals(listOf(first, second.copy(heightDp = 240), third), placed.resizing(2, 240))
    }

    @Test
    fun `resizing keeps the height within the limits`() {
        assertEquals(PlacedWidget.MIN_HEIGHT_DP, placed.resizing(1, 1).first().heightDp)
        assertEquals(PlacedWidget.MAX_HEIGHT_DP, placed.resizing(1, 10_000).first().heightDp)
    }

    @Test
    fun `removing drops only that widget`() {
        assertEquals(listOf(first, third), placed.removing(2))
    }

    @Test
    fun `removing an id that is not placed changes nothing`() {
        assertEquals(placed, placed.removing(9))
    }

    @Test
    fun `a new widget starts at the height its provider asks for, within the limits`() {
        assertEquals(110, initialHeightDp(minHeightDp = 110))
        assertEquals(PlacedWidget.MIN_HEIGHT_DP, initialHeightDp(minHeightDp = 40))
        assertEquals(PlacedWidget.MAX_HEIGHT_DP, initialHeightDp(minHeightDp = 900))
    }

    @Test
    fun `moving stays within the widget's page`() {
        val page0First = PlacedWidget(appWidgetId = 1, provider = "a/.A", page = 0, x = 0, y = 0)
        val page1 = PlacedWidget(appWidgetId = 2, provider = "b/.B", page = 1, x = 0, y = 0)
        val page0Second = PlacedWidget(appWidgetId = 3, provider = "c/.C", page = 0, x = 1, y = 0)
        val mixed = listOf(page0First, page1, page0Second)

        assertEquals(listOf(page0Second, page1, page0First), mixed.moving(1, MoveDirection.Down))
        assertEquals(listOf(page0Second, page1, page0First), mixed.moving(3, MoveDirection.Up))
        assertEquals(listOf(page0First, page1), listOf(page0First, page1).moving(1, MoveDirection.Down))
        assertEquals(listOf(page0First, page1), listOf(page0First, page1).moving(2, MoveDirection.Up))
    }
}
