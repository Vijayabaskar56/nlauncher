package com.vijayabaskar.nlauncher.ui.home.builtin

import android.content.Context
import android.os.SystemClock
import android.text.format.DateUtils
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.computedStateOf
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.homegrid.BuiltinWidgetFaces
import com.vijayabaskar.nlauncher.notifications.MediaCommand
import com.vijayabaskar.nlauncher.notifications.MediaControls
import com.vijayabaskar.nlauncher.notifications.MediaProgress
import com.vijayabaskar.nlauncher.notifications.NotificationState
import com.vijayabaskar.nlauncher.notifications.hasNotificationAccess
import com.vijayabaskar.nlauncher.notifications.openNotificationAccessSettings
import com.vijayabaskar.nlauncher.settings.BuiltinWidgetKind
import com.vijayabaskar.nlauncher.settings.WidgetFace
import com.vijayabaskar.nlauncher.settings.WidgetShape
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.MinTouchTarget
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2IconButton
import com.vijayabaskar.nlauncher.ui.components.V2IconPlate
import com.vijayabaskar.nlauncher.ui.home.MediaGlyphs
import com.vijayabaskar.nlauncher.ui.home.appLabel
import com.vijayabaskar.nlauncher.ui.home.openPlayer
import kotlinx.coroutines.delay

private const val PROGRESS_TICK_MS = 1_000L

/** The spoken position moves in steps of this, since TalkBack reads out every change while the widget is focused. */
private const val SPOKEN_STEP_MS = 15_000L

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
    /** The position for a screen reader, "1:15 of 3:45". */
    val spokenProgress: (() -> String)? = null,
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
internal fun MusicWidget(
    modifier: Modifier = Modifier,
    shape: WidgetShape = WidgetShape.Auto,
    face: WidgetFace = WidgetFace.MusicPlayer,
    onCycleFace: (() -> Unit)? = null,
) {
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
                    spokenProgress = remember(playing, context) {
                        playing.progress?.let { progress ->
                            val step = computedStateOf { progress.positionAt(nowMs.longValue, playing.isPlaying) / SPOKEN_STEP_MS }
                            val spoken = { spokenProgress(context, progress, step.value * SPOKEN_STEP_MS) }
                            spoken
                        }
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
        shape = shape,
        face = face,
        onCycleFace = onCycleFace,
    )
}

private fun spokenProgress(context: Context, progress: MediaProgress, positionMs: Long): String = context.getString(
    R.string.builtin_music_progress_spoken,
    DateUtils.formatElapsedTime(positionMs / DateUtils.SECOND_IN_MILLIS),
    DateUtils.formatElapsedTime(progress.durationMs / DateUtils.SECOND_IN_MILLIS),
)

@Composable
internal fun MusicWidgetContent(
    state: MusicWidgetState,
    onAllow: () -> Unit,
    onOpen: () -> Unit,
    onCommand: (MediaCommand) -> Unit,
    modifier: Modifier = Modifier,
    shape: WidgetShape = WidgetShape.Auto,
    face: WidgetFace = WidgetFace.MusicPlayer,
    onCycleFace: (() -> Unit)? = null,
) {
    val plateShape = if (shape == WidgetShape.Auto) WidgetShape.RoundedSquare else shape
    val shownFace = BuiltinWidgetFaces.effective(BuiltinWidgetKind.Music, face) ?: WidgetFace.MusicPlayer
    BuiltinPlate(modifier = modifier, shape = plateShape, padding = PaddingValues(0.dp), insetContent = false) {
        val idleTap = if (state is MusicWidgetState.Playing) Modifier else Modifier.cyclesWidgetFace(onCycleFace)
        Box(modifier = Modifier.fillMaxSize().then(idleTap)) {
            when (state) {
                is MusicWidgetState.Playing -> WidgetFaceMorph(face = shownFace, modifier = Modifier.fillMaxSize()) { shown ->
                    val tapLabel = if (onCycleFace != null) {
                        stringResource(R.string.builtin_widget_next_face)
                    } else {
                        state.track.source?.let { name -> stringResource(R.string.launcher_open_app, name) }
                            ?: stringResource(R.string.media_open_player)
                    }
                    when (shown) {
                        WidgetFace.MusicArtwork -> AlbumArtFace(state.track, onCycleFace ?: onOpen, tapLabel)
                        else -> WidgetShapeContent(plateShape) {
                            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                                NowPlayingWidget(
                                    track = state.track,
                                    width = maxWidth,
                                    height = maxHeight,
                                    onClick = onCycleFace ?: onOpen,
                                    onClickLabel = tapLabel,
                                    onCommand = onCommand,
                                    circle = plateShape == WidgetShape.Circle,
                                )
                            }
                        }
                    }
                }
                MusicWidgetState.NoAccess -> WidgetShapeContent(plateShape) {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        WidgetMessageBody(
                            width = maxWidth,
                            height = maxHeight,
                            glyph = V2Glyphs.Music,
                            title = stringResource(R.string.builtin_music_access),
                            hint = stringResource(R.string.builtin_music_access_hint),
                            actionLabel = stringResource(R.string.builtin_widget_allow),
                            onAction = onAllow,
                            narrowTitle = stringResource(R.string.builtin_widget_music),
                        )
                    }
                }
                MusicWidgetState.Idle -> WidgetShapeContent(plateShape) {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        WidgetMessageBody(
                            width = maxWidth,
                            height = maxHeight,
                            glyph = V2Glyphs.Music,
                            title = stringResource(R.string.builtin_music_nothing),
                            hint = stringResource(R.string.builtin_music_nothing_hint),
                        )
                    }
                }
            }
        }
    }
}

