package com.vijayabaskar.nlauncher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Radii
import com.vijayabaskar.nlauncher.theme.V2Spacing

/** The page surface's circular back button: 40 dp white tile with a 17 dp arrow, 48 dp touch target. */
@Composable
fun V2BackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String = "Back",
) {
    val colors = LauncherTheme.colors
    Box(
        modifier = modifier
            .size(V2Spacing.touchTarget)
            .v2PressScale()
            .clickable(role = Role.Button, onClick = onClick)
            .then(
                if (contentDescription.isNotEmpty()) {
                    Modifier.semantics { this.contentDescription = contentDescription }
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(V2Spacing.backButton)
                .clip(LauncherTheme.shapes.pill)
                .background(colors.tile, LauncherTheme.shapes.pill),
            contentAlignment = Alignment.Center,
        ) {
            V2Icon(V2Glyphs.ArrowLeft, V2Spacing.backGlyph, colors.text)
        }
    }
}

/** A settings subpage's header: back button, a 10 dp visual gap, then the serif page title. */
@Composable
fun V2PageHeader(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    backDescription: String = "Back",
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (onBack != null) {
            val touchOverhang = (V2Spacing.touchTarget - V2Spacing.backButton) / 2
            Box(Modifier.height(V2Spacing.touchTarget)) {
                V2BackButton(
                    onClick = onBack,
                    contentDescription = backDescription,
                    modifier = Modifier.offset(x = -touchOverhang, y = -touchOverhang),
                )
            }
            Spacer(Modifier.height(V2Spacing.backTitleGap))
        }
        V2PageTitle(
            title = title,
            modifier = Modifier.padding(horizontal = V2Spacing.pageTitleInset),
        )
    }
}

/** The 26 dp gesture area the design boards draw at the bottom of a screen. */
@Composable
fun V2GestureBar(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(V2Spacing.gestureBarHeight),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(V2Spacing.gestureHandleWidth, V2Spacing.gestureHandleHeight)
                .background(LauncherTheme.colors.text3, RoundedCornerShape(50)),
        )
    }
}

/** A settings row with the Accent swatches: tile-free row drawn on a settings group card. */
@Composable
fun V2AccentRow(
    title: String,
    modifier: Modifier = Modifier,
    swatchColors: List<Color> = listOf(
        LauncherTheme.colors.accent,
        LauncherTheme.colors.text,
        LauncherTheme.colors.text2,
        LauncherTheme.colors.text3,
    ),
    selectedIndex: Int = 0,
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    Row(
        modifier = modifier.height(V2Spacing.settingsRowHeight).padding(start = V2Spacing.pageRowPadding, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(V2Spacing.pageRowGap),
    ) {
        Box(Modifier.size(V2Spacing.pageGlyph), contentAlignment = Alignment.Center) {
            V2Icon(V2Glyphs.Palette, V2Spacing.pageGlyph, colors.text)
        }
        Text(
            text = title,
            style = typography.title,
            color = colors.text,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        Row(
            modifier = Modifier
                .width(V2Spacing.accentSwatchesWidth)
                .clearAndSetSemantics {},
            horizontalArrangement = Arrangement.spacedBy(V2Spacing.accentSwatchGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            swatchColors.forEachIndexed { index, color ->
                Box(
                    modifier = Modifier
                        .size(V2Spacing.accentSwatch)
                        .clip(LauncherTheme.shapes.pill)
                        .then(
                            if (index == selectedIndex) {
                                Modifier.border(1.5.dp, colors.text, LauncherTheme.shapes.pill)
                            } else {
                                Modifier
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .size(V2Spacing.accentSwatchInner)
                            .background(color, LauncherTheme.shapes.pill),
                    )
                }
            }
        }
    }
}

/** One font preview tile, 92 high with a selected outline and a tracked uppercase name. */
@Composable
fun V2FontTile(
    name: String,
    sample: String,
    fontFamily: FontFamily,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val shape = LauncherTheme.shapes.group
    Column(
        modifier = modifier
            .height(V2Spacing.fontTileHeight)
            .clip(shape)
            .background(colors.tile, shape)
            .then(if (selected) Modifier.border(1.5.dp, colors.text, shape) else Modifier)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = V2Spacing.fontTilePaddingHorizontal, vertical = V2Spacing.fontTilePaddingVertical),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = sample,
            style = typography.fontSample.copy(fontFamily = fontFamily),
            color = colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = name.uppercase(),
            style = typography.section,
            color = if (selected) colors.text else colors.text3,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.clearAndSetSemantics { text = androidx.compose.ui.text.AnnotatedString(name) },
        )
    }
}

/** The row of two font preview tiles drawn on the Appearance page. */
@Composable
fun V2FontTilesRow(
    tiles: List<@Composable (Modifier) -> Unit>,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(V2Spacing.fontTileGap),
    ) {
        tiles.forEach { tile -> tile(Modifier.weight(1f)) }
    }
}

/**
 * The Home screen page's mini Home preview: a phone-shaped diagram and its page caption. The
 * diagram uses the page tokens and the miniature clock in the dot face.
 */
@Composable
fun V2HomePreviewCard(
    kicker: String,
    description: String,
    modifier: Modifier = Modifier,
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val cardShape = LauncherTheme.shapes.card
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(colors.tile, cardShape)
            .padding(horizontal = V2Spacing.previewPaddingHorizontal, vertical = V2Spacing.previewPaddingVertical),
        horizontalArrangement = Arrangement.spacedBy(V2Spacing.previewGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MiniHomePhone()
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = kicker.uppercase(),
                style = typography.section,
                color = colors.text3,
                maxLines = 1,
                modifier = Modifier.clearAndSetSemantics { text = androidx.compose.ui.text.AnnotatedString(kicker) },
            )
            Text(
                text = description,
                style = typography.paragraph,
                color = colors.text2,
            )
        }
    }
}

@Composable
private fun MiniHomePhone() {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val phoneShape = RoundedCornerShape(V2Radii.preview)
    val tile = colors.tile3
    Box(
        modifier = Modifier
            .size(V2Spacing.previewPhoneWidth, V2Spacing.previewPhoneHeight)
            .clip(phoneShape)
            .background(colors.bg, phoneShape)
            .border(1.dp, colors.line, phoneShape)
            .clearAndSetSemantics {},
    ) {
        Text(
            text = "12:45",
            style = typography.previewFigure,
            color = colors.text,
            maxLines = 1,
            modifier = Modifier.offset(x = 9.dp, y = 10.dp),
        )
        Box(Modifier.offset(x = 9.dp, y = 40.dp).size(66.dp, 10.dp).background(tile, RoundedCornerShape(5.dp)))
        Box(Modifier.offset(x = 9.dp, y = 56.dp).size(31.dp).background(tile, RoundedCornerShape(8.dp)))
        Box(Modifier.offset(x = 44.dp, y = 56.dp).size(31.dp).background(tile, RoundedCornerShape(8.dp)))
        Box(Modifier.offset(x = 9.dp, y = 92.dp).size(31.dp, 14.dp).background(tile, RoundedCornerShape(7.dp)))
        Box(Modifier.offset(x = 46.dp, y = 92.dp).size(13.dp).background(tile, RoundedCornerShape(50)))
        Box(Modifier.offset(x = 62.dp, y = 92.dp).size(13.dp).background(tile, RoundedCornerShape(50)))
        Box(Modifier.offset(x = 9.dp, y = 128.dp).size(66.dp, 13.dp).background(colors.text, RoundedCornerShape(7.dp)))
    }
}
