package com.vijayabaskar.nlauncher.notifications

/**
 * Where a track was when its session last reported, on the elapsed-realtime clock. A session
 * reports only on a change of state, so the position in between is worked out from the speed.
 */
data class MediaProgress(
    val positionMs: Long,
    val durationMs: Long,
    /** When [positionMs] was read, on `SystemClock.elapsedRealtime()`. */
    val updatedAtMs: Long,
    val speed: Float,
) {
    fun positionAt(nowMs: Long, isPlaying: Boolean): Long {
        val run = if (isPlaying) ((nowMs - updatedAtMs).coerceAtLeast(0) * speed).toLong() else 0L
        return (positionMs + run).coerceIn(0, durationMs.coerceAtLeast(0))
    }

    /** How far through the track, 0 to 1; null when the session names no length. */
    fun fractionAt(nowMs: Long, isPlaying: Boolean): Float? {
        if (durationMs <= 0) return null
        return positionAt(nowMs, isPlaying).toFloat() / durationMs
    }
}

/** A progress line only when the session reports both a position and a length. */
fun mediaProgressOf(positionMs: Long, durationMs: Long, updatedAtMs: Long, speed: Float): MediaProgress? {
    if (positionMs < 0 || durationMs <= 0) return null
    return MediaProgress(positionMs, durationMs, updatedAtMs, speed)
}
