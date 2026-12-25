package com.vijayabaskar.nlauncher.notes.pad

import kotlin.math.max
import kotlin.math.min
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StackTest {
    private val heights = listOf(238f, 166f, 142f, 166f, 166f, 142f, 142f, 142f, 142f, 142f, 142f, 142f, 142f)
    private val stack = Stack(heights.size) { index -> heights[index] }

    /** The board's own sum, card by card. */
    private fun asDrawn(reached: Float): FloatArray {
        var y = 4 + (min(3.8f, reached) - reached) * 58
        return FloatArray(heights.size) { i -> y.also { y += 58 + max(0f, 1 - kotlin.math.abs(reached - i)) * (heights[i] + 8 - 58) } }
    }

    @Test
    fun theOpenCardTakesItsHeightAndTheOthersShowTheirTitles() {
        assertArrayEquals(floatArrayOf(4f, 250f, 308f, 366f), stack.tops(0f, 0..3), 0.01f)
    }

    @Test
    fun aPartOfTheStackStandsWhereTheWholeWouldPutIt() {
        for (step in 0..48) {
            val reached = step / 4f
            for (first in heights.indices) for (last in first..heights.lastIndex) {
                assertArrayEquals("$reached", asDrawn(reached).copyOfRange(first, last + 1), stack.tops(reached, first..last), 0.02f)
            }
        }
    }

    @Test
    fun passedCardsPileUpAndThenLeave() {
        // The open card stands still once four have gone by.
        assertEquals(stack.tops(5f)[5], stack.tops(9f)[9], 0.01f)
        assertTrue(stack.tops(9f)[4] < 0)
        assertEquals(0..8, stack.inSight(0f, 58f * 8))
        assertEquals(4, stack.inSight(9 * 58f, 700f).first)
        assertEquals(12, stack.inSight(9 * 58f, 700f).last)
    }

    @Test
    fun aCardIsCutJustUnderTheNextOnesEdge() {
        assertEquals(82f, stack.shown(0, toNext = 58f), 0f)
        assertEquals("open", 238f, stack.shown(0, toNext = 246f), 0f)
        assertEquals("the last one", 142f, stack.shown(12, toNext = null), 0f)
    }

    @Test
    fun aScrollSettlesOnTheNearestCardAndStopsAtBothEnds() {
        assertEquals(58f, stack.settled(80f), 0f)
        assertEquals(116f, stack.settled(90f), 0f)
        assertEquals(12, stack.front(5_000f))
        assertEquals(0f, stack.reached(-20f), 0f)
        // Room enough: it stops at the last card. On a low page it goes on to what follows.
        assertEquals(12 * 58f, stack.range(height = 800f, after = 106f, clear = 90f), 0f)
        val low = stack.range(height = 300f, after = 106f, clear = 90f)
        assertTrue(low > 12 * 58f)
        assertEquals(low, stack.settled(low), 0f)
    }

    @Test
    fun noNotesAndOneNoteDoNotScroll() {
        val none = Stack(0) { error("no card") }
        assertEquals(0f, none.range(800f, 0f, 0f), 0f)
        assertEquals(0f, none.end(0f), 0f)
        assertTrue(none.inSight(0f, 800f).isEmpty())
        val one = Stack(1) { 142f }
        assertEquals(0f, one.range(800f, 0f, 0f), 0f)
        assertEquals(158f, one.end(0f), 0f)
    }
}
