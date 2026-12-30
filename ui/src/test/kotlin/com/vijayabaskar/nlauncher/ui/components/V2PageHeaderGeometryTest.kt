package com.vijayabaskar.nlauncher.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V2PageHeaderGeometryTest {
    private val header = V2PageHeaderGeometry(titleHeight = 36, backGap = 2, barHalf = 24, handover = 12)

    @Test
    fun theTitleIsWholeUntilThePageScrolls() {
        assertEquals(0f, header.titleProgressAt(-20f), 0f)
        assertEquals(0f, header.titleProgressAt(0f), 0f)
    }

    @Test
    fun theTitleMorphsInStepWithTheScrollUntilItReachesTheBar() {
        // travel = backGap 2 + barHalf 24 + half the 36 high title = 44
        assertEquals(44f, header.travel, 0f)
        assertEquals(0.25f, header.titleProgressAt(11f), 0.001f)
        assertEquals(0.5f, header.titleProgressAt(22f), 0.001f)
        assertEquals(0.75f, header.titleProgressAt(33f), 0.001f)
        assertEquals(1f, header.titleProgressAt(44f), 0f)
        assertEquals(1f, header.titleProgressAt(Float.POSITIVE_INFINITY), 0f)
        assertEquals(1f, header.titleProgressAt(header.collapsedAt.toFloat()), 0f)
    }

    @Test
    fun theTitleTracksTheScrollOneForOneAndRestsOnItsBox() {
        assertEquals(44f, header.titleShiftAt(header.titleProgressAt(0f), header.travel), 0f)
        for (scrolled in 1..43) {
            val shift = header.titleShiftAt(header.titleProgressAt(scrolled.toFloat()), header.travel)
            assertEquals("at $scrolled", header.travel - scrolled, shift, 0.001f)
        }
        assertEquals(0f, header.titleShiftAt(header.titleProgressAt(100f), header.travel), 0f)
    }

    @Test
    fun theHeaderRestsOnceTheTitleBoxAndHandoverHaveScrolled() {
        // collapsedAt = backGap 2 + titleHeight 36 + handover 12 = 50
        assertEquals(50, header.collapsedAt)
    }

    @Test
    fun theTitleShrinksAndMovesWithItsProgress() {
        assertEquals(1f, header.titleScaleAt(0f, barScale = 0.6f), 0f)
        assertEquals(0.8f, header.titleScaleAt(0.5f, barScale = 0.6f), 0.001f)
        assertEquals(0.6f, header.titleScaleAt(1f, barScale = 0.6f), 0f)
        assertEquals(44f, header.titleShiftAt(0f, restShift = 44f), 0f)
        assertEquals(22f, header.titleShiftAt(0.5f, restShift = 44f), 0.001f)
        assertEquals(0f, header.titleShiftAt(1f, restShift = 44f), 0f)
    }

    @Test
    fun aPageScrolledPastItsUnmeasuredTitleStillCollapses() {
        val unmeasured = V2PageHeaderGeometry(titleHeight = 0, backGap = 2, barHalf = 24, handover = 12)
        assertEquals(0f, unmeasured.titleProgressAt(0f), 0f)
        assertEquals(1f, unmeasured.titleProgressAt(Float.POSITIVE_INFINITY), 0f)
        assertNull(unmeasured.restFor(5f))
    }

    @Test
    fun aPageNeverRestsPartWayThroughItsHeader() {
        assertEquals(0, header.restFor(1f))
        assertEquals(0, header.restFor(24f))
        assertEquals(50, header.restFor(26f))
        assertEquals(50, header.restFor(49f))
    }

    @Test
    fun aPageThatStopsOutsideItsHeaderIsLeftAlone() {
        assertNull(header.restFor(-300f))
        assertNull(header.restFor(0f))
        assertNull(header.restFor(50f))
        assertNull(header.restFor(900f))
    }

    @Test
    fun onlyAFlingLongerThanTheHeaderKeepsItsOwnSlowdown() {
        assertFalse(header.isLongFling(-50f))
        assertTrue(header.isLongFling(-51f))
        assertTrue(header.isLongFling(400f))
    }
}
