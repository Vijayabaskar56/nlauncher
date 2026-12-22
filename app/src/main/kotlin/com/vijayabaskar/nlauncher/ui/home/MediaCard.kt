package com.vijayabaskar.nlauncher.ui.home

import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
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
import com.vijayabaskar.nlauncher.theme.glass
import com.vijayabaskar.nlauncher.ui.home.builtin.CompactWidgetPlatePadding
import com.vijayabaskar.nlauncher.ui.home.builtin.SkipOverhangRow
import com.vijayabaskar.nlauncher.ui.home.builtin.TrackArtwork
import com.vijayabaskar.nlauncher.ui.home.builtin.TrackControls
import com.vijayabaskar.nlauncher.ui.home.builtin.WidgetGap
import com.vijayabaskar.nlauncher.ui.home.builtin.WidgetStateFade
import com.vijayabaskar.nlauncher.ui.home.builtin.WidgetText
import com.vijayabaskar.nlauncher.ui.home.builtin.widgetOverhang

const val HOME_MEDIA_KEY = "home:media"

private val CardVerticalMargin = HomeMetrics.labelGap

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

/**
 * Artwork, title and subtitle, then the controls the session supports. A tap elsewhere opens the
 * player. It is built from the Music widget's parts, since both can sit on one page.
 */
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
    val shape = LauncherTheme.shapes.widget

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = CardVerticalMargin)
            .clip(shape)
            .glass(shape)
            .clickable(role = Role.Button, onClickLabel = openLabel, onClick = onOpen)
            .padding(CompactWidgetPlatePadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WidgetStateFade(
            state = MediaCardContent(title = title, subtitle = subtitle, artwork = artwork),
            // Not the artwork: each report from the player brings the same picture as a new bitmap,
            // so the card would fade again on every pause and seek.
            kind = { content -> content.title to content.subtitle },
            modifier = Modifier.weight(1f),
            initialScale = V2Motion.contentFadeScale,
        ) { shown ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                TrackArtwork(shown.artwork, size = HomeMetrics.baseIcon)
                Spacer(modifier = Modifier.width(WidgetGap))
                WidgetText(shown.title, shown.subtitle, titleLines = 2, modifier = Modifier.weight(1f))
            }
        }
        Spacer(modifier = Modifier.width(V2Spacing.suggestedGap))
        TrackControls(
            controls = controls,
            isPlaying = isPlaying,
            onCommand = onCommand,
            modifier = if (controls.next) Modifier.widgetOverhang(end = SkipOverhangRow) else Modifier,
        )
    }
}

private data class MediaCardContent(
    val title: String,
    val subtitle: String?,
    val artwork: ImageBitmap?,
)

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
