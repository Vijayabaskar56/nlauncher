package com.vijayabaskar.nlauncher.ui.home.builtin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.notes.NotesWidgetPad
import com.vijayabaskar.nlauncher.settings.WidgetShape
import com.vijayabaskar.nlauncher.theme.LauncherFonts
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs

/**
 * The pad of notes, on Home: the open note is written where it lies, a sideways drag or its corner turns the
 * page, and a pull on the strip tears it off. The pad and its gestures are Notes' own ([NotesWidgetPad]); the
 * notes are the launcher's, so a change shows as it is made.
 */
@Composable
internal fun NotesWidget(modifier: Modifier = Modifier, shape: WidgetShape = WidgetShape.Auto) {
    val source = LocalBuiltinWidgets.current?.notes ?: return NotesWidgetPicture(modifier, shape)
    val self = remember { Any() }
    LaunchedEffect(source, source.shownBy) { if (source.shownBy == null) source.shownBy = self }
    DisposableEffect(source) {
        onDispose {
            if (source.shownBy !== self) return@onDispose
            source.shownBy = null
            source.stopWriting = null
        }
    }
    when (source.shownBy) {
        self -> NotesShaped(shape, modifier) { inner ->
            NotesWidgetPad(source.viewModel, onOpenNotes = source.onOpen, onWriting = { stop -> source.stopWriting = stop }, modifier = inner)
        }
        // Until the pad is this widget's to show.
        null -> Unit
        else -> WidgetMessage(
            V2Glyphs.Note,
            title = stringResource(R.string.builtin_notes_second),
            hint = stringResource(R.string.builtin_notes_second_hint),
            modifier = modifier,
            shape = shape,
        )
    }
}

/** A note pad fills its rounded square itself; a circle or pill keeps the pad inside a plate of its shape. */
@Composable
private fun NotesShaped(shape: WidgetShape, modifier: Modifier, content: @Composable (Modifier) -> Unit) {
    if (shape == WidgetShape.Auto || shape == WidgetShape.RoundedSquare) {
        content(modifier.fillMaxSize())
        return
    }
    BuiltinPlate(modifier = modifier, shape = shape, padding = PaddingValues(0.dp)) {
        content(Modifier.fillMaxSize())
    }
}

/**
 * A picture of the pad with invented words, for the picker and for previews, where there are no notes to show.
 * It follows the pad's look only as far as a picture needs.
 */
@Composable
internal fun NotesWidgetPicture(modifier: Modifier = Modifier, shape: WidgetShape = WidgetShape.Auto) {
    NotesShaped(shape, modifier) { inner ->
        val colors = LauncherTheme.colors
        BoxWithConstraints(inner.fillMaxSize()) {
            val compact = maxHeight < CompactHeight
            val corner = RoundedCornerShape(PictureCorner)
            val strip = if (compact) CompactPictureStrip else PictureStrip
            val horizontal = if (compact) 12.dp else WidgetPlatePadding
            val vertical = if (compact) 8.dp else CompactWidgetPlatePadding
            Column(Modifier.fillMaxSize().clip(corner).background(colors.tile)) {
                Box(
                    Modifier.fillMaxWidth().height(strip).background(colors.tile2).drawBehind {
                        val radius = PictureHole.toPx() / 2
                        val inset = PictureHolesInset.toPx()
                        val step = (size.width - 2 * inset - 2 * radius) / (PICTURE_HOLES - 1)
                        repeat(PICTURE_HOLES) { hole -> drawCircle(colors.bg, radius, Offset(inset + radius + step * hole, size.height - radius / 2)) }
                    },
                )
                Column(Modifier.padding(horizontal = horizontal, vertical = vertical)) {
                    val words = LauncherTheme.typography.title.copy(fontFamily = LauncherFonts.reading)
                    Text(stringResource(R.string.builtin_notes_preview_first), style = LauncherTheme.typography.titleStrong.copy(fontFamily = LauncherFonts.reading), color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(if (compact) 2.dp else 4.dp))
                    Text(stringResource(R.string.builtin_notes_preview_second), style = words, color = colors.text2, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(stringResource(R.string.builtin_notes_preview_third), style = words, color = colors.text2, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

private val PictureCorner = 18.dp
private val PictureStrip = 32.dp
private val CompactPictureStrip = 22.dp
private val PictureHole = 7.dp
private val PictureHolesInset = 12.dp
private const val PICTURE_HOLES = 24
