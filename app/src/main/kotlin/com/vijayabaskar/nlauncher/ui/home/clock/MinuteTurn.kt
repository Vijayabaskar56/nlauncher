package com.vijayabaskar.nlauncher.ui.home.clock

import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.MotionDurationScale
import com.vijayabaskar.nlauncher.theme.V2Motion
import kotlinx.coroutines.currentCoroutineContext
import java.time.ZonedDateTime

// The dot clock's minute turn, signature moment 1 in docs/DESIGN.md. Each row starts a little
// after the row above it, and a dot goes out faster than one comes on.
private const val DotOffMs = 100f
private const val DotOnMs = 160f
private const val RowDelayMs = 13f

/** How long the whole turn takes: the bottom row's delay and the slower of the two changes. */
internal const val MinuteTurnMs = (DotGlyphs.ROWS - 1) * RowDelayMs + DotOnMs

private const val NanosPerMs = 1_000_000f

/** A tick read later than this into its minute was held back while Home could not show it. */
private const val FreshTickSeconds = 2

/**
 * The minute, counted from the epoch, that the clock just turned to, or null when the figure must
 * snap to [next]: the clock or the zone was set (not [ticked]), minutes were missed, the tick came
 * late (the system holds ticks back from an app it has paused), or Home is not free to move
 * ([motionAllowed]).
 */
internal fun turnedMinute(
    previous: ZonedDateTime,
    next: ZonedDateTime,
    ticked: Boolean,
    motionAllowed: Boolean,
): Long? {
    val minute = next.epochMinute()
    val isNextMinute = previous.zone == next.zone && minute == previous.epochMinute() + 1
    return minute.takeIf { ticked && motionAllowed && isNextMinute && next.second <= FreshTickSeconds }
}

private fun ZonedDateTime.epochMinute(): Long = Math.floorDiv(toEpochSecond(), 60L)

/** How lit a dot is, 0 to 1, [elapsedMs] into a turn that found it at [from] and leaves it [lit]. */
internal fun dotLevel(from: Float, lit: Boolean, row: Int, elapsedMs: Float): Float {
    val target = if (lit) 1f else 0f
    val fraction = (elapsedMs - row * RowDelayMs) / (if (lit) DotOnMs else DotOffMs)
    return when {
        fraction <= 0f -> from
        fraction >= 1f -> target
        else -> from + (target - from) * V2Motion.EaseOut.transform(fraction)
    }
}

/**
 * One figure of the dot clock and how it takes over from the figure before it. Only the [moving]
 * dots change, each away from its level in [from], by [elapsedMs], which is read while drawing and
 * never in composition.
 *
 * [turnedTo] is the minute whose tick brought this figure, from [turnedMinute].
 */
@Stable
internal class DotTurn(val grid: DotGrid, val turnedTo: Long?, private val from: FloatArray) {
    /** Indices into the grid's cells of the dots this turn changes. Empty when the figure snapped. */
    val moving: IntArray = grid.cells.indices.filter { index -> from[index] != grid.cells[index].target }.toIntArray()

    val elapsedMs = mutableFloatStateOf(if (moving.isEmpty()) MinuteTurnMs else 0f)

    val isSettled: Boolean get() = elapsedMs.floatValue >= MinuteTurnMs

    /** How lit the dot at [index] is now. */
    fun level(index: Int): Float {
        val cell = grid.cells[index]
        return dotLevel(from[index], cell.lit, cell.row, elapsedMs.floatValue)
    }

    /**
     * Plays the turn, a frame at a time, and returns when it has settled, so nothing runs between
     * minutes. The moment [motionAllowed] stops holding, the figure jumps to its end.
     */
    suspend fun run(motionAllowed: () -> Boolean) {
        if (isSettled) return
        val durationScale = currentCoroutineContext()[MotionDurationScale]?.scaleFactor ?: 1f
        val turnNanos = MinuteTurnMs * NanosPerMs * durationScale
        val start = withFrameNanos { it }
        while (!isSettled) {
            withFrameNanos { now ->
                val passed = now - start
                val playing = passed < turnNanos && motionAllowed()
                elapsedMs.floatValue = if (playing) passed / turnNanos * MinuteTurnMs else MinuteTurnMs
            }
        }
    }
}

private val DotCell.target: Float get() = if (lit) 1f else 0f

/**
 * The figure that shows [grid] after [previous]. It turns, from whatever levels are on screen, only
 * when a new minute's tick brought it ([turnedTo]) and it keeps its width, so every digit keeps its
 * place; else it snaps.
 */
internal fun nextDotTurn(previous: DotTurn?, grid: DotGrid, turnedTo: Long?): DotTurn {
    val turns = turnedTo != null && turnedTo != previous?.turnedTo && grid.columns == previous?.grid?.columns
    return DotTurn(
        grid = grid,
        turnedTo = turnedTo,
        from = FloatArray(grid.cells.size) { index ->
            if (turns) previous.level(index) else grid.cells[index].target
        },
    )
}
