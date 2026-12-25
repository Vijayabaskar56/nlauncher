package com.vijayabaskar.nlauncher.notifications

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import com.vijayabaskar.nlauncher.icons.orNullOnFailure
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Follows the phone's media sessions and publishes the one the card shows to [NotificationState].
 * Only works while [listener] holds notification access, which is what lets the launcher see
 * other apps' sessions. Callbacks arrive on the main thread; session metadata and artwork are read
 * off it, and a result is published only if no newer callback has arrived since. A session of one of
 * the [ignoredPlayers] is never published.
 */
internal class MediaTracker(
    context: Context,
    private val listener: ComponentName,
    private val ignoredPlayers: Flow<Set<String>>,
) {
    private val sessionManager = context.getSystemService(MediaSessionManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val gate = PublishGate()
    private var controllers: List<MediaController> = emptyList()
    private var stopped = false

    /** Null until the setting is read; nothing is published before, so an ignored player never flashes up. */
    private var ignored: Set<String>? = null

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
        scope.launch {
            ignoredPlayers.collect { players ->
                ignored = players
                publish()
            }
        }
    }

    fun stop() {
        if (stopped) return
        stopped = true
        runCatching { sessionManager.removeOnActiveSessionsChangedListener(sessionsListener) }
        controllers.forEach { controller -> controller.unregisterCallback(controllerCallback) }
        controllers = emptyList()
        // Invalidate in-flight reads and cancel them so a stale result cannot land after stop.
        gate.next()
        scope.cancel()
        // Clear synchronously on the main thread; the replacement tracker publishes after this.
        NotificationState.publishMedia(nowPlaying = null, onCommand = null)
    }

    private fun activeSessions(): List<MediaController> =
        runCatching { sessionManager.getActiveSessions(listener) }.getOrNull().orEmpty()

    private fun follow(active: List<MediaController>) {
        if (stopped) return
        controllers.forEach { controller -> controller.unregisterCallback(controllerCallback) }
        controllers = active
        NotificationState.addPlayers(active.map(MediaController::getPackageName))
        active.forEach { controller -> controller.registerCallback(controllerCallback, handler) }
        publish()
    }

    private fun publish() {
        if (stopped) return
        val ignored = ignored ?: return
        val token = gate.next()
        val active = controllers
        scope.launch {
            // Each read is a call into the player's process, and the metadata carries the
            // artwork, so every session is read once off the main thread and the snapshot used
            // throughout.
            val published = withContext(Dispatchers.Default) {
                // Another app wrote what is read here, so a session that cannot be read is left out.
                val snapshots = active.mapNotNull { controller ->
                    orNullOnFailure { SessionSnapshot(controller, controller.metadata, controller.playbackState) }
                }
                val candidates = snapshots.mapIndexed { index, snapshot -> snapshot.candidate(index) }
                val chosen = chooseSession(candidates, ignored)?.let { candidate -> snapshots[candidate.id] }
                chosen?.let { snapshot ->
                    orNullOnFailure { PublishedMedia(snapshot.nowPlaying()) { command -> snapshot.send(command) } }
                }
            }
            if (!gate.isCurrent(token)) return@launch
            if (published == null) {
                NotificationState.publishMedia(nowPlaying = null, onCommand = null)
            } else {
                NotificationState.publishMedia(published.nowPlaying, published.onCommand)
            }
        }
    }
}

/** One session's card state and its command handler, ready to publish on the main thread. */
private class PublishedMedia(
    val nowPlaying: NowPlaying,
    val onCommand: (MediaCommand) -> Unit,
)

/** One read of a session's metadata and state. */
private class SessionSnapshot(
    val controller: MediaController,
    val metadata: MediaMetadata?,
    val playbackState: PlaybackState?,
) {
    val status: PlaybackStatus = playbackState.status()
    val title: String? = metadata?.title()

    fun candidate(index: Int) = SessionCandidate(
        id = index,
        packageName = controller.packageName,
        status = status,
        lastUpdatedAt = playbackState?.lastPositionUpdateTime ?: 0L,
        hasTitle = !title.isNullOrBlank(),
    )

    fun nowPlaying(): NowPlaying {
        val isPlaying = status == PlaybackStatus.Playing
        return NowPlaying(
            title = title.orEmpty(),
            artist = metadata?.artist(),
            packageName = controller.packageName,
            artwork = metadata?.let { meta ->
                meta.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                    ?: meta.getBitmap(MediaMetadata.METADATA_KEY_ART)
                    ?: meta.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
            },
            isPlaying = isPlaying,
            controls = controlsFor(playbackState.sessionActions(), isPlaying),
            sessionActivity = controller.sessionActivity,
            progress = playbackState?.let { state ->
                mediaProgressOf(
                    positionMs = state.position,
                    durationMs = metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L,
                    updatedAtMs = state.lastPositionUpdateTime,
                    speed = state.playbackSpeed,
                )
            },
        )
    }

    /** Reads the state afresh: the card's button may come long after this snapshot. */
    fun send(command: MediaCommand) {
        val controls = controller.transportControls
        when (command) {
            MediaCommand.Previous -> controls.skipToPrevious()
            MediaCommand.Next -> controls.skipToNext()
            MediaCommand.PlayPause ->
                if (controller.playbackState.status() == PlaybackStatus.Playing) controls.pause() else controls.play()
        }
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
