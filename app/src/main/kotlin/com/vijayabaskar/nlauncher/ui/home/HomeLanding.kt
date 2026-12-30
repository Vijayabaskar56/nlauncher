package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.util.lerp
import com.vijayabaskar.nlauncher.homegrid.HomeItemKey
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** What Home's return landing starts from: the launched icon small, the rest of Home zoomed in. */
internal const val LandingIconStartScale = 0.85f
internal const val LandingHomeStartScale = 1.03f

/**
 * Home's landing after a launched app closes: the icon it opened from pops back to full size while
 * the rest of Home settles from a slight zoom. Provided through [LocalHomeLanding].
 */
@Stable
internal class HomeLanding {
    class Arrival(val icon: HomeItemKey) {
        val zoom = Animatable(0f)
        val pop = Animatable(0f)
    }

    /** The landing playing now, or null. */
    var arrival by mutableStateOf<Arrival?>(null)
        private set

    /** Starts a landing from [icon], taking over any landing already playing. */
    fun play(icon: HomeItemKey) {
        arrival = Arrival(icon)
    }

    /** Ends [landed] unless a newer landing has taken its place. */
    fun finish(landed: Arrival) {
        if (arrival === landed) arrival = null
    }

    /** Stops a landing part way, showing Home at rest at once. */
    fun cut() {
        arrival = null
    }

    /** How far the rest of Home is zoomed in from [LandingHomeStartScale] to 1. Read only while drawing. */
    fun homeScale(): Float = arrival?.let { landing -> lerp(LandingHomeStartScale, 1f, landing.zoom.value) } ?: 1f

    /** How big [key]'s icon is drawn, from [LandingIconStartScale] to 1. Read only while drawing. */
    fun iconScale(key: HomeItemKey): Float =
        arrival?.takeIf { landing -> landing.icon == key }?.let { landing -> lerp(LandingIconStartScale, 1f, landing.pop.value) } ?: 1f
}

/** Home's landing motion, provided by the launcher when a tile has just been opened from. */
internal val LocalHomeLanding = compositionLocalOf<HomeLanding?> { null }

/** Plays [landing] when it starts: the icon pops back to full size and Home settles from its slight zoom. */
@Composable
internal fun HomeLandingEffect(landing: HomeLanding?) {
    val disabled = rememberAnimationsDisabled()
    val arrival = landing?.arrival
    LaunchedEffect(landing, arrival, disabled) {
        if (landing == null || arrival == null) return@LaunchedEffect
        try {
            if (disabled) {
                arrival.zoom.snapTo(1f)
                arrival.pop.snapTo(1f)
            } else {
                coroutineScope {
                    launch { arrival.zoom.animateTo(1f, V2Motion.settle()) }
                    launch { arrival.pop.animateTo(1f, V2Motion.expand()) }
                }
            }
        } finally {
            landing.finish(arrival)
        }
    }
}
