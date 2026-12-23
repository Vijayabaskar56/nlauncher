package com.vijayabaskar.nlauncher.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.core.content.ContextCompat
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException

/** How often the position moves while a sound plays; nothing ticks otherwise. */
private const val POSITION_TICK_MS = 250L

/** A sound that is open and ready to start. */
internal interface PreviewSound {
    val durationMs: Long
    val positionMs: Long
    fun start()
    fun release()
}

/** Where [AudioPreviewPlayer] gets its sounds, and the phone's leave to play them. Both calls may block. */
internal interface PreviewSounds {
    /** Opens [uri], or throws when it cannot be played. [ended] completes at its end, or fails if it breaks off. */
    fun open(uri: String, ended: CompletableDeferred<Unit>): PreviewSound

    /** Quiets other apps until the returned handle closes; null when refused. [onLost] may run on any thread. */
    fun takeFocus(onLost: () -> Unit): AutoCloseable?
}

/**
 * Plays one sound at a time from the results. The sound is opened, started and released off the
 * main thread; everything else, state included, belongs to the main thread. Another app taking the
 * audio focus stops the sound, since a preview has no paused state to come back to.
 */
internal class AudioPreviewPlayer(
    private val sounds: PreviewSounds,
    private val onFailed: () -> Unit,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : AudioPreview {
    override var playingUri: String? by mutableStateOf(null)
        private set
    override var positionMs: Long by mutableLongStateOf(0L)
        private set
    override var durationMs: Long by mutableLongStateOf(0L)
        private set

    private var session: Job? = null

    override fun toggle(uri: String) {
        val wasPlaying = playingUri == uri
        val previous = session
        stop()
        if (wasPlaying) return
        // At once, so the button answers the tap while the file is still being opened.
        playingUri = uri
        session = scope.launch {
            // The sound before is gone before this one is heard, even if this one is stopped meanwhile.
            withContext(NonCancellable) { previous?.join() }
            play(uri)
        }
    }

    override fun stop() {
        session?.cancel()
        clear()
    }

    /** Stops for good; the player cannot be used after. */
    fun release() {
        stop()
        scope.cancel()
    }

    private fun clear() {
        playingUri = null
        positionMs = 0
        durationMs = 0
    }

    private suspend fun play(uri: String) {
        val ended = CompletableDeferred<Unit>()
        // Set inside the blocking work, so a sound opened just as the session is cancelled is still released.
        var sound: PreviewSound? = null
        var focus: AutoCloseable? = null
        try {
            val playing = withContext(ioDispatcher) {
                // Opened first, so a file that cannot play never interrupts another app's music.
                val opened = sounds.open(uri, ended).also { sound = it }
                ensureActive()
                focus = sounds.takeFocus(onLost = { ended.complete(Unit) }) ?: throw IOException("Audio focus refused")
                ensureActive()
                opened.apply(PreviewSound::start)
            }
            durationMs = playing.durationMs
            while (!ended.isCompleted) {
                positionMs = playing.positionMs
                withTimeoutOrNull(POSITION_TICK_MS) { ended.await() }
            }
            ended.await()
            clear()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            clear()
            onFailed()
        } finally {
            withContext(NonCancellable + ioDispatcher) {
                sound?.release()
                focus?.close()
            }
        }
    }
}

/** Sounds from the platform's own player. */
private class MediaPlayerSounds(private val context: Context) : PreviewSounds {
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

    override fun open(uri: String, ended: CompletableDeferred<Unit>): PreviewSound {
        val player = MediaPlayer()
        try {
            player.setAudioAttributes(attributes)
            player.setOnCompletionListener { ended.complete(Unit) }
            player.setOnErrorListener { _, what, _ -> ended.completeExceptionally(IOException("Player error $what")) }
            player.setDataSource(context, Uri.parse(uri))
            player.prepare()
        } catch (error: Exception) {
            player.release()
            throw error
        }
        return object : PreviewSound {
            override val durationMs: Long get() = player.duration.toLong().coerceAtLeast(0)
            override val positionMs: Long get() = player.currentPosition.toLong()
            override fun start() = player.start()
            override fun release() = player.release()
        }
    }

    override fun takeFocus(onLost: () -> Unit): AutoCloseable? {
        val audio = context.getSystemService(AudioManager::class.java) ?: return null
        // Transient, so music that was playing comes back when the preview ends.
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(attributes)
            .setOnAudioFocusChangeListener(
                // Android lowers the volume by itself for a sound that only asks this one to duck.
                { change -> if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) onLost() },
                Handler(Looper.getMainLooper()),
            )
            .build()
        if (audio.requestAudioFocus(request) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return null
        // Headphones pulled out: stop, rather than carry on aloud through the speaker.
        val unplugged = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = onLost()
        }
        ContextCompat.registerReceiver(context, unplugged, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY), ContextCompat.RECEIVER_NOT_EXPORTED)
        return AutoCloseable {
            context.unregisterReceiver(unplugged)
            audio.abandonAudioFocusRequest(request)
        }
    }
}

/**
 * The player for Search's sound rows. It stops when the launcher leaves the foreground, when this
 * leaves the composition, and once [isListed] says the playing file's row is gone. [isListed] may
 * read snapshot state; it is asked only while a sound plays, and never recomposes the caller.
 */
@Composable
internal fun rememberAudioPreview(isListed: (uri: String) -> Boolean, onFailed: () -> Unit): AudioPreview {
    val context = LocalContext.current.applicationContext
    val currentOnFailed by rememberUpdatedState(onFailed)
    val player = remember(context) { AudioPreviewPlayer(MediaPlayerSounds(context), onFailed = { currentOnFailed() }) }
    DisposableEffect(player) { onDispose(player::release) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { player.stop() }
    StopWhenUnlisted(player, isListed)
    return player
}

@Composable
internal fun StopWhenUnlisted(preview: AudioPreview, isListed: (uri: String) -> Boolean) {
    val currentIsListed by rememberUpdatedState(isListed)
    LaunchedEffect(preview) {
        snapshotFlow { preview.playingUri?.let { uri -> !currentIsListed(uri) } ?: false }
            .collect { isGone -> if (isGone) preview.stop() }
    }
}

/** Whether a row for the file at [uri] is among [sections]. */
internal fun listsFile(sections: List<ResultSection>, uri: String): Boolean =
    sections.any { section -> section.results.any { result -> result is FileResult && result.file.contentUri == uri } }
