package com.vijayabaskar.nlauncher.ui.home.builtin

import com.vijayabaskar.nlauncher.ui.home.clock.DotGlyphs
import com.vijayabaskar.nlauncher.weather.MINUS_SIGN
import com.vijayabaskar.nlauncher.weather.WeatherGlyph

/** A picture on a dot grid, row by row: [lit] holds [columns] flags per row. */
class DotArt(val columns: Int, val rows: Int, val lit: List<Boolean>) {
    fun isLit(column: Int, row: Int): Boolean = lit[row * columns + column]
}

/**
 * The weather widget's dot-matrix art: one glyph per [WeatherGlyph] on a 15 x 11 grid, drawn for
 * this launcher, and temperatures in the clock's 5 x 7 digits with a minus and a degree sign.
 */
object WeatherDots {
    const val GLYPH_COLUMNS = 15
    const val GLYPH_ROWS = 11

    private val glyphs: Map<WeatherGlyph, List<String>> = mapOf(
        WeatherGlyph.Sun to listOf(
            ".......#.......",
            "...#.......#...",
            "......###......",
            ".....#####.....",
            "....#######....",
            ".#..#######..#.",
            "....#######....",
            ".....#####.....",
            "......###......",
            "...#.......#...",
            ".......#.......",
        ),
        WeatherGlyph.Moon to listOf(
            ".....###.......",
            "...####........",
            "..####.........",
            ".####..........",
            ".####..........",
            ".####..........",
            ".#####.........",
            "..######....#..",
            "..###########..",
            "....#######....",
            "...............",
        ),
        WeatherGlyph.Cloud to listOf(
            "...............",
            "...............",
            "........####...",
            ".......######..",
            "..###.#######..",
            ".#############.",
            "###############",
            "###############",
            "###############",
            ".#############.",
            "...............",
        ),
        WeatherGlyph.PartSun to listOf(
            "...#...........",
            ".#...#.........",
            "...###.........",
            "#.#####..###...",
            "..#####.#####..",
            "...###.######..",
            ".#..#########..",
            "...###########.",
            "..############.",
            "...###########.",
            "...............",
        ),
        WeatherGlyph.PartMoon to listOf(
            "..###..........",
            ".##............",
            "##.............",
            "##.......###...",
            "##......#####..",
            ".##....######..",
            "..###.#######..",
            "...###########.",
            "..############.",
            "...###########.",
            "...............",
        ),
        WeatherGlyph.Rain to listOf(
            ".......####....",
            "......######...",
            "..###.#######..",
            ".#############.",
            ".#############.",
            "..###########..",
            "...............",
            "....#...#...#..",
            "...#...#...#...",
            "......#...#....",
            ".....#...#.....",
        ),
        WeatherGlyph.Snow to listOf(
            ".......####....",
            "......######...",
            "..###.#######..",
            ".#############.",
            ".#############.",
            "..###########..",
            "...............",
            "...#...#...#...",
            "...............",
            ".....#...#.....",
            "...............",
        ),
        WeatherGlyph.Storm to listOf(
            ".......####....",
            "......######...",
            "..###.#######..",
            ".#############.",
            ".#############.",
            "..###########..",
            "........#......",
            ".......##......",
            "......###......",
            ".......#.......",
            "......#........",
        ),
        WeatherGlyph.Fog to listOf(
            "...............",
            "..#########....",
            "...............",
            "....##########.",
            "...............",
            ".##########....",
            "...............",
            "...##########..",
            "...............",
            ".....#######...",
            "...............",
        ),
    )

    /** The minus and degree sign beside the clock's digits; both sit in the 7-row digit grid. */
    private val signs: Map<Char, List<String>> = mapOf(
        MINUS_SIGN to listOf("...", "...", "...", "###", "...", "...", "..."),
        '-' to listOf("...", "...", "...", "###", "...", "...", "..."),
        '°' to listOf(".#.", "#.#", ".#.", "...", "...", "...", "..."),
    )

    fun glyph(glyph: WeatherGlyph): DotArt = art(glyphs.getValue(glyph))

    /**
     * [text] as dot characters left to right with one dark column between them: digits from the
     * clock, a minus and a degree sign. Anything else takes one dark column, so a temperature
     * never fails to draw.
     */
    fun text(text: String): DotArt {
        val rows = DotGlyphs.ROWS
        val characters = text.map { char -> characterRows(char) }
        val columns = characters.sumOf { rowsOf -> rowsOf.first().length } + (characters.size - 1).coerceAtLeast(0)
        val lit = MutableList(rows * columns) { false }
        var left = 0
        characters.forEachIndexed { index, rowsOf ->
            if (index > 0) left++
            rowsOf.forEachIndexed { row, line ->
                line.forEachIndexed { column, mark -> if (mark == '#') lit[row * columns + left + column] = true }
            }
            left += rowsOf.first().length
        }
        return DotArt(columns, rows, lit)
    }

