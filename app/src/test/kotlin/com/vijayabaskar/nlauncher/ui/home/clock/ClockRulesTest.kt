package com.vijayabaskar.nlauncher.ui.home.clock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.hypot

class ClockRulesTest {
    @Test
    fun `the battery level is a percent of the scale the phone reports`() {
        assertEquals(ClockBattery(percent = 82, charging = false), clockBattery(level = 82, scale = 100, charging = false))
        assertEquals(ClockBattery(percent = 50, charging = true), clockBattery(level = 128, scale = 255, charging = true))
        assertEquals(ClockBattery(percent = 100, charging = true), clockBattery(level = 101, scale = 100, charging = true))
    }

    @Test
    fun `a phone that reports no level shows no battery`() {
        assertNull(clockBattery(level = -1, scale = 100, charging = false))
        assertNull(clockBattery(level = 50, scale = 0, charging = false))
    }

    @Test
    fun `every digit and the colon have a glyph of the matrix height`() {
        for (char in "0123456789:") {
            val glyph = DotGlyphs.glyphFor(char)
            assertEquals("rows of $char", DotGlyphs.ROWS, glyph.size)
            assertTrue("$char lights something", glyph.any { row -> row.any { it } })
        }
    }

    @Test
    fun `any script's digits and any separator become what the glyphs draw`() {
        assertEquals("12:58", dotTimeText("12:58"))
        assertEquals("12:58", dotTimeText("12.58"))
        assertEquals("12:58", dotTimeText("12 h 58"))
        assertEquals("12:58", dotTimeText("\u0661\u0662:\u0665\u0668"))
        assertEquals("12:58", dotTimeText("\u06F1\u06F2:\u06F5\u06F8"))
        assertEquals("12:58", dotTimeText("\u0967\u0968:\u096B\u096E"))
        assertEquals("12:58", dotTimeText("\u200F12:58\u200F"))
    }

    @Test
    fun `a time lays out glyphs left to right with one column between them`() {
        val grid = dotTimeGrid("12:58")
        // Four digits of five columns, a one-column colon and four gaps.
        assertEquals(5 * 4 + 1 + 4, grid.columns)
        assertEquals(DotGlyphs.ROWS, grid.rows)
        assertEquals(grid.columns * grid.rows, grid.cells.size)
        // The colon's two dots sit in column 12, rows 2 and 4.
        val colon = grid.cells.filter { cell -> cell.column == 12 && cell.lit }
        assertEquals(listOf(2, 4), colon.map { it.row })
    }

    @Test
    fun `gaps and characters without a glyph light nothing`() {
        val grid = dotTimeGrid("1 2")
        assertTrue(grid.cells.filter { it.column == 5 }.none { it.lit })
        // A space is a narrow gap with no unlit backing dots of its own.
        assertTrue(grid.cells.none { it.column == 5 && it.inGlyph })
    }

    @Test
    fun `the pitch fits the figure inside the box and never above the cap`() {
        val grid = dotTimeGrid("23:59")
        val wide = dotPitch(grid, maxWidth = 1000f, maxHeight = 1000f, maxPitch = 11f)
        assertEquals(11f, wide, 0.001f)
        val short = dotPitch(grid, maxWidth = 1000f, maxHeight = 70f, maxPitch = 11f)
        assertEquals(10f, short, 0.001f)
        val narrow = dotPitch(grid, maxWidth = 200f, maxHeight = 1000f, maxPitch = 11f)
        assertEquals(8f, narrow, 0.001f)
        assertEquals(0f, dotPitch(grid, maxWidth = -5f, maxHeight = 10f, maxPitch = 11f), 0f)
    }

    @Test
    fun `every dot of the widest times stays inside the figure's bounds`() {
        for (time in listOf("00:00", "12:58", "23:59", "8:08", "10:10", "88:88")) {
            val grid = dotTimeGrid(time)
            val pitch = dotPitch(grid, maxWidth = 380f, maxHeight = 77f, maxPitch = 11f)
            val radius = pitch * DOT_FILL / 2f
            val width = grid.columns * pitch
            val height = grid.rows * pitch
            for (cell in grid.cells) {
                val cx = (cell.column + 0.5f) * pitch
                val cy = (cell.row + 0.5f) * pitch
                assertTrue("$time dot inside left", cx - radius >= 0f)
                assertTrue("$time dot inside right", cx + radius <= width)
                assertTrue("$time dot inside top", cy - radius >= 0f)
                assertTrue("$time dot inside bottom", cy + radius <= height)
            }
            assertTrue("$time fits the width", width <= 380f)
            assertTrue("$time fits the height", height <= 77f)
        }
    }

    @Test
    fun `the analog ring has sixty dots with the twelve hours marked`() {
        val dial = analogDial(hour = 10, minute = 10, size = 100f)
        assertEquals(60, dial.ring.size)
        assertEquals(12, dial.ring.count { it.major })
        // Twelve o'clock is straight up.
        val top = dial.ring.first()
        assertEquals(50f, top.x, 0.01f)
        assertTrue(top.y < 20f)
    }

    @Test
    fun `hands point at the time and the minute hand is longer`() {
        val dial = analogDial(hour = 3, minute = 0, size = 100f)
        val hourTip = dial.hourHand.last()
        val minuteTip = dial.minuteHand.last()
        // At three o'clock the hour hand points right and the minute hand up.
        assertEquals(50f, hourTip.y, 0.01f)
        assertTrue(hourTip.x > 50f)
        assertEquals(50f, minuteTip.x, 0.01f)
        assertTrue(minuteTip.y < 50f)
        val hourLength = hypot(hourTip.x - 50f, hourTip.y - 50f)
        val minuteLength = hypot(minuteTip.x - 50f, minuteTip.y - 50f)
        assertTrue(minuteLength > hourLength)
    }

    @Test
    fun `the hour hand moves with the minutes`() {
        val half = analogDial(hour = 6, minute = 30, size = 100f).hourHand.last()
        // Half past six: between the six and the seven, so left of straight down.
        assertTrue(half.x < 50f)
        assertTrue(half.y > 50f)
    }

    @Test
    fun `every dial dot stays inside the dial at any time`() {
        for (hour in 0..23) for (minute in listOf(0, 7, 15, 30, 45, 59)) {
            val dial = analogDial(hour, minute, size = 96f)
            val dots = dial.ring + dial.hourHand + dial.minuteHand + listOf(dial.centre)
            for (dot in dots) {
                val reach = hypot(dot.x - 48f, dot.y - 48f) + dot.radius
                assertTrue("dot at $hour:$minute inside the dial", reach <= 48f + 0.001f)
            }
        }
    }

    @Test
    fun `an alarm within a day shows only its time, a later one its weekday too`() {
        val zone = ZoneId.of("UTC")
        val now = ZonedDateTime.of(2026, 12, 20, 22, 0, 0, 0, zone)
        assertEquals("7:00", nextAlarmText(now, now.plusHours(9), time = "7:00", weekday = "Mon"))
        assertEquals("Wed 7:00", nextAlarmText(now, now.plusDays(2), time = "7:00", weekday = "Wed"))
        assertNull(nextAlarmText(now, now.minusMinutes(1), time = "21:59", weekday = "Sun"))
    }
}
