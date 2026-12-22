package com.vijayabaskar.nlauncher.ui.settings

import kotlin.math.abs

// The rules of a list whose rows are dragged into order, as plain Kotlin with JVM tests. Rows are
// known by their keys, so one set of rules serves tags, favourites, engines, apps and actions.

/** A row under the finger, and the place it was picked up from. */
internal data class HeldRow(val key: Any, val liftedFrom: Int)

/**
 * One finished drag: [key] moved [by] places (negative is up) and now follows [after], or nothing at
 * the top. A list that leaves out rows it cannot draw stores by [after]: its places are not the
 * stored list's.
 */
internal data class ListMove(val key: Any, val by: Int, val after: Any?)

/**
 * The order a list shows. It runs ahead of the [stored] one while a row is held, and after a drop
 * until the store has answered every move, which takes a few frames.
 */
internal data class ListOrder(
    val stored: List<Any>,
    val shown: List<Any> = stored,
    /** Finished moves the store has not reported back yet. */
    val unanswered: Int = 0,
    val held: HeldRow? = null,
) {
    /** [key] picked up. Unchanged while another row is held. */
    fun lifted(key: Any): ListOrder {
        val from = shown.indexOf(key)
        return if (held != null || from < 0) this else copy(held = HeldRow(key, from))
    }

    /** The held row moved to [slot], counted among all rows. */
    fun heldAt(slot: Int): ListOrder {
        val key = held?.key ?: return this
        return if (shown.indexOf(key) == slot) this else copy(shown = shown.withKeyAt(key, slot))
    }

    /** The held row let go, with the one move to store; none when it is back where it was picked up. */
    fun dropped(): Pair<ListOrder, ListMove?> {
        val row = held ?: return this to null
        val at = shown.indexOf(row.key)
        if (at == row.liftedFrom) return copy(held = null) to null
        val move = ListMove(key = row.key, by = at - row.liftedFrom, after = shown.getOrNull(at - 1))
        return copy(held = null, unanswered = unanswered + 1) to move
    }

    /** The drag taken away from the finger: the held row goes back and nothing is stored. */
    fun cancelled(): ListOrder {
        val row = held ?: return this
        return copy(shown = shown.withKeyAt(row.key, row.liftedFrom), held = null)
    }

    /** The store now holds [next]. A held row stays at its place under the finger if it is still in the list. */
    fun storedIs(next: List<Any>): ListOrder {
        if (next == stored) return this
        val hasSameRows = next.size == shown.size && next.toSet() == shown.toSet()
        val waiting = (unanswered - 1).coerceAtLeast(0)
        val row = held
        return when {
            row == null && (!hasSameRows || next == shown || waiting == 0) -> ListOrder(next)
            hasSameRows -> copy(stored = next, unanswered = waiting)
            row != null && row.key in next -> ListOrder(
                stored = next,
                shown = next.withKeyAt(row.key, shown.indexOf(row.key)),
                held = HeldRow(row.key, next.indexOf(row.key)),
            )
            else -> ListOrder(next)
        }
    }
}

private fun List<Any>.withKeyAt(key: Any, index: Int): List<Any> =
    (this - key).toMutableList().apply { add(index.coerceIn(0, size), key) }

/**
 * The place nearest a held row whose top is at [heldTop], from the heights of the rows it is not:
 * it passes a neighbour half way over it. Only the finger decides, not the order so far, so a row
 * resting between two places never flickers.
 */
internal fun slotFor(heldTop: Float, otherHeights: List<Float>, gap: Float): Int {
    var nearest = 0
    var slotTop = 0f
    otherHeights.forEachIndexed { index, height ->
        val nextTop = slotTop + height + gap
        if (abs(heldTop - nextTop) < abs(heldTop - slotTop)) nearest = index + 1
        slotTop = nextTop
    }
    return nearest
}

/** Where a held row's top is in the last place: as far down as it goes. */
internal fun lastSlotTop(otherHeights: List<Float>, gap: Float): Float =
    otherHeights.fold(0f) { top, height -> top + height + gap }

/**
 * How fast the page scrolls while a held row's finger is near an edge, in pixels a second: negative
 * towards the top. It grows from nothing at [band] from an edge to [maxSpeed] at the edge itself.
 */
internal fun edgeScrollSpeed(fingerY: Float, viewportTop: Float, viewportBottom: Float, band: Float, maxSpeed: Float): Float {
    val reach = minOf(band, (viewportBottom - viewportTop) / 2f)
    if (reach <= 0f) return 0f
    val intoTop = ((viewportTop + reach - fingerY) / reach).coerceIn(0f, 1f)
    val intoBottom = ((fingerY - (viewportBottom - reach)) / reach).coerceIn(0f, 1f)
    return (intoBottom - intoTop) * maxSpeed
}

/** [live] with the rows of [shown] that are gone from it, each still after the row it followed, while they leave. */
internal fun withLeaving(shown: List<Any>, live: List<Any>): List<Any> {
    val liveKeys = live.toHashSet()
    if (shown.all { key -> key in liveKeys }) return live
    val merged = live.toMutableList()
    shown.forEachIndexed { index, key ->
        if (key !in liveKeys) merged.add(if (index == 0) 0 else merged.indexOf(shown[index - 1]) + 1, key)
    }
    return merged
}
