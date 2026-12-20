package com.vijayabaskar.nlauncher.ui.home.builtin

import android.os.SystemClock
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.notifications.MediaCommand
import com.vijayabaskar.nlauncher.notifications.MediaControls
import com.vijayabaskar.nlauncher.notifications.NotificationState
import com.vijayabaskar.nlauncher.notifications.hasNotificationAccess
import com.vijayabaskar.nlauncher.notifications.openNotificationAccessSettings
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.ui.MinTouchTarget
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.v2PressScale
import com.vijayabaskar.nlauncher.ui.home.MediaGlyphs
import com.vijayabaskar.nlauncher.ui.home.appLabel
import com.vijayabaskar.nlauncher.ui.home.openPlayer
import kotlinx.coroutines.delay

private const val PROGRESS_TICK_MS = 1_000L

/** The track as the widget draws it. */
@Immutable
internal data class MusicTrack(
    val title: String,
    val subtitle: String?,
    /** The player's name, written over the title. */
    val source: String?,
    val artwork: ImageBitmap?,
    val isPlaying: Boolean,
    val controls: MediaControls,
    /** 0 to 1, read only where the line is drawn, so its tick redraws and never recomposes; null without a length. */
    val progress: (() -> Float)?,
)

/** The three things the Music widget can show. */
internal sealed interface MusicWidgetState {
    data object NoAccess : MusicWidgetState
    data object Idle : MusicWidgetState
    data class Playing(val track: MusicTrack) : MusicWidgetState
}

/**
 * What is playing, read from the media session the media card follows. Needs notification
 * access, which only the user can give in system settings: without it the widget says so and
 * opens that page. It looks again each time Home resumes.
 */
@Composable
internal fun MusicWidget(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var hasAccess by remember { mutableStateOf(hasNotificationAccess(context)) }
    LifecycleResumeEffect(context) {
        hasAccess = hasNotificationAccess(context)
        onPauseOrDispose {}
    }
    val nowPlaying by NotificationState.nowPlaying.collectAsStateWithLifecycle()
    val playing = nowPlaying
    val nowMs = remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    // The session reports only on a change, so the line moves on a clock while the track plays
    // and Home is in front; behind another app the clock stops.
    LaunchedEffect(playing?.isPlaying, playing?.progress, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            nowMs.longValue = SystemClock.elapsedRealtime()
            while (playing?.isPlaying == true && playing.progress != null) {
                delay(PROGRESS_TICK_MS)
                nowMs.longValue = SystemClock.elapsedRealtime()
            }
        }
    }
    val state = when {
        !hasAccess -> MusicWidgetState.NoAccess
        playing == null -> MusicWidgetState.Idle
        else -> {
            val source = remember(playing.packageName) { appLabel(context.packageManager, playing.packageName) }
            val artwork = remember(playing.artwork) { playing.artwork?.asImageBitmap() }
            MusicWidgetState.Playing(
                MusicTrack(
                    title = playing.title,
                    subtitle = playing.artist,
                    source = source,
                    artwork = artwork,
                    isPlaying = playing.isPlaying,
                    controls = playing.controls,
                    progress = remember(playing) {
                        playing.progress?.let { progress -> { progress.fractionAt(nowMs.longValue, playing.isPlaying) ?: 0f } }
                    },
                ),
            )
        }
    }
    MusicWidgetContent(
        state = state,
        onAllow = { openNotificationAccessSettings(context) },
        onOpen = { playing?.let { current -> openPlayer(context, current) } },
        onCommand = NotificationState::sendMediaCommand,
        modifier = modifier,
    )
}

@Composable
internal fun MusicWidgetContent(
    state: MusicWidgetState,
    onAllow: () -> Unit,
    onOpen: () -> Unit,
    onCommand: (MediaCommand) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (state) {
        MusicWidgetState.NoAccess -> WidgetMessage(
            glyph = V2Glyphs.Music,
            title = stringResource(R.string.builtin_music_access),
            hint = stringResource(R.string.builtin_music_access_hint),
            actionLabel = stringResource(R.string.builtin_widget_allow),
            onAction = onAllow,
            narrowTitle = stringResource(R.string.builtin_widget_music),
            modifier = modifier,
        )
        MusicWidgetState.Idle -> WidgetMessage(
            glyph = V2Glyphs.Music,
            title = stringResource(R.string.builtin_music_nothing),
            hint = stringResource(R.string.builtin_music_nothing_hint),
            modifier = modifier,
        )
        is MusicWidgetState.Playing -> NowPlayingWidget(state.track, onOpen, onCommand, modifier)
    }
}