    private fun characterRows(char: Char): List<String> {
        signs[char]?.let { return it }
        val digit = DotGlyphs.glyphFor(char)
        if (digit.isNotEmpty()) return digit.map { row -> row.joinToString("") { lit -> if (lit) "#" else "." } }
        return List(DotGlyphs.ROWS) { "." }
    }

    private fun art(lines: List<String>): DotArt =
        DotArt(lines.first().length, lines.size, lines.flatMap { line -> line.map { mark -> mark == '#' } })
}

/** How the widget arranges itself for its span. */
enum class WeatherLayout {
    /** Up to two cells wide: the round dot blob with the temperature and the condition. */
    Blob,

    /** One row high and three or more wide: glyph, temperature, condition and range in a line. */
    Strip,

    /** Two rows high: the blob's content, today's range and the next hours. */
    Hours,

    /** Three or more rows high: the hours and the next days. */
    Days,
}

fun weatherLayoutFor(spanW: Int, spanH: Int): WeatherLayout = when {
    spanW <= 2 -> WeatherLayout.Blob
    spanH <= 1 -> WeatherLayout.Strip
    spanH == 2 -> WeatherLayout.Hours
    else -> WeatherLayout.Days
}

/** About one hour per grid column and a bit, so each hour keeps room for its time, glyph and temperature. */
fun hourCountFor(spanW: Int): Int = (spanW + 1).coerceIn(MIN_HOURS, MAX_HOURS)

private const val MIN_HOURS = 4
private const val MAX_HOURS = 6

/** How big the parts of a [WeatherLayout.Hours] or [WeatherLayout.Days] widget are drawn, in dp. */
data class WeatherFullSizes(val headerGlyph: Float, val hourGlyph: Float, val showDays: Boolean)

/** Height of an hour's time label and temperature around its glyph, with their gaps. */
const val HOUR_TEXT_DP = 40f

/** Three day rows and the gaps between them. */
const val DAYS_DP = 3 * 28f + 2 * 6f
const val SECTION_GAP_DP = 12f

/** Beside the glyph and temperature, the condition and range need about this much width. */
const val HEADER_TEXT_MIN_DP = 104f
const val HEADER_GAPS_DP = 2 * 12f
private const val MIN_HEADER_GLYPH_DP = 40f
private const val MAX_HEADER_GLYPH_DP = 120f

/** Below this a header would look cramped, so days are left out rather than squeezed in. */
private const val DAYS_NEED_HEADER_DP = 72f
private const val MIN_HOUR_GLYPH_DP = 16f
private const val MAX_HOUR_GLYPH_DP = 30f
private const val HOUR_GLYPH_SHARE = 0.12f

/**
 * Sizes from the plate's inner [width] and [height]: the hour glyphs grow with the height, the
 * days show when [daysWanted] or when there is room for them anyway, and the header glyph takes
 * the height left, no wider than leaves room for the temperature ([temperatureColumns] dots wide)
 * and the condition beside it. So a taller cell fills with weather rather than empty space.
 */
fun weatherFullSizes(width: Float, height: Float, temperatureColumns: Int, daysWanted: Boolean): WeatherFullSizes {
    val hourGlyph = (height * HOUR_GLYPH_SHARE).coerceIn(MIN_HOUR_GLYPH_DP, MAX_HOUR_GLYPH_DP)
    val hoursHeight = hourGlyph + HOUR_TEXT_DP
    val headerWithoutDays = height - hoursHeight - SECTION_GAP_DP
    val headerWithDays = headerWithoutDays - DAYS_DP - SECTION_GAP_DP
    val showDays = daysWanted || headerWithDays >= DAYS_NEED_HEADER_DP
    val headerRoom = if (showDays) headerWithDays else headerWithoutDays
    val pitchByWidth = (width - HEADER_GAPS_DP - HEADER_TEXT_MIN_DP) / (WeatherDots.GLYPH_COLUMNS + temperatureColumns)
    val glyph = minOf(headerRoom, pitchByWidth * WeatherDots.GLYPH_ROWS, MAX_HEADER_GLYPH_DP).coerceAtLeast(MIN_HEADER_GLYPH_DP)
    return WeatherFullSizes(glyph, hourGlyph, showDays)
}
