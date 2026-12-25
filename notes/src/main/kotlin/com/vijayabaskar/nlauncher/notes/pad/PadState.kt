package com.vijayabaskar.nlauncher.notes.pad

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** How the pad moves by itself. */
internal object PadMotion {
    const val TURN_MS = 300
    const val TEAR_MS = 220
    const val RETURN_MS = 160
    const val GROW_MS = 240
    val EaseOutCubic = Easing { part -> 1 - (1 - part) * (1 - part) * (1 - part) }
    val Settle = CubicBezierEasing(0.2f, 0.9f, 0.25f, 1f)
}

/**
 * What a finger or a button is doing to the top page. [corner], [pull] and [fall] change on every frame, so they
 * are read only while drawing or placing. [has] asks whoever holds the notes whether there is a page that way, and
 * [turned] and [torn] tell them when a move is done.
 */
@Stable
internal class PadState(
    private val scope: CoroutineScope,
    private val animates: () -> Boolean,
    private val has: (Turn) -> Boolean,
    private val turned: (Int) -> Unit,
    private val torn: () -> Unit,
) {
    /** The page, in dp. */
    var paper by mutableStateOf(Paper(0f, 0f))

    /** Which way a page is going over. Null while none is. */
    var turn: Turn? by mutableStateOf(null)
        private set

    /** Where the turning page's corner is. */
    var corner by mutableStateOf(Spot(0f, 0f))
        private set

    /** How far the page is pulled down. */
    var pull by mutableFloatStateOf(0f)
        private set

    /** How much of the way off the screen a torn page has gone. */
    var fall by mutableFloatStateOf(0f)
        private set
    val isPulled: Boolean by derivedStateOf { pull > 0f }

    /** What the strip says about a pull, and which holes are torn. */
    val isReady: Boolean by derivedStateOf { PullLook(pull).isReady }
    val tornHoles: Int by derivedStateOf { PullLook(pull).tornHoles }

    /** The text size while two fingers change it. */
    var pinch: Float? by mutableStateOf(null)
    val isPinching: Boolean by derivedStateOf { pinch != null }

    /** Whether the page that was let go of last went on to its new place, and did not fall back. */
    var isGoingOn = false
        private set
    private var run: Job? = null
    private var ending: (() -> Unit)? = null

    /** Goes from here by itself, and then does [end]. */
    private fun run(ms: Int, easing: Easing, step: (Float) -> Unit, end: () -> Unit) {
        run?.cancel()
        ending = end
        if (!animates()) return finish()
        run = scope.launch {
            animate(0f, 1f, animationSpec = tween(ms, easing = easing)) { part, _ -> step(part) }
            finish()
        }
    }

    /** Ends whatever goes on by itself at once, as if it had run its course. */
    fun finish() {
        val end = ending
        ending = null
        run?.cancel()
        run = null
        end?.invoke()
    }

    /** Lets everything lie as it was, at once. */
    fun reset() {
        ending = null
        run?.cancel()
        turn = null
        pull = 0f
        fall = 0f
        pinch = null
    }

    /** Takes hold of a page that is turning by itself. False when none is. */
    fun catch(): Boolean {
        if (ending == null || turn == null) return false
        run?.cancel()
        ending = null
        return true
    }

    /** Where the corner starts when a page is turned [turn]. */
    fun restOf(turn: Turn): Spot = when (turn) {
        Turn.Next -> paper.folded
        Turn.Previous -> paper.over
        Turn.Last -> paper.corner
    }

    fun drag(turn: Turn, corner: Spot) {
        this.corner = corner
        this.turn = turn
    }

    /** Lets go of the page: it goes on over, or falls back. */
    fun settle(goesOn: Boolean) {
        val turn = turn ?: return
        val from = corner
        val to = if (goesOn) if (turn == Turn.Next) paper.over else paper.folded else restOf(turn)
        isGoingOn = goesOn
        run(PadMotion.TURN_MS, PadMotion.EaseOutCubic, step = { part -> corner = paper.between(from, to, part) }) {
            if (goesOn) land() else this.turn = null
        }
    }

    /** Lays the turning page down where it was going, at once. */
    fun land() {
        val turn = turn ?: return
        this.turn = null
        turned(if (turn == Turn.Next) 1 else -1)
    }

    /** Turns a page without a finger, if there is one that way. One that is still turning lands first. */
    fun turn(turn: Turn) {
        finish()
        if (!has(turn)) return
        drag(turn, restOf(turn))
        settle(goesOn = true)
    }

    fun pullTo(distance: Float) {
        pull = distance.coerceAtLeast(0f)
    }

    /** Lets go of a pulled page: it flies off, or goes back up. */
    fun release(tears: Boolean) {
        val from = pull
        if (tears) {
            run(PadMotion.TEAR_MS, PadMotion.Settle, step = { part -> fall = part }) {
                pull = 0f
                fall = 0f
                torn()
            }
        } else {
            run(PadMotion.RETURN_MS, PadMotion.Settle, step = { part -> pull = from * (1 - part) }) { pull = 0f }
        }
    }

    /** Tears the page off without a finger. */
    fun tear() {
        finish()
        pull = 1f
        release(tears = true)
    }
}
