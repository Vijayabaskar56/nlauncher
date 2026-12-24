package com.vijayabaskar.nlauncher.notes

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.vijayabaskar.nlauncher.notes.pad.PadMotion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** A card growing into the pad, or the pad shrinking into its card. [part] is read only while drawing. */
@Stable
internal class Grow(private val scope: CoroutineScope, private val animates: () -> Boolean) {
    /** Where the pad stands, or stood last. In pixels from the root's corner, like [card]. */
    var pad: Rect = Rect.Zero

    /** The card it grows out of or shrinks into. */
    var card: Rect? by mutableStateOf(null)
        private set

    /** How much of the way from the card to the pad it is. */
    var part by mutableFloatStateOf(1f)
        private set

    /** While this is on, both pages show. */
    var isMoving by mutableStateOf(false)
        private set
    private var run: Job? = null

    /** Whether the pad is on its way out, and not in. */
    private var isLeaving = false

    fun open(from: Rect) {
        isLeaving = false
        part = 0f
        go(from, to = 1f)
    }

    /**
     * Keeps the pad in view until All notes knows where its card is, and calls [shrink]. A card that is still
     * growing turns round instead, to the same place: false.
     */
    fun leave(): Boolean {
        isLeaving = true
        card?.let { growing ->
            go(growing, to = 0f)
            return false
        }
        run?.cancel()
        part = 1f
        isMoving = animates()
        return true
    }

    /** The pad is wanted after all, for a note asked for from outside. */
    fun stay() {
        if (isMoving && isLeaving) end()
    }

    fun shrink(into: Rect?) {
        if (isMoving) if (into == null) end() else go(into, to = 0f)
    }

    private fun go(card: Rect, to: Float) {
        run?.cancel()
        if (!animates()) return end()
        this.card = card
        isMoving = true
        val from = part
        run = scope.launch {
            animate(from, to, animationSpec = tween(PadMotion.GROW_MS, easing = PadMotion.Settle)) { now, _ -> part = now }
            end()
        }
    }

    private fun end() {
        run?.cancel()
        card = null
        part = 1f
        isMoving = false
    }
}

/** Lets the pad come out of its card, or go back into it. */
internal fun Modifier.growing(grow: Grow): Modifier = graphicsLayer {
    val card = grow.card ?: return@graphicsLayer
    translationY = (card.top - grow.pad.top) * (1 - grow.part)
    val height = lerp(card.height, size.height + EDGES.toPx(), grow.part)
    val corner = CornerRadius(18.dp.toPx())
    shape = GenericShape { size, _ -> addRoundRect(RoundRect(0f, 0f, size.width, height, corner)) }
    clip = true
}

/** What shows of the pages under the pad. */
private val EDGES = 20.dp
