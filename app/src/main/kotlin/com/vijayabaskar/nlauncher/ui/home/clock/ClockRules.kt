package com.vijayabaskar.nlauncher.ui.home.clock

import java.time.ZonedDateTime
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin

/**
 * The share of a dot cell a lit dot fills. Below 1 so neighbouring dots never touch and every
 * dot stays inside its own cell, which keeps the figure inside its bounds.
 */
const val DOT_FILL = 0.78f

/**
 * The clock's own 5 x 7 dot glyphs. Corners are left dark so the digits read round, like a
 * display panel rather than a pixel font. Only digits and the colon have glyphs.
 */
object DotGlyphs {
    const val ROWS = 7
    const val DIGIT_COLUMNS = 5

    private val digits: Map<Char, List<String>> = mapOf(
        '0' to listOf(".###.", "#...#", "#...#", "#...#", "#...#", "#...#", ".###."),
        '1' to listOf("..#..", ".##..", "..#..", "..#..", "..#..", "..#..", ".###."),
        '2' to listOf(".###.", "#...#", "....#", "...#.", "..#..", ".#...", "#####"),
        '3' to listOf(".###.", "#...#", "....#", "..##.", "....#", "#...#", ".###."),
        '4' to listOf("#..#.", "#..#.", "#..#.", "#####", "...#.", "...#.", "...#."),
        '5' to listOf("#####", "#....", "####.", "....#", "....#", "#...#", ".###."),
        '6' to listOf("..##.", ".#...", "#....", "####.", "#...#", "#...#", ".###."),
        '7' to listOf("#####", "....#", "...#.", "..#..", "..#..", "..#..", "..#.."),
        '8' to listOf(".###.", "#...#", "#...#", ".###.", "#...#", "#...#", ".###."),
        '9' to listOf(".###.", "#...#", "#...#", ".####", "....#", "...#.", ".##.."),
        ':' to listOf(".", ".", "#", ".", "#", ".", "."),
    )

    /** Rows of lit flags for [char], or an empty list when the clock has no glyph for it. */
    fun glyphFor(char: Char): List<List<Boolean>> =
        digits[char]?.map { row -> row.map { it == '#' } } ?: emptyList()
}

/**
 * [time] as the dot glyphs can draw it: every digit, in any script, as its ASCII digit, and each
 * run of separators the locale writes ("12.58", "12 h 58") as one colon. Spaces and direction
 * marks are dropped.
 */
fun dotTimeText(time: String): String {
    val out = StringBuilder()
    var pendingSeparator = false
    for (char in time) {
        val digit = Character.digit(char, 10)
        when {
            digit >= 0 -> {
                if (pendingSeparator && out.isNotEmpty()) out.append(':')
                pendingSeparator = false
                out.append('0' + digit)
            }
            char.isWhitespace() || Character.getType(char) == Character.FORMAT.toInt() -> Unit
            else -> pendingSeparator = true
        }
    }
    return out.toString()
}

/** One cell of the dot matrix. [inGlyph] cells draw an unlit dot when they are not [lit]. */
data class DotCell(val column: Int, val row: Int, val lit: Boolean, val inGlyph: Boolean)

/** A time laid out as a dot matrix [columns] wide and [rows] tall. */
data class DotGrid(val columns: Int, val rows: Int, val cells: List<DotCell>)

/**
 * Lays [text] out as glyphs left to right with one dark column between them. A character
 * without a glyph (a space, a stray letter) takes one dark column, so the time never fails to
 * draw, it only loses that character.
 */
fun dotTimeGrid(text: String): DotGrid {
    val rows = DotGlyphs.ROWS
    val cells = mutableListOf<DotCell>()
    var column = 0
    text.forEachIndexed { index, char ->
        if (index > 0) {
            for (row in 0 until rows) cells += DotCell(column, row, lit = false, inGlyph = false)
            column++
        }
        val glyph = DotGlyphs.glyphFor(char)
        val width = glyph.firstOrNull()?.size ?: 1
        for (x in 0 until width) {
            for (row in 0 until rows) {
                val lit = glyph.getOrNull(row)?.getOrNull(x) ?: false
                cells += DotCell(column + x, row, lit = lit, inGlyph = glyph.isNotEmpty())
            }
        }
        column += width
    }
    return DotGrid(columns = column, rows = rows, cells = cells)
}

