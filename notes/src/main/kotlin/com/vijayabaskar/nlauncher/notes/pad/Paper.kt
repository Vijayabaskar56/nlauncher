package com.vijayabaskar.nlauncher.notes.pad

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * How a page of the pad folds, turns and tears. Every length is in dp, and a page's top left corner is 0, 0.
 * This file, Stack.kt and PadOrder.kt are plain Kotlin; PadState.kt moves what they work out.
 */

data class Spot(val x: Float, val y: Float) {
    operator fun plus(other: Spot) = Spot(x + other.x, y + other.y)
    operator fun minus(other: Spot) = Spot(x - other.x, y - other.y)
    operator fun times(scale: Float) = Spot(x * scale, y * scale)

    val length: Float get() = hypot(x, y)
}

/**
 * A folded page: what is left of it lying flat, and its back where it lies over the page. The shade on the
 * back runs from [crease] to [shadeEnd].
 */
class Fold(val flat: List<Spot>, val back: List<Spot>, val crease: Spot, val shadeEnd: Spot)

/**
 * A page bound along its top edge, so it turns up and over like a reporter's pad. A turn is told by where its
 * bottom right corner is: at rest in [folded], turned in [over].
 */
data class Paper(val width: Float, val height: Float) {
    val corner = Spot(width, height)
    val over = Spot(width, -height)

    /** The small fold that shows there is a next page. */
    val folded = Spot(width - DOG_EAR, height - DOG_EAR)

    /** The nearest place to [spot] the corner can be without tearing the page: the whole top edge stays down. */
    fun hold(spot: Spot): Spot {
        var held = spot
        repeat(3) {
            held = held.within(width, height).within(0f, hypot(width, height))
        }
        return held
    }

    private fun Spot.within(centreX: Float, radius: Float): Spot {
        val distance = hypot(x - centreX, y)
        return if (distance <= radius) this else Spot(centreX + (x - centreX) * radius / distance, y * radius / distance)
    }

    /** Where the corner is when the page is dragged sideways, [part] of the way over. */
    fun along(part: Float): Spot = Spot(width - width * BOW * sin(PI.toFloat() * part), height - 2 * height * part)

    /** The page with its corner at [spot], or null when that is flat. The crease lies halfway between the corner's old and new place. */
    fun fold(spot: Spot): Fold? {
        val held = hold(spot)
        val away = corner - held
        val length = away.length
        if (length < 1f) return null
        val across = away * (1 / length)
        val middle = (corner + held) * 0.5f
        fun side(at: Spot) = (at.x - middle.x) * across.x + (at.y - middle.y) * across.y
        val shade = min(SHADE, length / 2)
        return Fold(
            flat = part { at -> -side(at) },
            back = part(::side).map { at -> at - across * (2 * side(at)) },
            crease = middle,
            shadeEnd = middle - across * shade,
        )
    }

    /** The part of the page where [side] is not negative. */
    private fun part(side: (Spot) -> Float): List<Spot> = buildList {
        val box = listOf(Spot(0f, 0f), Spot(width, 0f), corner, Spot(0f, height))
        box.forEachIndexed { index, from ->
            val to = box[(index + 1) % box.size]
            val before = side(from)
            val after = side(to)
            if (before >= 0) add(from)
            if (before * after < 0) add(from + (to - from) * (before / (before - after)))
        }
    }

    /** How far a torn page falls to be out of sight, though it hangs a little crooked. */
    val fall: Float get() = max(LEAST_FALL, height + width * 0.16f + FALL_MARGIN)

    /** Where the corner is [part] of the way through a turn that runs by itself, from [from] to [to]. A long way bows out. */
    fun between(from: Spot, to: Spot, part: Float): Spot {
        val bow = if (abs(from.y - to.y) > height * LONG_WAY) SELF_BOW * sin(PI.toFloat() * part) else 0f
        return from + (to - from) * part - Spot(bow, 0f)
    }

    companion object {
        const val DOG_EAR = 34f
        private const val SHADE = 70f

        /** How far in the corner comes in the middle of a sideways turn, in page widths. */
        private const val BOW = 230f / 388f
        private const val SELF_BOW = 150f
        private const val LONG_WAY = 500f / 748f
        private const val LEAST_FALL = 960f

        /** What may be under the pad: the foot's room and the bars. */
        private const val FALL_MARGIN = 120f
    }
}

/** Which way a page turns. [Last] is the last page, which lifts a little and has nowhere to go. */
enum class Turn { Next, Previous, Last }

/** Where the corner is when a finger has dragged the page sideways by [dx]. */
fun Paper.draggedSideways(turn: Turn, dx: Float): Spot {
    val part = abs(dx) / (width * SIDEWAYS_REACH)
    return when (turn) {
        Turn.Next -> along(if (dx < 0) part.coerceIn(0.04f, 1f) else 0.04f)
        Turn.Previous -> along((1 - if (dx > 0) part else 0f).coerceAtLeast(0f))
        Turn.Last -> along(if (dx < 0) min(0.05f, part * 0.1f) else 0f)
    }
}

