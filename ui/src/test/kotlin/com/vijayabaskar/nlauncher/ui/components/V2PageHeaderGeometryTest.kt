package com.vijayabaskar.nlauncher.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V2PageHeaderGeometryTest {
    private val header = V2PageHeaderGeometry(titleHeight = 40, handover = 12)

    @Test
    fun theTitleIsWholeUntilThePageScrolls() {
        assertEquals(0f, header.titleProgressAt(-20f), 0f)
        assertEquals(0f, header.titleProgressAt(0f), 0f)
    }

    @Test
    fun theTitleMorphsInStepWithTheScroll() {
        assertEquals(0.25f, header.titleProgressAt(13f), 0.001f)
        assertEquals(0.5f, header.titleProgressAt(26f), 0.001f)
        assertEquals(0.75f, header.titleProgressAt(39f), 0.001f)
        assertEquals(1f, header.titleProgressAt(52f), 0f)
        assertEquals(1f, header.titleProgressAt(Float.POSITIVE_INFINITY), 0f)
    }

    @Test
    fun theTitleShrinksAndMovesWithItsProgress() {
        assertEquals(1f, header.titleScaleAt(0f, barScale = 0.6f), 0f)
        assertEquals(0.8f, header.titleScaleAt(0.5f, barScale = 0.6f), 0.001f)
        assertEquals(0.6f, header.titleScaleAt(1f, barScale = 0.6f), 0f)
        assertEquals(-36f, header.titleShiftAt(0f, restShift = -36f), 0f)
        assertEquals(-18f, header.titleShiftAt(0.5f, restShift = -36f), 0.001f)
        assertEquals(0f, header.titleShiftAt(1f, restShift = -36f), 0f)
    }

    @Test
    fun aPageScrolledPastItsUnmeasuredTitleStillCollapses() {
        val unmeasured = V2PageHeaderGeometry(titleHeight = 0, handover = 12)
        assertEquals(0f, unmeasured.titleProgressAt(0f), 0f)
        assertEquals(1f, unmeasured.titleProgressAt(Float.POSITIVE_INFINITY), 0f)
        assertNull(unmeasured.restFor(5f))
    }

    @Test
    fun aPageNeverRestsPartWayThroughItsHeader() {
        assertEquals(0, header.restFor(1f))
        assertEquals(0, header.restFor(25f))
        assertEquals(52, header.restFor(26f))
        assertEquals(52, header.restFor(51f))
    }

    @Test
    fun aPageThatStopsOutsideItsHeaderIsLeftAlone() {
        assertNull(header.restFor(-300f))
        assertNull(header.restFor(0f))
        assertNull(header.restFor(52f))
        assertNull(header.restFor(900f))
    }

    @Test
    fun onlyAFlingLongerThanTheHeaderKeepsItsOwnSlowdown() {
        assertFalse(header.isLongFling(-52f))
        assertTrue(header.isLongFling(-53f))
        assertTrue(header.isLongFling(400f))
    }
}
