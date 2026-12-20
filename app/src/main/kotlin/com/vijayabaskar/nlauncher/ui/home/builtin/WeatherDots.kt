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