/** The whole plate is the track's art, edge to edge, clipped by the plate's shape. */
@Composable
private fun AlbumArtFace(track: MusicTrack, onClick: () -> Unit, onClickLabel: String) {
    val modifier = Modifier
        .fillMaxSize()
        .clickable(role = Role.Button, onClickLabel = onClickLabel, onClick = onClick)
    if (track.artwork == null) {
        DotDisc(modifier)
    } else {
        Image(bitmap = track.artwork, contentDescription = null, contentScale = ContentScale.Crop, modifier = modifier)
    }
}

@Composable
private fun NowPlayingWidget(
    track: MusicTrack,
    width: Dp,
    height: Dp,
    onClick: () -> Unit,
    onClickLabel: String,
    onCommand: (MediaCommand) -> Unit,
    circle: Boolean = false,
) {
    val circleCompact = circle && height < CircleFullPlayerHeight
    val compact = height < CompactHeight && !circle
    val padding = when {
        compact -> CompactWidgetPlatePadding
        circleCompact -> CirclePlayerPadding
        else -> WidgetPlatePadding
    }
    // The tap sits inside the plate: outside it, the press fill was square and lay under the glass.
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(role = Role.Button, onClickLabel = onClickLabel, onClick = onClick)
            .padding(padding),
    ) {
        when {
            circleCompact -> CirclePlayer(track, onCommand)
            compact -> CompactPlayer(
                track = track,
                showArtwork = width >= NarrowWidth,
                allControls = width >= AllControlsRowWidth,
                showControls = width >= TinyWidth,
                onCommand = onCommand,
            )
            width < NarrowWidth -> StackedPlayer(track, innerWidth = width - padding * 2, innerHeight = height - padding * 2, onCommand = onCommand)
            else -> TallPlayer(
                track = track,
                artworkSize = (height - padding * 2 - MinTouchTarget - WidgetGap).coerceIn(RowArtworkSize, MaxArtworkSize),
                onCommand = onCommand,
            )
        }
    }
}

/** A small circle has room for the words and play only, so it never clips inside its inset square. */
@Composable
private fun CirclePlayer(track: MusicTrack, onCommand: (MediaCommand) -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        WidgetText(track.title, track.subtitle ?: track.source, titleLines = 1, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(CirclePlayerGap))
        TrackControls(
            controls = track.controls,
            isPlaying = track.isPlaying,
            onCommand = onCommand,
            showSkips = false,
        )
    }
}

private val CirclePlayerPadding = 10.dp
private val CirclePlayerGap = 4.dp
private val CircleFullPlayerHeight = 150.dp

private val PlayButtonSize = V2Spacing.actionButtonHeight
private val RowArtworkSize = 48.dp
private val MaxArtworkSize = 120.dp

/** From this width one row holds the artwork, a readable title and all three controls. */
private val AllControlsRowWidth = 300.dp

/** The smallest artwork a stacked widget shows; with less room left the words have it all. */
private val MinStackedArtwork = 64.dp

/** One row high: artwork, words, controls, each giving way as the width runs out. */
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
            TrackArtwork(track.artwork, size = RowArtworkSize)
            Spacer(Modifier.width(WidgetGap))
        }
        WidgetText(track.title, track.subtitle ?: track.source, titleLines = 1, modifier = Modifier.weight(1f))
        // The tiniest span keeps the words; a tap still opens the player.
        if (showControls) {
            Spacer(Modifier.width(V2Spacing.suggestedGap))
            TrackControls(
                controls = track.controls,
                isPlaying = track.isPlaying,
                onCommand = onCommand,
                showSkips = allControls,
                modifier = if (allControls && track.controls.next) Modifier.widgetOverhang(end = SkipOverhangRow) else Modifier,
            )
        }
    }
}

