package com.vijayabaskar.nlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.files.formatPlayTime
import com.vijayabaskar.nlauncher.search.FileItem
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.v2NamedButton
import com.vijayabaskar.nlauncher.ui.components.v2PressScale
import com.vijayabaskar.nlauncher.ui.home.MediaGlyphs

// The parts a sound's row adds: its button, its running time and the line along its bottom. Each
// reads the player for itself, so a playing row does not recompose as the sound moves on.

/** Whether [file] is the sound playing now. Changes only when a sound starts or stops. */
internal fun AudioPreview.isPlaying(file: FileItem): Boolean = playingUri == file.contentUri

/**
 * Plays [file], listed as [name], in its row, or stops it. A round plate in a 48 dp target; filled, with a
 * pause glyph, while it plays. [onLitRow] sets it off from the lit row's own plate.
 */
@Composable
internal fun AudioPlayButton(
    file: FileItem,
    preview: AudioPreview,
    modifier: Modifier = Modifier,
    onLitRow: Boolean = false,
    name: String = file.name,
) {
    val colors = LauncherTheme.colors
    val isPlaying = preview.isPlaying(file)
    val plate = when {
        isPlaying -> colors.inverse
        onLitRow -> colors.tile3
        else -> colors.tile2
    }
    Box(
        modifier = modifier
            .size(V2Spacing.touchTarget)
            .v2PressScale()
            .v2NamedButton(
                label = stringResource(if (isPlaying) R.string.audio_pause else R.string.audio_play, name),
                onClickAction = { preview.toggle(file.contentUri) },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(V2Spacing.leadingPlate).background(plate, LauncherTheme.shapes.pill), contentAlignment = Alignment.Center) {
            V2Icon(
                if (isPlaying) MediaGlyphs.Pause else V2Glyphs.Play,
                PlayGlyphSize,
                if (isPlaying) colors.onInverse else colors.text,
            )
        }
    }
}

private val PlayGlyphSize = 18.dp

/** "1:12 / 3:04", in place of a playing row's date and size, on a line exactly as tall as theirs. */
@Composable
internal fun AudioProgress(file: FileItem, preview: AudioPreview, modifier: Modifier = Modifier) {
    val typography = LauncherTheme.typography
    val locale = LocalConfiguration.current.locales[0]
    // The player reports several times a second; this text changes, and recomposes, once a second.
    val position by remember(preview, locale) { derivedStateOf { formatPlayTime(preview.positionMs, locale) } }
    val length = preview.lengthOf(file)
    // Measured, since the two fonts trim the same line height differently, by a pixel or more at some text sizes.
    val measurer = rememberTextMeasurer()
    val replacedHeight = remember(measurer, typography.subtitle) { measurer.measure("0", typography.subtitle).size.height }
    Text(
        text = if (length > 0) stringResource(R.string.audio_progress, position, formatPlayTime(length, locale)) else position,
        style = typography.data,
        color = LauncherTheme.colors.text2,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .height(with(LocalDensity.current) { replacedHeight.toDp() })
            .wrapContentHeight(unbounded = true),
    )
}

/** Along the row's bottom edge, how far [file] has played; nothing while it does not. Read only as it draws. */
@Composable
internal fun Modifier.audioProgressLine(file: FileItem, preview: AudioPreview): Modifier {
    val ink = LauncherTheme.colors.text
    return drawWithContent {
        drawContent()
        val length = preview.lengthOf(file)
        if (!preview.isPlaying(file) || length <= 0) return@drawWithContent
        val played = size.width * (preview.positionMs.toFloat() / length).coerceIn(0f, 1f)
        val height = ProgressLineHeight.toPx()
        val left = if (layoutDirection == LayoutDirection.Ltr) 0f else size.width - played
        drawRect(ink, topLeft = Offset(left, size.height - height), size = Size(played, height))
    }
}

private val ProgressLineHeight = 2.dp

/** The player's length once it knows it, until then the one the phone's index names; 0 when neither does. */
private fun AudioPreview.lengthOf(file: FileItem): Long = durationMs.takeIf { ms -> ms > 0 } ?: file.durationMs ?: 0L
