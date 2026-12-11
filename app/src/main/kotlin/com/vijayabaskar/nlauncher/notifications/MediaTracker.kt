package com.vijayabaskar.nlauncher.notifications

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper

/**
 * Follows the phone's media sessions and publishes the one the card shows to [NotificationState].
 * Only works while [listener] holds notification access, which is what lets the launcher see
 * other apps' sessions. Runs on the main thread.
 */
internal class MediaTracker(context: Context, private val listener: ComponentName) {
    private val sessionManager = context.getSystemService(MediaSessionManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private var controllers: List<MediaController> = emptyList()

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { active ->
        follow(active.orEmpty())
    }

    /**
     * On every session, not just the shown one: the sessions-changed listener does not fire when
     * a session starts or stops playing, and another app starting to play must take the card.
     */
    private val controllerCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = publish()
        override fun onMetadataChanged(metadata: MediaMetadata?) = publish()
        override fun onSessionDestroyed() = follow(activeSessions())
    }

    fun start() {
        // Throws when access was withdrawn between the connect and this call.
        val registered = runCatching {
            sessionManager.addOnActiveSessionsChangedListener(sessionsListener, listener, handler)
        }
        if (registered.isFailure) return
        follow(activeSessions())
    }

    fun stop() {
        runCatching { sessionManager.removeOnActiveSessionsChangedListener(sessionsListener) }
        follow(emptyList())
    }

    private fun activeSessions(): List<MediaController> =
        runCatching { sessionManager.getActiveSessions(listener) }.getOrNull().orEmpty()

    private fun follow(active: List<MediaController>) {
        controllers.forEach { controller -> controller.unregisterCallback(controllerCallback) }
        controllers = active
        active.forEach { controller -> controller.registerCallback(controllerCallback, handler) }
        publish()
    }

    private fun publish() {
        val candidates = controllers.mapIndexed { index, controller -> controller.candidate(index) }
        val chosen = chooseSession(candidates)?.let { candidate -> controllers[candidate.id] }
        if (chosen == null) {
            NotificationState.publishMedia(nowPlaying = null, onCommand = null)
            return
        }
        NotificationState.publishMedia(nowPlaying = chosen.nowPlaying()) { command -> chosen.send(command) }
    }
}

private fun MediaController.candidate(index: Int) = SessionCandidate(
    id = index,
    status = playbackState.status(),
    lastUpdatedAt = playbackState?.lastPositionUpdateTime ?: 0L,
    hasTitle = !metadata?.title().isNullOrBlank(),
)

private fun MediaController.nowPlaying(): NowPlaying {
    val isPlaying = playbackState.status() == PlaybackStatus.Playing
    return NowPlaying(
        title = metadata?.title().orEmpty(),
        artist = metadata?.artist(),
        packageName = packageName,
        artwork = metadata?.let { meta ->
            meta.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                ?: meta.getBitmap(MediaMetadata.METADATA_KEY_ART)
                ?: meta.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        },
        isPlaying = isPlaying,
        controls = controlsFor(playbackState.sessionActions(), isPlaying),
        sessionActivity = sessionActivity,
    )
}

private fun MediaController.send(command: MediaCommand) {
    val controls = transportControls
    when (command) {
        MediaCommand.Previous -> controls.skipToPrevious()
        MediaCommand.Next -> controls.skipToNext()
        MediaCommand.PlayPause ->
            if (playbackState.status() == PlaybackStatus.Playing) controls.pause() else controls.play()
    }
}

private fun PlaybackState?.status(): PlaybackStatus = when (this?.state) {
    PlaybackState.STATE_PLAYING,
    PlaybackState.STATE_BUFFERING,
    PlaybackState.STATE_CONNECTING,
    PlaybackState.STATE_FAST_FORWARDING,
    PlaybackState.STATE_REWINDING,
    PlaybackState.STATE_SKIPPING_TO_NEXT,
    PlaybackState.STATE_SKIPPING_TO_PREVIOUS,
    PlaybackState.STATE_SKIPPING_TO_QUEUE_ITEM,
    -> PlaybackStatus.Playing
    PlaybackState.STATE_PAUSED -> PlaybackStatus.Paused
    else -> PlaybackStatus.Stopped
}

private fun PlaybackState?.sessionActions(): SessionActions {
    val bits = this?.actions ?: 0L
    fun has(action: Long) = bits and action != 0L
    return SessionActions(
        canPlay = has(PlaybackState.ACTION_PLAY),
        canPause = has(PlaybackState.ACTION_PAUSE),
        canPlayPause = has(PlaybackState.ACTION_PLAY_PAUSE),
        canSkipPrevious = has(PlaybackState.ACTION_SKIP_TO_PREVIOUS),
        canSkipNext = has(PlaybackState.ACTION_SKIP_TO_NEXT),
    )
}

private fun MediaMetadata.title(): String? =
    getString(MediaMetadata.METADATA_KEY_TITLE) ?: getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)

private fun MediaMetadata.artist(): String? = getString(MediaMetadata.METADATA_KEY_ARTIST)
    ?: getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
    ?: getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
