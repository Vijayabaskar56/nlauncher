package com.vijayabaskar.nlauncher.ui.home

import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.notifications.MediaCommand
import com.vijayabaskar.nlauncher.notifications.MediaControls
import com.vijayabaskar.nlauncher.notifications.NotificationState
import com.vijayabaskar.nlauncher.notifications.NowPlaying
import com.vijayabaskar.nlauncher.theme.HomeMetrics
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.MinTouchTarget
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled
import com.vijayabaskar.nlauncher.ui.components.v2PressScale

const val HOME_MEDIA_KEY = "home:media"

private val CardVerticalMargin = HomeMetrics.labelGap
private val CardVerticalPadding = HomeMetrics.gap

/** The controls bring their own 48dp targets, so the card's end needs only a little room. */
private val CardEndPadding = HomeMetrics.labelGap
private val ArtworkSize = HomeMetrics.baseIcon
private val ControlTargetSize = MinTouchTarget
private val ControlGlyphSize = V2Spacing.appIcon
private val NoteGlyphSize = V2Spacing.appIcon

/**
 * The card for what is playing. The session is read here, inside the card, so a track change
 * redraws only the row and never the page that reserves space for it.
 */
@Composable
internal fun NowPlayingCard() {
    val nowPlaying by NotificationState.nowPlaying.collectAsStateWithLifecycle()
    val playing = nowPlaying ?: return
    val context = LocalContext.current
    val appLabel = remember(playing.packageName) { appLabel(context.packageManager, playing.packageName) }
    val artwork = remember(playing.artwork) { playing.artwork?.asImageBitmap() }

    MediaCard(
        title = playing.title,
        subtitle = playing.artist ?: appLabel,
        artwork = artwork,
        isPlaying = playing.isPlaying,
        controls = playing.controls,
        openLabel = appLabel?.let { label -> stringResource(R.string.launcher_open_app, label) }
            ?: stringResource(R.string.media_open_player),
        onOpen = { openPlayer(context, playing) },
        onCommand = NotificationState::sendMediaCommand,
    )
}

/** Artwork, title and subtitle, then the controls the session supports. A tap elsewhere opens the player. */
@Composable
internal fun MediaCard(
    title: String,
    subtitle: String?,
    artwork: ImageBitmap?,
    isPlaying: Boolean,
    controls: MediaControls,
    openLabel: String,
    onOpen: () -> Unit,
    onCommand: (MediaCommand) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LauncherTheme.colors
    val metrics = LauncherTheme.metrics
    val disabled = rememberAnimationsDisabled()
    val content = MediaCardContent(title = title, subtitle = subtitle, artwork = artwork)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = CardVerticalMargin)
            .clip(LauncherTheme.shapes.panel)
            .background(colors.tile)
            .clickable(role = Role.Button, onClickLabel = openLabel, onClick = onOpen)
            .padding(start = metrics.rowHorizontalPadding, end = CardEndPadding)
            .padding(vertical = CardVerticalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedContent(
            targetState = content,
            modifier = Modifier.weight(1f),
            transitionSpec = {
                if (disabled) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    ((fadeIn(tween(180, easing = V2Motion.EaseOut)) +
                        scaleIn(initialScale = 0.98f, animationSpec = tween(180, easing = V2Motion.EaseOut))) togetherWith
                        fadeOut(tween(120, easing = V2Motion.EaseOut)))
                        .using(SizeTransform(clip = false))
                }
            },
            label = "mediaTrack",
        ) { shown ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Artwork(shown.artwork)
                Spacer(modifier = Modifier.width(metrics.rowIconGap))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = shown.title,
                        style = LauncherTheme.typography.title,
                        color = colors.text,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (shown.subtitle != null) {
                        Text(
                            text = shown.subtitle,
                            style = LauncherTheme.typography.subtitle,
                            color = colors.text2,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        if (controls.previous) {
            ControlButton(MediaGlyphs.Previous, stringResource(R.string.media_previous)) { onCommand(MediaCommand.Previous) }
        }
        if (controls.playPause) {
            val glyph = if (isPlaying) MediaGlyphs.Pause else MediaGlyphs.Play
            val label = stringResource(if (isPlaying) R.string.media_pause else R.string.media_play)
            ControlButton(glyph, label) { onCommand(MediaCommand.PlayPause) }
        }
        if (controls.next) {
            ControlButton(MediaGlyphs.Next, stringResource(R.string.media_next)) { onCommand(MediaCommand.Next) }
        }
    }
}

private data class MediaCardContent(
    val title: String,
    val subtitle: String?,
    val artwork: ImageBitmap?,
)

@Composable
private fun Artwork(artwork: ImageBitmap?) {
    val modifier = Modifier.size(ArtworkSize).clip(LauncherTheme.shapes.row)
    if (artwork != null) {
        Image(bitmap = artwork, contentDescription = null, contentScale = ContentScale.Crop, modifier = modifier)
        return
    }
    Box(modifier = modifier.background(LauncherTheme.colors.tile2), contentAlignment = Alignment.Center) {
        Icon(
            imageVector = MediaGlyphs.Note,
            contentDescription = null,
            tint = LauncherTheme.colors.text2,
            modifier = Modifier.size(NoteGlyphSize),
        )
    }
}

@Composable
private fun ControlButton(glyph: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(ControlTargetSize)
            .v2PressScale()
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = glyph,
            contentDescription = label,
            tint = LauncherTheme.colors.text,
            modifier = Modifier.size(ControlGlyphSize),
        )
    }
}

internal fun appLabel(packageManager: PackageManager, packageName: String): String? = try {
    packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString()
} catch (_: PackageManager.NameNotFoundException) {
    null
}

/** Opens the session's own player screen, or the app when the session names none or it is gone. */
internal fun openPlayer(context: Context, playing: NowPlaying) {
    val sessionActivity = playing.sessionActivity
    if (sessionActivity != null && sendFromForeground(sessionActivity)) return
    val launch = context.packageManager.getLaunchIntentForPackage(playing.packageName) ?: return
    try {
        context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        // The app went away between the session ending and the tap.
    }
}

/**
 * Sends [intent] with the launcher's own right to start activities. Since Android 14 a sender
 * targeting 34 or higher must opt in, or the player's screen is blocked as a background start.
 * ALLOWED is deprecated for ALLOW_IF_VISIBLE from Android 16, but is the only mode before it.
 */
@Suppress("DEPRECATION")
private fun sendFromForeground(intent: PendingIntent): Boolean {
    val startMode = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA -> ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_IF_VISIBLE
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
        else -> null
    }
    return try {
        if (startMode == null) {
            intent.send()
        } else {
            intent.send(ActivityOptions.makeBasic().setPendingIntentBackgroundActivityStartMode(startMode).toBundle())
        }
        true
    } catch (_: PendingIntent.CanceledException) {
        false
    }
}