/**
 * The dot pitch (one cell's side) that fits [grid] inside [maxWidth] x [maxHeight], never above
 * [maxPitch], floored to a quarter unit so dots land on a steady grid. Zero when nothing fits.
 */
fun dotPitch(grid: DotGrid, maxWidth: Float, maxHeight: Float, maxPitch: Float): Float {
    if (grid.columns == 0 || maxWidth <= 0f || maxHeight <= 0f) return 0f
    val fit = min(min(maxWidth / grid.columns, maxHeight / grid.rows), maxPitch)
    return floor(fit * 4f) / 4f
}

/** One dot of the analog dial, centred at ([x], [y]) in the dial's square, of [radius]. */
data class DialDot(val x: Float, val y: Float, val radius: Float, val major: Boolean = false)

/** The analog face as dots: the minute ring, both hands as dot rows and the centre dot. */
data class AnalogDial(
    val ring: List<DialDot>,
    val hourHand: List<DialDot>,
    val minuteHand: List<DialDot>,
    val centre: DialDot,
)

private const val RING_DOTS = 60
private const val MAJOR_EVERY = 5
private const val MAJOR_DOT = 0.034f
private const val MINOR_DOT = 0.016f
private const val HAND_DOT = 0.03f
private const val CENTRE_DOT = 0.045f
private const val HAND_STEP = 2.5f
private const val HOUR_HAND = 0.5f
private const val MINUTE_HAND = 0.74f
private const val HAND_START = 0.16f

/**
 * The analog dial for [hour]:[minute] in a square of side [size]. Twelve sits straight up; the
 * hour hand moves with the minutes. Every dot, with its radius, stays inside the dial's circle.
 */
fun analogDial(hour: Int, minute: Int, size: Float): AnalogDial {
    val half = size / 2f
    val majorRadius = size * MAJOR_DOT
    val ringRadius = half - majorRadius
    val ring = (0 until RING_DOTS).map { index ->
        val major = index % MAJOR_EVERY == 0
        val (x, y) = polar(half, ringRadius, index / RING_DOTS.toFloat())
        DialDot(x, y, if (major) majorRadius else size * MINOR_DOT, major)
    }
    val handRadius = size * HAND_DOT
    val minuteTurn = minute.coerceIn(0, 59) / 60f
    val hourTurn = ((hour % 12 + 12) % 12 + minuteTurn) / 12f
    return AnalogDial(
        ring = ring,
        hourHand = hand(half, ringRadius * HOUR_HAND, ringRadius * HAND_START, handRadius, hourTurn),
        minuteHand = hand(half, ringRadius * MINUTE_HAND, ringRadius * HAND_START, handRadius, minuteTurn),
        centre = DialDot(half, half, size * CENTRE_DOT, major = true),
    )
}

/** A hand as evenly spaced dots from [start] out to [length], the last dot exactly at the tip. */
private fun hand(half: Float, length: Float, start: Float, radius: Float, turn: Float): List<DialDot> {
    val step = radius * HAND_STEP
    val count = ((length - start) / step).toInt().coerceAtLeast(1)
    return (0..count).map { index ->
        val distance = length - (count - index) * step
        val (x, y) = polar(half, distance.coerceAtLeast(0f), turn)
        DialDot(x, y, radius)
    }
}

/** The point [distance] from the dial's centre at [turn] of a full circle, clockwise from twelve. */
private fun polar(half: Float, distance: Float, turn: Float): Pair<Float, Float> {
    val angle = turn * 2.0 * PI - PI / 2.0
    return (half + distance * cos(angle)).toFloat() to (half + distance * sin(angle)).toFloat()
}

/** The phone's battery as the clock shows it. */
data class ClockBattery(val percent: Int, val charging: Boolean)

/** [level] of [scale] as a percent, or null when the phone reports neither. */
fun clockBattery(level: Int, scale: Int, charging: Boolean): ClockBattery? {
    if (level < 0 || scale <= 0) return null
    return ClockBattery(percent = (level * 100 / scale).coerceAtMost(100), charging = charging)
}

/**
 * The next alarm as the clock shows it:[time] alone when it rings within a day, [weekday] and
 * [time] when later, null when it is already past.
 */
fun nextAlarmText(now: ZonedDateTime, alarm: ZonedDateTime, time: String, weekday: String): String? = when {
    alarm.isBefore(now) -> null
    alarm.isBefore(now.plusDays(1)) -> time
    else -> "$weekday $time"
}
