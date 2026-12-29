package com.vijayabaskar.nlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.files.FileKind
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2FocusRing
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.currentV2TextLayouts
import com.vijayabaskar.nlauncher.ui.components.v2PressScale

// Photos and videos in the typed list: a strip of squares, or lines of three with names once the
// Files filter is on. A picture says more than its file name, so the strip leaves the names to TalkBack.

private const val StripColumns = 4
private const val GridFrameRatio = 4f / 3f

/** The size every picture is loaded at, about a grid frame's width, so strip and grid share one bitmap. */
private val PictureLoadSize = 120.dp
private val StripGap = 4.dp
private val GridGap = 6.dp
private val GridLineSpace = 10.dp
private val RingWidth = 2.dp
private val PlayPlate = 22.dp
private val PlayGlyph = 12.dp
private val PlayInset = 6.dp

/** Over a picture of any colour, so fixed in both themes. */
private val PlayPlateColor = Color(0xB0000000)
private const val OwnTextLayouts = 12

@Composable
internal fun PhotoStrip(
    photos: List<FileResult>,
    litId: String?,
    icons: RowIcons,
    iconStyleKey: Any?,
    onLaunch: (LauncherResult, icon: Rect?) -> Unit,
    onShowActions: (LauncherResult) -> Unit,
    onShareMore: (() -> Unit)?,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(StripGap)) {
        for (photo in photos) {
            key(photo.id) {
                PhotoTile(photo, photo.id == litId, icons, iconStyleKey, onLaunch, onShowActions, ratio = 1f)
            }
        }
        if (onShareMore != null) ShareMoreTile(onShareMore, ratio = 1f)
        repeat(StripColumns - photos.size - if (onShareMore != null) 1 else 0) { Spacer(Modifier.weight(1f)) }
    }
}

@Composable
internal fun PhotoGridLine(
    photos: List<FileResult>,
    litId: String?,
    marks: TitleMarks,
    icons: RowIcons,
    iconStyleKey: Any?,
    onLaunch: (LauncherResult, icon: Rect?) -> Unit,
    onShowActions: (LauncherResult) -> Unit,
    onShareMore: (() -> Unit)?,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = GridLineSpace),
        horizontalArrangement = Arrangement.spacedBy(GridGap),
    ) {
        for (photo in photos) {
            key(photo.id) {
                PhotoTile(photo, photo.id == litId, icons, iconStyleKey, onLaunch, onShowActions, ratio = GridFrameRatio, marks = marks)
            }
        }
        if (onShareMore != null) ShareMoreTile(onShareMore, ratio = GridFrameRatio)
        repeat(PHOTO_COLUMNS - photos.size - if (onShareMore != null) 1 else 0) { Spacer(Modifier.weight(1f)) }
    }
}

/** One photo or video; with [marks] its name and date stand under it. */
@Composable
private fun RowScope.PhotoTile(
    photo: FileResult,
    lit: Boolean,
    icons: RowIcons,
    iconStyleKey: Any?,
    onLaunch: (LauncherResult, icon: Rect?) -> Unit,
    onShowActions: (LauncherResult) -> Unit,
    ratio: Float,
    marks: TitleMarks? = null,
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    ResultTile(
        result = photo,
        onLaunch = onLaunch,
        onShowActions = onShowActions,
        modifier = Modifier.weight(1f).semantics {
            if (marks == null) contentDescription = photo.title
            if (lit) selected = true
        },
    ) {
        Column(Modifier.fillMaxWidth()) {
            PhotoFrame(photo, lit, icons, iconStyleKey, Modifier.fillMaxWidth().aspectRatio(ratio))
            if (marks != null) {
                Box(Modifier.padding(top = V2Spacing.overviewLabelGap)) {
                    RowText(photo.title, typography.chipLabel, colors.text, ellipsis = true, currentV2TextLayouts(OwnTextLayouts), marks.of(photo.id))
                }
                (photo.file.dateLabel ?: photo.file.detail)?.let { date ->
                    Text(text = date, style = typography.caption, color = colors.text2, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** The picture filling its frame; the lit one stands inside a ring, with the page showing between. */
@Composable
private fun PhotoFrame(photo: FileResult, lit: Boolean, icons: RowIcons, iconStyleKey: Any?, modifier: Modifier) {
    val colors = LauncherTheme.colors
    val outer = LauncherTheme.shapes.row
    val shape = if (lit) LauncherTheme.shapes.key else outer
    val ring = if (lit) Modifier.border(RingWidth, colors.text, outer).padding(RingWidth * 2) else Modifier
    Box(modifier.then(ring).clip(shape).background(colors.tile), contentAlignment = Alignment.Center) {
        AsyncIcon(
            key = Pair(photo.id, iconStyleKey),
            size = PictureLoadSize,
            load = { sizePx -> icons.load(photo, sizePx) },
            // The loader's square, as wide as the frame; the frame cuts what stands above and below it.
            modifier = Modifier.fillMaxWidth().wrapContentHeight(unbounded = true).aspectRatio(1f),
            cached = { sizePx -> icons.cached(photo, sizePx) },
            placeholder = {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { V2Icon(providerGlyph(photo), V2Spacing.leadingGlyph, colors.text2) }
            },
        )
        if (kindOf(photo.file) == FileKind.Video) {
            Box(
                modifier = Modifier.align(Alignment.BottomStart).padding(PlayInset).size(PlayPlate).background(PlayPlateColor, CircleShape),
                contentAlignment = Alignment.Center,
            ) { V2Icon(V2Glyphs.Play, PlayGlyph, Color.White) }
        }
    }
}

/** Asks the system for more photos, when the phone shares only some with the launcher. */
@Composable
private fun RowScope.ShareMoreTile(onShareMore: () -> Unit, ratio: Float) {
    val colors = LauncherTheme.colors
    val shape = LauncherTheme.shapes.row
    val description = stringResource(R.string.card_share_more_description)
    Column(
        modifier = Modifier
            .weight(1f)
            .aspectRatio(ratio)
            .v2PressScale()
            .clip(shape)
            .background(colors.tile)
            .clickable(interactionSource = null, indication = V2FocusRing(shape), role = Role.Button, onClick = onShareMore)
            .semantics { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(StripGap, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        V2Icon(V2Glyphs.Plus, V2Spacing.leadingGlyph, colors.text)
        Text(
            text = stringResource(R.string.card_share_more),
            style = LauncherTheme.typography.iconLabel,
            color = colors.text2,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}
