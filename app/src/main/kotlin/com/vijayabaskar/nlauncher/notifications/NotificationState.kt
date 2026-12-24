package com.vijayabaskar.nlauncher.notifications

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** An app as notifications name it: a package in one user profile. */
data class NotifyingApp(val packageName: String, val userSerial: Long)

/** A button on the media card. */
enum class MediaCommand { Previous, PlayPause, Next }

/**
 * What the launcher knows from the phone's notifications. The system creates the listener that
 * fills this, so it lives for the whole process rather than in a view model. Everything is empty
 * until the user grants notification access. Nothing here is written to disk.
 */
object NotificationState {
    private val badgeCounts = MutableStateFlow<Map<NotifyingApp, Int>>(emptyMap())
    private val playing = MutableStateFlow<NowPlaying?>(null)
    private val seenPlayers = MutableStateFlow<Set<String>>(emptySet())

    /** Set while the listener tracks a session; it carries the card's buttons to that session. */
    @Volatile
    private var mediaCommandHandler: ((MediaCommand) -> Unit)? = null

    /** How many notifications each app is showing. Apps with none are absent. */
    val badges: StateFlow<Map<NotifyingApp, Int>> = badgeCounts

    /** The session the media card shows, or null while none is playing or paused. */
    val nowPlaying: StateFlow<NowPlaying?> = playing

    /**
     * Packages that have had a media session since the listener connected, followed or not. Settings
     * offers them beside the apps that say they play media, since a browser or video app does not.
     */
    val players: StateFlow<Set<String>> = seenPlayers

    fun sendMediaCommand(command: MediaCommand) {
        mediaCommandHandler?.invoke(command)
    }

    internal fun publishBadges(counts: Map<NotifyingApp, Int>) {
        badgeCounts.value = counts
    }

    internal fun publishMedia(nowPlaying: NowPlaying?, onCommand: ((MediaCommand) -> Unit)?) {
        mediaCommandHandler = onCommand
        playing.value = nowPlaying
    }

    internal fun addPlayers(packageNames: List<String>) {
        seenPlayers.value += packageNames
    }

    /** Access was withdrawn or the listener stopped: forget everything. */
    internal fun clear() {
        seenPlayers.value = emptySet()
        publishBadges(emptyMap())
        publishMedia(nowPlaying = null, onCommand = null)
    }
}
