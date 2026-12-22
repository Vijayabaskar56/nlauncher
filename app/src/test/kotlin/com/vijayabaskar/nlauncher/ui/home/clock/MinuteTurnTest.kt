package com.vijayabaskar.nlauncher.ui.home.clock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class MinuteTurnTest {
    private val utc = ZoneId.of("UTC")

    private fun at(hour: Int, minute: Int, second: Int = 0, zone: ZoneId = utc) =
        ZonedDateTime.of(2026, 12, 17, hour, minute, second, 0, zone)

    private fun turned(
        previous: ZonedDateTime,
        next: ZonedDateTime,
        ticked: Boolean = true,
        motionAllowed: Boolean = true,
    ) = turnedMinute(previous, next, ticked, motionAllowed)

    private fun grid(time: String) = dotTimeGrid(dotTimeText(time))

    /** The figure after [to] replaced a settled [from], [elapsed] ms into the turn. */
    private fun turn(from: String, to: String, elapsed: Float? = null): DotTurn {
        val turn = nextDotTurn(nextDotTurn(null, grid(from), null), grid(to), turnedTo = 1L)
        if (elapsed != null) turn.elapsedMs.floatValue = elapsed
        return turn
    }

    private fun DotTurn.levelAt(column: Int, row: Int) =
        level(grid.cells.indexOfFirst { it.column == column && it.row == row })

    // Whether a reading of the clock turns or snaps.

    @Test
    fun `a tick that moves the time on by one minute turns`() {
        assertNotNull(turned(at(12, 45), at(12, 46)))
        // The first reading is taken part way through a minute.
        assertNotNull(turned(at(12, 45, second = 58), at(12, 46)))
        assertNotNull(turned(at(23, 59), at(0, 0).plusDays(1)))
    }

    @Test
    fun `two turns in a row are told apart`() {
        assertFalse(turned(at(12, 45), at(12, 46)) == turned(at(12, 46), at(12, 47)))
    }

    @Test
    fun `any other step snaps`() {
        assertNull(turned(at(12, 45), at(12, 45, second = 30)))
        assertNull(turned(at(12, 45), at(12, 47)))
        assertNull(turned(at(12, 45), at(12, 44)))
        assertNull(turned(at(12, 45), at(13, 46)))
    }

    @Test
    fun `setting the clock snaps even when it lands one minute on`() {
        assertNull(turned(at(12, 45), at(12, 46), ticked = false))
    }

    @Test
    fun `a new time zone snaps`() {
        val next = at(12, 46).withZoneSameInstant(ZoneId.of("Asia/Kolkata"))
        assertNull(turned(at(12, 45), next))
    }

    @Test
    fun `a tick while Home may not move snaps`() {
        assertNull(turned(at(12, 45), at(12, 46), motionAllowed = false))
    }

    @Test
    fun `a tick delivered late, as after a resume, snaps`() {
        assertNotNull(turned(at(12, 45), at(12, 46, second = 1)))
        assertNull(turned(at(12, 45), at(12, 46, second = 10)))
    }

    // Which dots of the figure move.

    @Test
    fun `the first figure is settled`() {
        val first = nextDotTurn(null, grid("12:45"), turnedTo = 1L)
        assertTrue(first.isSettled)
        assertEquals(0, first.moving.size)
    }

    @Test
    fun `only the dots that differ move`() {
        val before = grid("12:45")
        val turn = turn("12:45", "12:46")
        val differing = before.cells.indices.filter { before.cells[it].lit != turn.grid.cells[it].lit }
        assertEquals(differing, turn.moving.toList())
        assertTrue(turn.moving.all { turn.grid.cells[it].column >= 20 })
    }

    @Test
    fun `a changed column count snaps`() {
        assertTrue(turn("9:59", "10:00").isSettled)
        assertTrue(turn("12:59", "1:00").isSettled)
        assertFalse(turn("19:59", "20:00").isSettled)
    }

    @Test
    fun `a figure redrawn for another reason than a new turn snaps`() {
        val turned = turn("12:45", "12:46", elapsed = MinuteTurnMs)
        // The phone switched to 24-hour time: same width, and the last turn's minute still stands.
        assertTrue(nextDotTurn(turned, grid("00:46"), turnedTo = 1L).isSettled)
        assertTrue(nextDotTurn(turned, grid("12:47"), turnedTo = null).isSettled)
    }

    // The levels, from the table in the motion spec.

    @Test
    fun `dots change top row first, out faster than in`() {
        fun out(row: Int, ms: Float) = 100 * (1f - dotLevel(from = 1f, lit = false, row = row, elapsedMs = ms))
        fun into(row: Int, ms: Float) = 100 * dotLevel(from = 0f, lit = true, row = row, elapsedMs = ms)

        assertEquals(0f, out(0, 0f), 0f)
        assertEquals(0f, into(0, 0f), 0f)

        assertEquals(87f, out(0, 33f), 1f)
        assertEquals(70f, into(0, 33f), 1f)
        assertEquals(0f, out(3, 33f), 0f)
        assertEquals(0f, into(6, 33f), 0f)

        assertEquals(100f, out(0, 80f), 1f)
        assertEquals(97f, into(0, 80f), 1f)
        assertEquals(93f, out(3, 80f), 1f)
        assertEquals(79f, into(3, 80f), 1f)
        assertEquals(9f, out(6, 80f), 1f)
        assertEquals(5f, into(6, 80f), 1f)

        assertEquals(100f, out(6, 178f), 0f)
        assertEquals(97f, into(6, 160f), 1f)
        assertEquals(100f, into(6, 238f), 0f)
        assertEquals(238f, MinuteTurnMs, 0f)
    }

    @Test
    fun `a turn starts at the old figure and ends exactly on the new one`() {
        val before = grid("12:45")
        val start = turn("12:45", "12:46")
        for (index in start.moving) assertEquals(if (before.cells[index].lit) 1f else 0f, start.level(index), 0f)
        val end = turn("12:45", "12:46", elapsed = MinuteTurnMs)
        assertTrue(end.isSettled)
        for (index in end.moving) assertEquals(if (end.grid.cells[index].lit) 1f else 0f, end.level(index), 0f)
    }

    @Test
    fun `a turn that interrupts another carries on from the levels on screen`() {
        val first = turn("12:45", "12:46", elapsed = 80f)
        val second = nextDotTurn(first, grid("12:47"), turnedTo = 2L)
        assertFalse(second.isSettled)
        for (index in second.grid.cells.indices) {
            if (second.grid.cells[index].inGlyph) assertEquals(first.level(index), second.level(index), 0f)
        }
        // A bottom dot that had barely moved is caught part way, not at either end.
        val caught = second.moving.map(second::level)
        assertTrue(caught.any { it > 0f && it < 1f })
    }

    @Test
    fun `a snap that interrupts a turn shows the new figure at once`() {
        val first = turn("12:45", "12:46", elapsed = 80f)
        val second = nextDotTurn(first, grid("12:47"), turnedTo = null)
        assertTrue(second.isSettled)
        assertEquals(1f, second.levelAt(20, 0), 0f)
    }
}
