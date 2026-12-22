package com.vijayabaskar.nlauncher.pinning

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2ActionButton
import com.vijayabaskar.nlauncher.ui.components.V2ActionStyle
import com.vijayabaskar.nlauncher.ui.components.V2BottomSheet
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2SheetHeader
import com.vijayabaskar.nlauncher.ui.components.rememberV2SheetState

enum class PinKind { Shortcut, Widget }

/** What an app asks to pin, as the sheet shows it. [preview] is a widget's preview picture. */
class PinOffer(
    val kind: PinKind,
    val label: String,
    val appLabel: String,
    val icon: ImageBitmap?,
    val preview: ImageBitmap? = null,
)

private val SectionGap = V2Spacing.cardGap

/** Around a preview picture, as in the widget picker's wells. */
private val PreviewPadding = 14.dp
private val IconPlate = 56.dp
private val IconGlyph = 40.dp
private val PreviewMaxHeight = 180.dp

/**
 * Asks whether to put [offer] on Home. Add closes and then runs [onAdd], so the item lands in view;
 * Cancel, Back, a scrim tap or a pull down close without it. [onDismiss] runs once the sheet has
 * gone either way, before [onAdd].
 *
 * The activity provides the backdrop it covers, so what is behind blurs and dims evenly like the
 * surface under any other sheet; alone, the glass scrim left the white clock a half-dimmed grey.
 */
@Composable
fun PinConfirmSheet(offer: PinOffer, onAdd: () -> Unit, onDismiss: () -> Unit) {
    val state = rememberV2SheetState()
    V2BottomSheet(onDismiss = onDismiss, state = state, title = stringResource(titleFor(offer.kind))) {
        PinConfirmContent(
            offer = offer,
            onAdd = { state.closeThen(onAdd) },
            onCancel = state::requestClose,
        )
    }
}

/** The sheet's body, without the sheet, so it renders on its own in screenshots. */
@Composable
fun PinConfirmContent(offer: PinOffer, onAdd: () -> Unit, onCancel: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    Column(modifier = modifier.fillMaxWidth().padding(horizontal = V2Spacing.sheetPadding)) {
        V2SheetHeader(stringResource(titleFor(offer.kind)), horizontalPadding = 0.dp)
        if (offer.preview != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(LauncherTheme.shapes.group)
                    .background(colors.tile2)
                    .padding(PreviewPadding),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    bitmap = offer.preview,
                    // The label below names the widget; the preview is a picture of it.
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.heightIn(max = PreviewMaxHeight),
                )
            }
            Spacer(Modifier.height(SectionGap))
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(V2Spacing.pageRowGap),
        ) {
            Box(
                modifier = Modifier
                    .size(IconPlate)
                    .clip(CircleShape)
                    .background(colors.tile2),
                contentAlignment = Alignment.Center,
            ) {
                if (offer.icon != null) {
                    Image(bitmap = offer.icon, contentDescription = null, modifier = Modifier.size(IconGlyph))
                } else {
                    V2Icon(V2Glyphs.Widgets, V2Spacing.appIcon, colors.text2)
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(V2Spacing.hairline)) {
                Text(
                    text = offer.label,
                    style = typography.titleStrong,
                    color = colors.text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.pin_sheet_from, offer.appLabel),
                    style = typography.subtitle,
                    color = colors.text2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.height(SectionGap))
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = V2Spacing.sheetPadding),
            horizontalArrangement = Arrangement.spacedBy(V2Spacing.stackGap, Alignment.End),
        ) {
            V2ActionButton(
                label = stringResource(R.string.pin_sheet_cancel),
                onClick = onCancel,
                style = V2ActionStyle.Secondary,
            )
            V2ActionButton(
                label = stringResource(R.string.pin_sheet_add),
                onClick = onAdd,
                style = V2ActionStyle.Primary,
            )
        }
    }
}

private fun titleFor(kind: PinKind): Int = when (kind) {
    PinKind.Shortcut -> R.string.pin_sheet_title_shortcut
    PinKind.Widget -> R.string.pin_sheet_title_widget
}
