package com.vijayabaskar.nlauncher.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ItemPopupRulesTest {
    private fun place(item: PxRect, width: Float = 200f, height: Float = 80f) = itemPopupPlacement(
        item = item,
        popupWidth = width,
        popupHeight = height,
        screenWidth = 400f,
        screenHeight = 800f,
        gap = 8f,
        margin = 16f,
    )

    @Test
    fun thePopupSitsRightAboveTheItemCentredOnIt() {
        val placement = place(PxRect(left = 150f, top = 400f, right = 250f, bottom = 500f))
        assertTrue(placement.above)
        assertEquals(100f, placement.x)
        assertEquals(400f - 8f - 80f, placement.y)
    }

    @Test
    fun withNoRoomAboveItGoesRightBelow() {
        val placement = place(PxRect(left = 150f, top = 40f, right = 250f, bottom = 140f))
        assertFalse(placement.above)
        assertEquals(148f, placement.y)
    }

    @Test
    fun itStaysInsideTheScreenSides() {
        assertEquals(16f, place(PxRect(left = 0f, top = 400f, right = 60f, bottom = 460f)).x)
        assertEquals(400f - 16f - 200f, place(PxRect(left = 360f, top = 400f, right = 400f, bottom = 460f)).x)
    }

    @Test
    fun aScreenTallItemGetsThePopupOverItsTopInsideTheScreen() {
        val placement = place(PxRect(left = 0f, top = 20f, right = 400f, bottom = 790f))
        assertTrue(placement.y >= 16f)
        assertTrue(placement.y + 80f <= 800f - 16f)
    }

    @Test
    fun theArrowPointsAtTheItemCentreWithinThePopup() {
        val placement = place(PxRect(left = 0f, top = 400f, right = 60f, bottom = 460f))
        assertEquals(30f - 16f, placement.pointerX)
    }
}