/**
 * Where the corner is when a finger that came down at [down] has dragged it by [moved]. It was [from], and is
 * under the fingertip itself once the finger has gone a little way, without a jump at the start.
 */
fun Paper.draggedByCorner(from: Spot, down: Spot, moved: Spot): Spot {
    val gap = from - down
    return hold(down + moved + gap * (1 - moved.length / CORNER_CATCH_UP).coerceAtLeast(0f))
}

private const val SIDEWAYS_REACH = 1.1f
private const val CORNER_CATCH_UP = 60f

/**
 * Whether a page that was dragged by [moved] and let go of at [speed] (dp a second) goes on over. A finger that
 * came back, or is on its way back, means no.
 */
fun turnsWhenLetGo(turn: Turn, byCorner: Boolean, moved: Spot, speed: Spot): Boolean {
    if (turn == Turn.Last) return false
    val far = if (byCorner) moved.length else abs(moved.x)
    val forward = when {
        byCorner -> moved.x < 20 && moved.y < 20
        turn == Turn.Previous -> moved.x > 0
        else -> moved.x < 0
    }
    if (!forward || far == 0f) return false
    val pace = if (byCorner) (speed.x * moved.x + speed.y * moved.y) / far else speed.x * (moved.x / far)
    return pace > -FLING && (far > TURN_DISTANCE || (pace > FLING && far > FLING_DISTANCE))
}

/** Whether a page that was caught on its way over goes on: where it is decides, unless it is flung up, down or sideways. */
fun Paper.turnsWhenCaught(spot: Spot, speed: Spot): Boolean {
    val along = if (abs(speed.x) > abs(speed.y)) speed.x else speed.y
    return if (abs(along) > FLING) along < 0 else spot.y < height * (1 - 2 * CAUGHT_PART)
}

/**
 * Whether a finger that came down on [touch] while a page went over [turn], and moved by [moved], means the page
 * after that one: it goes the same way again. The corner it may have come for is the next page's.
 */
fun startsAnother(turn: Turn, touch: Touch, moved: Spot): Boolean = when {
    touch == Touch.Corner -> turn == Turn.Next && (moved.x < 0 || moved.y < 0)
    abs(moved.x) <= abs(moved.y) -> false
    else -> (turn == Turn.Next && moved.x < 0) || (turn == Turn.Previous && moved.x > 0)
}

private const val TURN_DISTANCE = 110f
private const val FLING_DISTANCE = 30f
private const val FLING = 600f
private const val CAUGHT_PART = 0.3f

/** A pull this far down tears the page off when it is let go of. */
const val TEAR_DISTANCE = 150f
const val HOLE_COUNT = 24

/** How a page sits while it is pulled down by [distance]: held at first, then coming with the finger. */
class PullLook(distance: Float) {
    private val held = (distance / TEAR_DISTANCE).coerceIn(0f, 1f)
    private val free = (distance - TEAR_DISTANCE).coerceAtLeast(0f)
    val drop: Float = distance.coerceAtLeast(0f) * 0.35f + free * 0.65f
    val tilt: Float = held * 1.5f + min(3f, free * 0.015f)
    val tornHoles: Int = Math.round(held * HOLE_COUNT)
    val isReady: Boolean = distance >= TEAR_DISTANCE
}

/** Where a finger came down on the pad. [Edge] is the page's top, just under the strip. */
enum class Touch { Strip, Edge, Corner, Page }

/** What one finger is doing. [Other] is left to the page: scrolling, selecting and tapping. */
enum class PadMove { Undecided, Pull, Turn, Stopped, Other }

/**
 * What a finger that came down on [touch] and moved by [moved] is doing, for as long as it goes on. [slop] is how
 * far it moves before it counts, and [isHeld] a finger that rested long enough to be selecting.
 */
fun padMove(touch: Touch, moved: Spot, slop: Float, isHeld: Boolean, canPull: Boolean, canTurn: Boolean): PadMove {
    if (moved.length < slop) return PadMove.Undecided
    val isSideways = abs(moved.x) > abs(moved.y)
    val pulls = canPull && !isSideways && moved.y > 0
    val turns = canTurn && isSideways && !isHeld
    return when (touch) {
        Touch.Strip -> if (pulls) PadMove.Pull else PadMove.Other
        // Pulls as the strip does, but has words to select and scroll as well.
        Touch.Edge -> if (pulls && !isHeld) PadMove.Pull else if (turns) PadMove.Turn else PadMove.Other
        Touch.Corner -> if (canTurn) PadMove.Turn else PadMove.Other
        Touch.Page -> if (turns) PadMove.Turn else PadMove.Other
    }
}

/** The text sizes a pinch reaches, in parts of the usual one. */
val TextScales = 0.9f..1.45f

/** The text size after two fingers that were [from] apart are [to] apart. It holds at the usual size, and goes in whole hundredths. */
fun pinched(scale: Float, from: Float, to: Float): Float {
    val wanted = scale * to / from.coerceAtLeast(1f)
    val held = if (abs(wanted - 1) < 0.04f) 1f else wanted
    return Math.round(held.coerceIn(TextScales) * 100) / 100f
}