@Composable
private fun NowPlayingWidget(track: MusicTrack, onOpen: () -> Unit, onCommand: (MediaCommand) -> Unit, modifier: Modifier) {
    val openLabel = track.source?.let { name -> stringResource(R.string.launcher_open_app, name) }
        ?: stringResource(R.string.media_open_player)
    BoxWithConstraints(modifier = modifier) {
        val width = maxWidth
        val height = maxHeight
        val compact = height < CompactHeight
        val padding = if (compact) CompactWidgetPlatePadding else WidgetPlatePadding
        BuiltinPlate(
            modifier = Modifier.clickable(role = Role.Button, onClickLabel = openLabel, onClick = onOpen),
            padding = PaddingValues(padding),
        ) {
            if (compact) {
                CompactPlayer(
                    track,
                    showArtwork = width >= 220.dp,
                    allControls = width >= 300.dp,
                    showControls = width >= TinyWidth,
                    onCommand = onCommand,
                )
            } else {
                TallPlayer(track, artworkMax = (height - padding * 2 - ControlRowHeight - 12.dp).coerceIn(48.dp, 120.dp), onCommand = onCommand)
            }
        }
    }
}

private val ControlRowHeight = MinTouchTarget
private val PlayButtonSize = 44.dp

@Composable
private fun CompactPlayer(
    track: MusicTrack,
    showArtwork: Boolean,
    allControls: Boolean,
    showControls: Boolean,
    onCommand: (MediaCommand) -> Unit,
) {
    Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        if (showArtwork) {
            Artwork(track.artwork, size = 48.dp)
            Spacer(Modifier.width(12.dp))
        }
        TrackText(track, titleLines = 1, modifier = Modifier.weight(1f))
        // The tiniest span keeps the words; a tap still opens the player.
        if (showControls) {
            Spacer(Modifier.width(4.dp))
            Controls(track, onCommand, showSkips = allControls)
        }
    }
}

@Composable
private fun TallPlayer(track: MusicTrack, artworkMax: Dp, onCommand: (MediaCommand) -> Unit) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(modifier = Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Artwork(track.artwork, size = artworkMax)
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                if (track.source != null) {
                    Text(
                        text = track.source.uppercase(),
                        style = dotLabelStyle(),
                        color = LauncherTheme.colors.text2,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(6.dp))
                }
                TrackText(track, titleLines = 2, modifier = Modifier.fillMaxWidth())
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth().height(ControlRowHeight), verticalAlignment = Alignment.CenterVertically) {
            val progress = track.progress
            if (progress != null) {
                DotProgress(progress, Modifier.weight(1f))
                Spacer(Modifier.width(12.dp))
            } else {
                Spacer(Modifier.weight(1f))
            }
            Controls(track, onCommand, showSkips = true)
        }
    }
}

@Composable
private fun TrackText(track: MusicTrack, titleLines: Int, modifier: Modifier) {
    val colors = LauncherTheme.colors
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = track.title,
            style = LauncherTheme.typography.titleStrong,
            color = colors.text,
            maxLines = titleLines,
            overflow = TextOverflow.Ellipsis,
        )
        val subtitle = track.subtitle ?: track.source
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = LauncherTheme.typography.subtitle,
                color = colors.text2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun Artwork(artwork: ImageBitmap?, size: Dp) {
    val modifier = Modifier.size(size).clip(LauncherTheme.shapes.row)
    if (artwork != null) {
        Image(bitmap = artwork, contentDescription = null, contentScale = ContentScale.Crop, modifier = modifier)
    } else {
        DotDisc(modifier)
    }
}

@Composable
private fun Controls(track: MusicTrack, onCommand: (MediaCommand) -> Unit, showSkips: Boolean) {
    val controls = track.controls
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (showSkips && controls.previous) {
            ControlButton(MediaGlyphs.Previous, stringResource(R.string.media_previous)) { onCommand(MediaCommand.Previous) }
        }
        if (controls.playPause) {
            PlayButton(track.isPlaying) { onCommand(MediaCommand.PlayPause) }
        }
        if (showSkips && controls.next) {
            ControlButton(MediaGlyphs.Next, stringResource(R.string.media_next)) { onCommand(MediaCommand.Next) }
        }
    }
}

@Composable
private fun ControlButton(glyph: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(MinTouchTarget)
            .v2PressScale()
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(imageVector = glyph, contentDescription = null, tint = LauncherTheme.colors.text, modifier = Modifier.size(20.dp))
    }
}

/** The one filled control, in the inverse ink, so it reads first. */
@Composable
private fun PlayButton(isPlaying: Boolean, onClick: () -> Unit) {
    val colors = LauncherTheme.colors
    val label = stringResource(if (isPlaying) R.string.media_pause else R.string.media_play)
    Box(
        modifier = Modifier
            .size(MinTouchTarget)
            .v2PressScale()
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier.size(PlayButtonSize).clip(CircleShape).background(colors.inverse),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (isPlaying) MediaGlyphs.Pause else MediaGlyphs.Play,
                contentDescription = null,
                tint = colors.onInverse,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
