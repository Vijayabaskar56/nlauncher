package com.vijayabaskar.nlauncher.notifications

/** A media session's state, reduced to what choosing one needs. */
enum class PlaybackStatus {
    /** Playing, or about to: buffering, connecting, seeking or skipping. */
    Playing,
    Paused,

    /** Stopped, failed or never started. */
    Stopped,
}

/** One active media session as the choice sees it. */
data class SessionCandidate(
    /** The session's place in the system's list, which comes most recently active first. */
    val id: Int,
    /** The app the session belongs to. */
    val packageName: String,
    val status: PlaybackStatus,
    /** When the session last reported its state, on the elapsed-realtime clock. */
    val lastUpdatedAt: Long,
    val hasTitle: Boolean,
)

/** The transport actions a session says it supports. */
data class SessionActions(
    val canPlay: Boolean,
    val canPause: Boolean,
    val canPlayPause: Boolean,
    val canSkipPrevious: Boolean,
    val canSkipNext: Boolean,
)

/** Which buttons the media card shows. */
data class MediaControls(
    val previous: Boolean = false,
    val playPause: Boolean = false,
    val next: Boolean = false,
)

/**
 * Drops a stale off-main publish: each request takes a token, and only the latest token may
 * publish its result.
 */
internal class PublishGate {
    private var generation = 0L

    fun next(): Long = ++generation

    fun isCurrent(token: Long): Boolean = token == generation
}

private val sessionOrder = compareBy<SessionCandidate> { candidate -> candidate.status != PlaybackStatus.Playing }
    .thenByDescending { candidate -> candidate.lastUpdatedAt }

/**
 * The session the card shows. A stopped session or one with no title has nothing to show, and the
 * user turned [ignoredPlayers] off. Of the rest, a playing session beats a paused one, then the
 * most recently updated wins, then the system's own order.
 */
fun chooseSession(
    candidates: List<SessionCandidate>,
    ignoredPlayers: Set<String> = emptySet(),
): SessionCandidate? = candidates
    .filter { candidate -> candidate.status != PlaybackStatus.Stopped && candidate.hasTitle }
    .filterNot { candidate -> candidate.packageName in ignoredPlayers }
    // A stable sort, so a full tie keeps the system's order.
    .sortedWith(sessionOrder)
    .firstOrNull()

/** The buttons a session supports. Play or pause shows only if the session can do the one its state calls for. */
fun controlsFor(actions: SessionActions, isPlaying: Boolean): MediaControls {
    val canToggle = actions.canPlayPause || if (isPlaying) actions.canPause else actions.canPlay
    return MediaControls(previous = actions.canSkipPrevious, playPause = canToggle, next = actions.canSkipNext)
}
