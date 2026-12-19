package com.vijayabaskar.nlauncher.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeGestureArbiterTest {
    @Test
    fun anIdleHomeAllowsPageSwipesAndPageGestures() {
        val idle = HomeInteraction()
        assertTrue(HomeGestureArbiter.pageSwipeAllowed(idle))
        assertTrue(HomeGestureArbiter.pageGesturesAllowed(idle))
    }

    @Test
    fun aLiftedItemBlocksPageSwipesAndEveryPageGesture() {
        val lifted = HomeInteraction(itemHeld = true)
        assertFalse(HomeGestureArbiter.pageSwipeAllowed(lifted))
        assertFalse(HomeGestureArbiter.pageGesturesAllowed(lifted))
    }

    @Test
    fun editModeKeepsPageSwipesButNotTheGestures() {
        val editing = HomeInteraction(editing = true)
        assertTrue(HomeGestureArbiter.pageSwipeAllowed(editing))
        assertFalse(HomeGestureArbiter.pageGesturesAllowed(editing))
    }

    @Test
    fun theResizeFrameBlocksPageSwipesAndGestures() {
        val resizing = HomeInteraction(resizing = true)
        assertFalse(HomeGestureArbiter.pageSwipeAllowed(resizing))
        assertFalse(HomeGestureArbiter.pageGesturesAllowed(resizing))
    }

    @Test
    fun aTapGestureStartsOnlyOnEmptySpace() {
        val widget = PxRect(left = 0f, top = 100f, right = 200f, bottom = 300f)
        val tile = PxRect(left = 220f, top = 100f, right = 300f, bottom = 200f)
        val items = listOf(widget, tile)
        assertFalse(HomeGestureArbiter.isEmptySpace(50f, 150f, items))
        assertFalse(HomeGestureArbiter.isEmptySpace(250f, 150f, items))
        assertTrue(HomeGestureArbiter.isEmptySpace(250f, 250f, items))
        assertTrue(HomeGestureArbiter.isEmptySpace(50f, 50f, items))
    }

    @Test
    fun itemRectsCoverTilesAndWidgetsOfOnePageInPagePixels() {
        val rects = HomeGestureArbiter.itemRects(
            cells = listOf(CellBox(x = 1, y = 2, spanX = 1, spanY = 1), CellBox(x = 0, y = 0, spanX = 2, spanY = 2)),
            padH = 10f,
            cellWidth = 100f,
            cellHeight = 120f,
            gap = 4f,
        )
        assertEquals(PxRect(left = 114f, top = 248f, right = 214f, bottom = 368f), rects[0])
        assertEquals(PxRect(left = 10f, top = 0f, right = 214f, bottom = 244f), rects[1])
    }
}
