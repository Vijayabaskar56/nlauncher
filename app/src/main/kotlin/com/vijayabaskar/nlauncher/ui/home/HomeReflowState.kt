package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import com.vijayabaskar.nlauncher.homegrid.GridPlacement
import com.vijayabaskar.nlauncher.homegrid.HomeItemKey
import com.vijayabaskar.nlauncher.theme.V2Motion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Animates the items a drag or resize preview moves. Each track holds an item's drawn cell; a
 * graphics-layer modifier reads the tracks in its draw lambda, so previewing a new arrangement
 * never recomposes Home, its pages or its tiles. When no preview is active, each track springs
 * back to its item's real cell and is removed once there.
 */
@Stable
internal class HomeReflowState {
    class DrawnCell(val page: Int, val x: Float, val y: Float)

    private class Track(val page: Int, x: Float, y: Float) {
        val x = Animatable(x)
        val y = Animatable(y)
        var target: GridPlacement? = null
        var job: Job? = null
        var animating: Boolean = false
    }

    private val tracks = mutableStateMapOf<HomeItemKey, Track>()
    private var base: Map<HomeItemKey, GridPlacement> = emptyMap()
    private var previewActive = false

    /** The cell [key] is drawn in, or null while it sits at its real cell. Read only in draw. */
    fun drawn(key: HomeItemKey): DrawnCell? {
        val track = tracks[key] ?: return null
        return DrawnCell(track.page, track.x.value, track.y.value)
    }

    /** Updates every item's real cell after Home changed. Tracks still heading there finish. */
    fun setBase(
        next: Map<HomeItemKey, GridPlacement>,
        scope: CoroutineScope,
        animationsDisabled: Boolean,
    ) {
        base = next
        val keys = tracks.keys.toList()
        for (key in keys) {
            val track = tracks[key] ?: continue
            val actual = next[key]
            if (actual == null) {
                track.job?.cancel()
                tracks.remove(key)
                continue
            }
            if (previewActive) {
                if (track.target == actual && !track.animating) tracks.remove(key)
                continue
            }
            if (track.target == actual) {
                if (!track.animating && atTarget(track, actual)) tracks.remove(key)
            } else {
                retarget(key, track, actual, scope, animationsDisabled)
            }
        }
    }

    /**
     * Shows [placements] as where items are drawn: every item on the page is previewed at its
     * placement in the map, or back at its real [base] cell when absent. An empty map clears the
     * preview and springs every moved item home.
     */
    fun show(
        placements: Map<HomeItemKey, GridPlacement>,
        base: Map<HomeItemKey, GridPlacement>,
        scope: CoroutineScope,
        animationsDisabled: Boolean,
    ) {
        this.base = base
        previewActive = placements.isNotEmpty()
        val keys = base.keys + tracks.keys.toList()
        for (key in keys.toSet()) {
            val actual = base[key]
            val track = tracks[key]
            if (actual == null) {
                if (track != null) {
                    track.job?.cancel()
                    tracks.remove(key)
                }
                continue
            }
            val desired = placements[key]?.takeIf { placement -> placement.page == actual.page } ?: actual
            if (desired == actual) {
                if (track != null) retarget(key, track, actual, scope, animationsDisabled)
            } else if (track == null) {
                val created = Track(actual.page, actual.rect.x.toFloat(), actual.rect.y.toFloat())
                tracks[key] = created
                retarget(key, created, desired, scope, animationsDisabled)
            } else if (track.target != desired) {
                retarget(key, track, desired, scope, animationsDisabled)
            }
        }
    }

    /** Springs every moved item back to its real cell. */
    fun clear(base: Map<HomeItemKey, GridPlacement>, scope: CoroutineScope, animationsDisabled: Boolean) =
        show(emptyMap(), base, scope, animationsDisabled)

    private fun retarget(
        key: HomeItemKey,
        track: Track,
        destination: GridPlacement,
        scope: CoroutineScope,
        animationsDisabled: Boolean,
    ) {
        track.target = destination
        track.job?.cancel()
        if (animationsDisabled) {
            if (destination == base[key]) {
                tracks.remove(key)
            } else {
                val replacement = Track(destination.page, destination.rect.x.toFloat(), destination.rect.y.toFloat())
                replacement.target = destination
                tracks[key] = replacement
            }
            return
        }
        track.animating = true
        track.job = scope.launch {
            coroutineScope {
                launch {
                    track.x.animateTo(destination.rect.x.toFloat(), V2Motion.settle(visibilityThreshold = 0.001f))
                }
                launch {
                    track.y.animateTo(destination.rect.y.toFloat(), V2Motion.settle(visibilityThreshold = 0.001f))
                }
            }
            track.animating = false
            if (tracks[key] === track && base[key] == destination) tracks.remove(key)
        }
    }

    private fun atTarget(track: Track, placement: GridPlacement): Boolean =
        abs(track.x.value - placement.rect.x) < 0.001f && abs(track.y.value - placement.rect.y) < 0.001f
}

/**
 * Draws an item at its animated preview cell instead of its laid-out [base] cell. Reads the
 * animation only in the layer lambda, so a reflow never recomposes the tile.
 */
internal fun Modifier.reflow(
    state: HomeReflowState?,
    key: HomeItemKey,
    base: GridPlacement,
    pitchX: Dp,
    pitchY: Dp,
): Modifier {
    if (state == null) return this
    return graphicsLayer {
        val drawn = state.drawn(key) ?: return@graphicsLayer
        if (drawn.page != base.page) return@graphicsLayer
        translationX = (drawn.x - base.rect.x) * pitchX.toPx()
        translationY = (drawn.y - base.rect.y) * pitchY.toPx()
    }
}
