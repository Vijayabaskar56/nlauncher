package com.vijayabaskar.nlauncher.icons

import androidx.compose.ui.graphics.ImageBitmap
import java.util.WeakHashMap

/**
 * When each live icon bitmap (the clock's, the calendar's) stops being right, so whatever shows it
 * can ask for a new one then, and nothing else ticks. Keyed weakly by the bitmap, so a dropped
 * icon is forgotten with it.
 */
object LiveIconExpiry {
    private val expiries = WeakHashMap<ImageBitmap, Long>()

    @Synchronized
    fun mark(icon: ImageBitmap, expiresAtMillis: Long) {
        expiries[icon] = expiresAtMillis
    }

    /** Epoch milliseconds when [icon] goes stale, or null for an icon that never does. */
    @Synchronized
    fun of(icon: ImageBitmap): Long? = expiries[icon]
}
