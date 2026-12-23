package com.vijayabaskar.nlauncher.ui.components

import androidx.compose.animation.core.animate
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import com.vijayabaskar.nlauncher.theme.V2Motion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * How much taller than its opening height a sheet that opens partway has been dragged. The panel is
 * measured at that height rather than slid up from under the edge, so its last row and its buttons are
 * in reach at every height.
 */
@Stable
internal class V2SheetGrowth {
    private val extra = mutableFloatStateOf(0f)
    private var settleJob: Job? = null

    /** From the last layout: the room between the opening and the full height, and how much of it shows. */
    private var roomPx = 0f
    private var shownPx = 0f

    /** Whether the last layout cut the contents off, so there is more to grow for. */
    private var isCutOff = false

    /** Whether this drag has made the sheet shorter; a flick down then closes it from any height. */
    var gaveWay = false
        private set

    val canGrow: Boolean get() = isCutOff && extra.floatValue < roomPx

    /** Whether the finger let go somewhere between the two heights. */
    val isBetween: Boolean get() = shownPx > 0f && shownPx < roomPx

    /** Follows the finger by [deltaPx] (positive is down) and returns the part it used. */
    fun drag(deltaPx: Float): Float {
        cancelSettle()
        // Contents that ended before the full height leave some of [extra] unused.
        val before = if (isCutOff) extra.floatValue else minOf(extra.floatValue, shownPx)
        val highest = if (isCutOff) roomPx else before
        val after = (before - deltaPx).coerceIn(0f, highest)
        extra.floatValue = after
        shownPx = after
        if (after < before) gaveWay = true
        return before - after
    }

    /** Settles at whichever height is nearer, or the one a flick faster than [flingPx] points to. */
    fun settle(scope: CoroutineScope, disabled: Boolean, velocityPx: Float, flingPx: Float) {
        gaveWay = false
        if (!isBetween) return
        val target = when {
            velocityPx < -flingPx -> roomPx
            velocityPx > flingPx -> 0f
            shownPx > roomPx / 2f -> roomPx
            else -> 0f
        }
        if (disabled) {
            extra.floatValue = target
            return
        }
        settleJob = scope.launch {
            animate(
                initialValue = extra.floatValue,
                targetValue = target,
                initialVelocity = -velocityPx,
                animationSpec = V2Motion.settle(visibilityThreshold = 1f),
            ) { value, _ -> extra.floatValue = value.coerceIn(0f, roomPx) }
        }
    }

    fun cancelSettle() {
        settleJob?.cancel()
        settleJob = null
    }

    fun reset() {
        cancelSettle()
        gaveWay = false
        extra.floatValue = 0f
    }

    /** Measures the panel at its height now: [openingPx] and whatever the finger has added. */
    fun height(openingPx: Float): Modifier = Modifier.layout { measurable, constraints ->
        val full = constraints.maxHeight
        val opening = minOf(openingPx.toInt(), full)
        roomPx = (full - opening).toFloat()
        val cap = (opening + extra.floatValue.toInt()).coerceAtMost(full)
        val placeable = measurable.measure(constraints.copy(maxHeight = cap))
        isCutOff = placeable.height >= cap
        shownPx = (placeable.height - opening).coerceAtLeast(0).toFloat()
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }
}