/** Tall and wide: artwork beside the words, then the line and the controls under both. */
@Composable
private fun TallPlayer(track: MusicTrack, artworkSize: Dp, onCommand: (MediaCommand) -> Unit) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(modifier = Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.Top) {
            TrackArtwork(track.artwork, size = artworkSize)
            Spacer(Modifier.width(WidgetGap))
            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                if (track.source != null) {
                    Text(
                        text = track.source.uppercase(),
                        style = dotLabelStyle(),
                        color = LauncherTheme.colors.text2,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(SourceGap))
                }
                WidgetText(track.title, track.subtitle ?: track.source, titleLines = 2, modifier = Modifier.fillMaxWidth())
            }
        }
        Spacer(Modifier.height(WidgetGap))
        Row(modifier = Modifier.fillMaxWidth().height(MinTouchTarget), verticalAlignment = Alignment.CenterVertically) {
            val progress = track.progress
            if (progress != null) {
                DotProgress(progress, Modifier.weight(1f), spoken = track.spokenProgress)
                Spacer(Modifier.width(WidgetGap))
            } else {
                Spacer(Modifier.weight(1f))
            }
            TrackControls(
                controls = track.controls,
                isPlaying = track.isPlaying,
                onCommand = onCommand,
                modifier = if (track.controls.next) Modifier.widgetOverhang(end = SkipOverhangTall) else Modifier,
            )
        }
    }
}

/**
 * Tall and narrow: artwork, words and controls one under the other. The artwork takes the height the
 * rest leaves, up to the full width, and a line follows the words once it can grow no more.
 */
@Composable
private fun StackedPlayer(track: MusicTrack, innerWidth: Dp, innerHeight: Dp, onCommand: (MediaCommand) -> Unit) {
    val typography = LauncherTheme.typography
    val wordsHeight = with(LocalDensity.current) { typography.titleStrong.lineHeight.toDp() + typography.subtitle.lineHeight.toDp() } + WidgetTextGap
    val room = innerHeight - wordsHeight - MinTouchTarget - V2Spacing.stackGap - WidgetGap
    val artworkSize = minOf(room, innerWidth).takeIf { size -> size >= MinStackedArtwork }
    val progress = track.progress?.takeIf { room - (artworkSize ?: 0.dp) >= ProgressPitch + WidgetGap }
    // The three targets may reach into the padding on both sides, where their glyphs do not go.
    val allControls = innerWidth + SkipOverhangTall * 2 >= MinTouchTarget * 3
    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (artworkSize != null) {
                TrackArtwork(track.artwork, size = artworkSize)
                Spacer(Modifier.height(V2Spacing.stackGap))
            }
            WidgetText(track.title, track.subtitle ?: track.source, titleLines = 1, modifier = Modifier.fillMaxWidth())
        }
        if (progress != null) DotProgress(progress, Modifier.fillMaxWidth(), spoken = track.spokenProgress)
        Spacer(Modifier.height(WidgetGap))
        TrackControls(
            controls = track.controls,
            isPlaying = track.isPlaying,
            onCommand = onCommand,
            showSkips = allControls,
            modifier = Modifier.fillMaxWidth().wrapContentWidth(Alignment.CenterHorizontally, unbounded = true),
        )
    }
}

private val SourceGap = 6.dp

/** How far Next's 48 dp target reaches into the plate's padding, so its glyph sits as far in as the artwork. */
private val SkipOverhangTall = 12.dp
internal val SkipOverhangRow = 8.dp

/** The track's picture, or the dot disc without one. */
@Composable
internal fun TrackArtwork(artwork: ImageBitmap?, size: Dp, modifier: Modifier = Modifier) {
    val framed = modifier.size(size).clip(LauncherTheme.shapes.row)
    if (artwork == null) {
        DotDisc(framed)
    } else {
        Image(bitmap = artwork, contentDescription = null, contentScale = ContentScale.Crop, modifier = framed)
    }
}

/** The controls the session supports: play or pause filled, so it reads first, with the skips beside it. */
@Composable
internal fun TrackControls(
    controls: MediaControls,
    isPlaying: Boolean,
    onCommand: (MediaCommand) -> Unit,
    modifier: Modifier = Modifier,
    showSkips: Boolean = true,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        if (showSkips && controls.previous) {
            V2IconButton(MediaGlyphs.Previous, stringResource(R.string.media_previous), onClick = { onCommand(MediaCommand.Previous) })
        }
        if (controls.playPause) {
            V2IconButton(
                glyph = if (isPlaying) MediaGlyphs.Pause else MediaGlyphs.Play,
                label = stringResource(if (isPlaying) R.string.media_pause else R.string.media_play),
                onClick = { onCommand(MediaCommand.PlayPause) },
                plate = V2IconPlate.Inverse,
                plateSize = PlayButtonSize,
            )
        }
        if (showSkips && controls.next) {
            V2IconButton(MediaGlyphs.Next, stringResource(R.string.media_next), onClick = { onCommand(MediaCommand.Next) })
        }
    }
}
