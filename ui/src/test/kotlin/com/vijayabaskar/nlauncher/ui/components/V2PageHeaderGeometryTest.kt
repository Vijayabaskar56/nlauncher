package com.vijayabaskar.nlauncher.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V2PageHeaderGeometryTest {
    private val header = V2PageHeaderGeometry(titleHeight = 40, handover = 12)

    @Test
    fun theBarStaysEmptyWhileAnyOfTheBigTitleShows() {
        for (scrolled in 0..40) assertEquals("at $scrolled", 0f, header.barTitleAt(scrolled.toFloat()), 0f)
    }

    @Test
    fun theBarTitleFollowsTheScrollOnceTheBigTitleIsGone() {
        assertEquals(0.25f, header.barTitleAt(43f), 0.001f)
        assertEquals(0.5f, header.barTitleAt(46f), 0.001f)
        assertEquals(1f, header.barTitleAt(52f), 0f)
        assertEquals(1f, header.barTitleAt(Float.POSITIVE_INFINITY), 0f)
    }

    @Test
    fun aPageScrolledPastItsUnmeasuredTitleStillShowsTheBarTitle() {
        val unmeasured = V2PageHeaderGeometry(titleHeight = 0, handover = 12)
        assertEquals(0f, unmeasured.barTitleAt(0f), 0f)
        assertEquals(1f, unmeasured.barTitleAt(Float.POSITIVE_INFINITY), 0f)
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
