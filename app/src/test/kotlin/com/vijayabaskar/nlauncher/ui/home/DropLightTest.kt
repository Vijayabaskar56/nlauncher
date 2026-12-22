package com.vijayabaskar.nlauncher.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The timing and the rings of a drop cell that lights from the middle out. */
class DropLightTest {
    private fun assertLight(expected: Float, ring: Int, elapsedMs: Float) =
        assertEquals("ring $ring at $elapsedMs ms", expected, DropLight.ringLight(ring, elapsedMs), 0.015f)

    @Test
    fun `rings light 20 ms apart and are all lit after 200 ms`() {
        for (ring in 0 until DropLight.Rings) assertLight(0f, ring, 0f)

        assertLight(0.81f, ring = 0, elapsedMs = 33f)
        assertLight(0f, ring = 2, elapsedMs = 33f)
        assertLight(0f, ring = 4, elapsedMs = 33f)

        assertLight(0.99f, ring = 0, elapsedMs = 80f)
        assertLight(0.88f, ring = 2, elapsedMs = 80f)
        assertLight(0f, ring = 4, elapsedMs = 80f)

        assertLight(0.99f, ring = 4, elapsedMs = 160f)
        for (ring in 0 until DropLight.Rings) assertEquals(1f, DropLight.ringLight(ring, DropLight.TotalMs.toFloat()), 0f)
        assertEquals(200, DropLight.TotalMs)
    }

    @Test
    fun `rings run from the middle to the edge at any shape of cell`() {
        for ((columns, rows) in listOf(12 to 14, 27 to 13, 50 to 28, 5 to 5)) {
            assertEquals("the corner", DropLight.Rings - 1, DropLight.ringOf(0, 0, columns, rows))
            assertEquals("the middle", 0, DropLight.ringOf(columns / 2, rows / 2, columns, rows))
            assertEquals("the middle of the far edge", DropLight.Rings - 1, DropLight.ringOf(columns - 1, rows / 2, columns, rows))
            val seen = (0 until rows).flatMap { row -> (0 until columns).map { column -> DropLight.ringOf(column, row, columns, rows) } }
            assertTrue(seen.all { ring -> ring in 0 until DropLight.Rings })
            for (column in columns / 2 until columns - 1) {
                assertTrue(
                    "never back towards the middle",
                    DropLight.ringOf(column + 1, rows / 2, columns, rows) >= DropLight.ringOf(column, rows / 2, columns, rows),
                )
            }
        }
    }

    @Test
    fun `a cell of a single dot lights at once with the middle`() {
        assertEquals(0, DropLight.ringOf(0, 0, columns = 1, rows = 1))
    }
}
