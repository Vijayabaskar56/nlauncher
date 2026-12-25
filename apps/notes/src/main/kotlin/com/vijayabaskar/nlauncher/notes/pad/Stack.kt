package com.vijayabaskar.nlauncher.notes.pad

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * All notes, stacked like cards on an ordinary scroll. Scrolling by one title's height moves on by one card, and
 * the card scrolled to is open. The ones before it pile up at the top. Lengths are in dp; [openHeight] is a
 * card's full height, asked for only where it matters.
 */
class Stack(val count: Int, private val openHeight: (Int) -> Float) {
    /** Which card a scroll of [scroll] has reached, with the part of the way to the next one. */
    fun reached(scroll: Float): Float = (scroll / STEP).coerceIn(0f, max(0, count - 1).toFloat())

    fun front(scroll: Float): Int = reached(scroll).roundToInt()

    /** Where the cards in [range] start, for a scroll that has [reached] this card. */
    fun tops(reached: Float, range: IntRange = 0 until count): FloatArray {
        val before = floor(reached).toInt()
        var y = TOP + (min(PILE, reached) - reached) * STEP + range.first * STEP
        for (index in before until min(range.first, before + 2)) y += growth(index, reached)
        return FloatArray(range.count()) { place ->
            y.also { y += STEP + growth(range.first + place, reached) }
        }
    }

    /** How much more room a card takes than a closed one. */
    private fun growth(index: Int, reached: Float): Float {
        val openness = max(0f, 1 - abs(reached - index))
        return if (openness == 0f) 0f else openness * (openHeight(index) + GAP - STEP)
    }

    /** Where the last card ends. It always shows whole, as nothing covers it. */
    fun end(reached: Float): Float =
        if (count == 0) 0f else tops(reached, count - 1 until count)[0] + openHeight(count - 1) + END_GAP

    /** The cards that may be in sight on a page [height] high. */
    fun inSight(scroll: Float, height: Float): IntRange {
        val reached = reached(scroll)
        val first = max(0, floor(reached - PILE).toInt() - 1)
        return first..min(count - 1, ceil(reached + height / STEP).toInt())
    }

    /** How much of card [index] shows, from its top, when the next card starts [toNext] below it: it is cut just under that one's edge. */
    fun shown(index: Int, toNext: Float?): Float {
        val whole = openHeight(index)
        return if (toNext == null) whole else min(whole, max(0f, toNext + UNDER_NEXT))
    }

    /** How far the page scrolls: to the last card, and on until what follows it is [clear] of the page's bottom. */
    fun range(height: Float, after: Float, clear: Float): Float {
        val last = max(0, count - 1) * STEP
        return last + max(0f, end(reached(last)) + after + clear - height)
    }

    /** Where a scroll that would stop at [scroll] settles: on the nearest card. Past the last one it stays. */
    fun settled(scroll: Float): Float {
        val last = max(0, count - 1) * STEP
        return if (scroll >= last) scroll else (scroll / STEP).roundToInt() * STEP
    }

    companion object {
        const val STEP = 58f
        const val GAP = 8f
        private const val TOP = 4f
        private const val PILE = 3.8f
        private const val END_GAP = 12f
        private const val UNDER_NEXT = 24f
    }
}
