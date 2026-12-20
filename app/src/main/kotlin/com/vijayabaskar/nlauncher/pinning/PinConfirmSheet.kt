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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2ActionButton
import com.vijayabaskar.nlauncher.ui.components.V2ActionStyle
import com.vijayabaskar.nlauncher.ui.components.V2BottomSheet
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

/** The settings rows' inset: the page margin alone crowds the title against the sheet's corner. */
private val SheetPadding = V2Spacing.pageRowPadding
private val SectionGap = V2Spacing.cardGap
private val IconPlate = 56.dp
private val IconGlyph = 40.dp
private val PreviewMaxHeight = 180.dp

/**
 * Asks whether to put [offer] on Home. Add runs [onAdd] and closes; Cancel, Back, a scrim tap or a
 * pull down close without it, and [onDismiss] runs once the sheet has gone either way.
 *
 * It opens over Home's loose ink, so it dims with the page scrim, an even dark tint in either
 * theme: the glass scrim left the white clock a half-dimmed grey, and in the light theme washed it
 * white. The surface behind blurs through the backdrop the activity provides.
 */
@Composable
fun PinConfirmSheet(offer: PinOffer, onAdd: () -> Unit, onDismiss: () -> Unit) {
    val state = rememberV2SheetState()
    V2BottomSheet(
        onDismiss = onDismiss,
        state = state,
        title = stringResource(titleFor(offer.kind)),
        scrim = LauncherTheme.colors.scrim,
    ) {
        PinConfirmContent(
            offer = offer,
            onAdd = {
                onAdd()
                state.requestClose()
            },
            onCancel = { state.requestClose() },
        )
    }
}

/**
 * The sheet's body, without the sheet, so it renders on its own in screenshots. The item leads:
 * the question is a small mono label above it, so the name the user is deciding on reads first.
 */
@Composable
fun PinConfirmContent(offer: PinOffer, onAdd: () -> Unit, onCancel: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    Column(modifier = modifier.fillMaxWidth().padding(horizontal = SheetPadding)) {
        Text(
            text = stringResource(titleFor(offer.kind)).uppercase(),
            style = typography.section,
            color = colors.text2,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(SectionGap))
        if (offer.preview != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(LauncherTheme.shapes.card)
                    .background(colors.tile2)
                    .padding(SectionGap),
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
                offer.icon?.let { icon ->
                    Image(bitmap = icon, contentDescription = null, modifier = Modifier.size(IconGlyph))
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
            modifier = Modifier.fillMaxWidth().padding(bottom = SheetPadding),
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
