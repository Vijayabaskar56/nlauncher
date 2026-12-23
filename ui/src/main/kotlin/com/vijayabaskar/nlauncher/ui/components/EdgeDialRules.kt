package com.vijayabaskar.nlauncher.ui.components

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign

/**
 * Where a dial of [count] letters puts each one down a list [height] tall: centred, [slot] apart, the
 * first at the top. Lengths are in pixels.
 */
internal data class DialScale(val height: Float, val count: Int, val slot: Float) {
    /** How far down the list the letter at [position] is. */
    fun yOf(position: Float): Float = height / 2f + (position - (count - 1) / 2f) * slot

    /** The letter, as a fraction, under a finger at [y]; it runs on past both ends. */
    fun positionAt(y: Float): Float = if (slot <= 0f) 0f else (y - height / 2f) / slot + (count - 1) / 2f
}

/**
 * The scale for a list [height] tall. The letters fill it less [inset], but no more than [maxHeight]
 * of a tall one, and a few letters keep to [maxSlot] each, within a thumb's reach.
 */
internal fun dialScale(height: Float, count: Int, maxHeight: Float, inset: Float, maxSlot: Float): DialScale {
    val slot = (min(height, maxHeight) - inset) / (count - 1).coerceAtLeast(1)
    return DialScale(height, count, slot.coerceIn(0f, maxSlot))
}

/** The letter the dial reads at [position]; past either end it still reads the end's. */
internal fun dialIndex(position: Float, count: Int): Int = position.roundToInt().coerceIn(0, count - 1)

/** How far, in letters, a finger can push on past an end. The dial moves less and less, half of this in all. */
internal const val DialGive = 1f

/** Where the dial sits with a finger at [asked]: the same, but stiffening past 0 and [last]. */
internal fun dialHeld(asked: Float, last: Float): Float {
    val end = asked.coerceIn(0f, last)
    val past = asked - end
    val pushed = abs(past).coerceAtMost(DialGive)
    return end + sign(past) * (pushed - pushed * pushed / (2f * DialGive))
}

/** How many lines the wave takes to fall away. */
private const val WaveWidth = 2.7f

/** The lines drawn to each side of the finger. */
internal const val WaveSeen = 10f

/** The outermost lines, over which the wave fades out. */
private const val WaveFade = 5f

/** How much of its crest the wave has [lines] away from the finger: 1 under it, falling to 0. */
internal fun waveSwell(lines: Float): Float = exp(-(lines / WaveWidth) * (lines / WaveWidth))

/** How strongly a line [lines] away from the finger is drawn; 0 from [WaveSeen] on. */
internal fun waveAlpha(lines: Float): Float =
    (0.3f + 0.5f * waveSwell(lines)) * ((WaveSeen - abs(lines)) / WaveFade).coerceIn(0f, 1f)

internal const val DotLetterColumns = 5
internal const val DotLetterRows = 7

/** Each letter's seven rows, top down, two hex digits a row; the leftmost dot is the highest of five bits. */
private val DotLetters: Map<Char, IntArray> = mapOf(
    'A' to "0E11111F111111", 'B' to "1E11111E11111E", 'C' to "0E11101010110E", 'D' to "1E11111111111E",
    'E' to "1F10101E10101F", 'F' to "1F10101E101010", 'G' to "0E11101711110E", 'H' to "1111111F111111",
    'I' to "0E04040404040E", 'J' to "0702020202120C", 'K' to "11121418141211", 'L' to "1010101010101F",
    'M' to "111B1515111111", 'N' to "11111915131111", 'O' to "0E11111111110E", 'P' to "1E11111E101010",
    'Q' to "0E11111115120D", 'R' to "1E11111E141211", 'S' to "0E11100E01110E", 'T' to "1F040404040404",
    'U' to "1111111111110E", 'V' to "11111111110A04", 'W' to "11111115151B11", 'X' to "11110A040A1111",
    'Y' to "11110A04040404", 'Z' to "1F01020408101F", '#' to "0A0A1F0A1F0A0A",
).mapValues { (_, rows) -> rows.chunked(2).map { row -> row.toInt(16) }.toIntArray() }

/** [letter] as five-by-seven dots, or null for a letter of a script the dots do not draw. */
internal fun dotLetter(letter: Char): IntArray? = DotLetters[letter]
