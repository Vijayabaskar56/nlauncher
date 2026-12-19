package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.theme.LauncherFonts
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.SettingRow
import com.vijayabaskar.nlauncher.ui.SettingRowGlyphs
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.v2NamedButton
import com.vijayabaskar.nlauncher.ui.components.v2PressScale

/** The gap between two rows of one card, showing the page ground like a cut. */
private val RowGap = V2Spacing.hairline

/** Space between the title and the first card, and above each section label. */
private val TitleGap = 24.dp
private val SectionLabelTopGap = 20.dp
private val SectionLabelBottomGap = 8.dp

/** How far scrolled content fades out at the page's top and bottom edges. */
private val FadeEdge = 28.dp

/** The Accent row's tone swatches. */
private val Swatch = 18.dp

/** The back arrow's visible size inside its 48 dp touch target. */
private val BackGlyph = 24.dp

// Nothing OS draws the main title with a 25 dp cap and a subpage's with 22 dp; Doto's cap is 0.7 em.
private val MainTitleSize = 36.sp
private val SubpageTitleSize = 32.sp
private const val TITLE_LINE_HEIGHT_EM = 1.15f

/** Doto at its heaviest, so neighbouring dots touch as Nothing's do. */
private fun dotTitleStyle(size: TextUnit) = TextStyle(
    fontFamily = LauncherFonts.dotRound,
    fontWeight = FontWeight.Black,
    fontSize = size,
    lineHeight = size * TITLE_LINE_HEIGHT_EM,
)

private val MainDotTitleStyle = dotTitleStyle(MainTitleSize)
private val SubpageDotTitleStyle = dotTitleStyle(SubpageTitleSize)

/**
 * A settings page title drawn in capitals on a round-dot matrix. Screen readers and tests read
 * it in its own case, as a heading.
 */
@Composable
internal fun SettingsPageTitle(title: String, modifier: Modifier = Modifier, subpage: Boolean = false) {
    Text(
        text = title.uppercase(),
        style = if (subpage) SubpageDotTitleStyle else MainDotTitleStyle,
        color = LauncherTheme.colors.text,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.clearAndSetSemantics {
            heading()
            text = AnnotatedString(title)
        },
    )
}

/** A plain back arrow over the dot-matrix title. With no [onBack] only the title shows. */
@Composable
internal fun SettingsPageHeader(title: String, onBack: (() -> Unit)?, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (onBack != null) {
            val backLabel = stringResource(R.string.settings_back)
            val touchOverhang = (V2Spacing.touchTarget - BackGlyph) / 2
            Box(
                modifier = Modifier
                    .offset(x = -touchOverhang + V2Spacing.pageTitleInset)
                    .size(V2Spacing.touchTarget)
                    .v2PressScale()
                    .v2NamedButton(label = backLabel, onClickAction = onBack),
                contentAlignment = Alignment.Center,
            ) {
                V2Icon(V2Glyphs.ArrowLeft, BackGlyph, LauncherTheme.colors.text)
            }
            Spacer(Modifier.height(V2Spacing.backTitleGap))
        }
        SettingsPageTitle(
            title = title,
            subpage = onBack != null,
            modifier = Modifier.padding(horizontal = V2Spacing.pageTitleInset),
        )
    }
}

/**
 * A scrolling settings page: the header, then [content] on the page ground. Content fades out at
 * whichever edge has more to scroll to, instead of being cut flat.
 */
@Composable
internal fun SettingsScrollPage(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState(),
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(LauncherTheme.colors.bg)
            .settingsFadingEdges(scrollState)
            .verticalScroll(scrollState)
            .padding(start = V2Spacing.pageMargin, end = V2Spacing.pageMargin, top = V2Spacing.pageTopPadding),
    ) {
        SettingsPageHeader(title = title, onBack = onBack)
        Spacer(Modifier.height(TitleGap))
        content()
        Spacer(Modifier.height(V2Spacing.pageTailSection))
    }
}

/** The space between the header and the first card, for pages that lay out their own scroll. */
@Composable
internal fun SettingsTitleGap() {
    Spacer(Modifier.height(TitleGap))
}

/** Fades content to transparent at an edge that has more to scroll to. Put it before the scroll modifier. */
internal fun Modifier.settingsFadingEdges(state: ScrollableState, edge: Dp = FadeEdge): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            val edgePx = edge.toPx().coerceAtMost(size.height / 2)
            if (state.canScrollBackward) {
                drawRect(
                    brush = Brush.verticalGradient(0f to Color.Transparent, 1f to Color.Black, startY = 0f, endY = edgePx),
                    size = Size(size.width, edgePx),
                    blendMode = BlendMode.DstIn,
                )
            }
            if (state.canScrollForward) {
                val top = size.height - edgePx
                drawRect(
                    brush = Brush.verticalGradient(0f to Color.Black, 1f to Color.Transparent, startY = top, endY = size.height),
                    topLeft = Offset(0f, top),
                    size = Size(size.width, edgePx),
                    blendMode = BlendMode.DstIn,
                )
            }
        }

/** One rounded card of settings rows. Rows sit apart by a thin cut of the page ground. */
@Composable
internal fun SettingsCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(LauncherTheme.shapes.group)
            .background(LauncherTheme.colors.tile),
        content = content,
    )
}

/** The cut between two rows of a [SettingsCard], full width in the page ground's colour. */
@Composable
internal fun SettingsRowGap() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(RowGap)
            .background(LauncherTheme.colors.bg),
    )
}

/** The space between two cards. */
@Composable
internal fun SettingsCardGap() {
    Spacer(Modifier.height(V2Spacing.pageGroupGap))
}

/** A small grey label above a card, in sentence case, read as a heading. */
@Composable
internal fun SettingsSectionLabel(title: String, modifier: Modifier = Modifier) {
    Text(
        text = title,
        style = LauncherTheme.typography.subtitle,
        color = LauncherTheme.colors.text2,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = V2Spacing.pageTitleInset,
                end = V2Spacing.pageTitleInset,
                top = SectionLabelTopGap,
                bottom = SectionLabelBottomGap,
            )
            .clearAndSetSemantics {
                heading()
                text = AnnotatedString(title)
            },
    )
}

/** A settings row's leading glyph, in the line style every row shares. */
@Composable
internal fun SettingsRowIcon(row: SettingRow, tint: Color = LauncherTheme.colors.text) {
    V2Icon(SettingRowGlyphs.forRow(row), V2Spacing.pageGlyph, tint)
}

/** Swatches of the palette's accent and text tones, shown beside the Accent row's label. */
@Composable
internal fun AccentRow(title: String, modifier: Modifier = Modifier) {
    val colors = LauncherTheme.colors
    val swatches = listOf(colors.accent, colors.text, colors.text2, colors.text3)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = V2Spacing.settingsRowHeight)
            .padding(horizontal = V2Spacing.pageRowPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(V2Spacing.pageRowGap),
    ) {
        Box(Modifier.size(V2Spacing.pageGlyph), contentAlignment = Alignment.Center) {
            SettingsRowIcon(SettingRow.Accent)
        }
        Text(
            text = title,
            style = LauncherTheme.typography.title,
            color = colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Row(
            modifier = Modifier.clearAndSetSemantics {},
            horizontalArrangement = Arrangement.spacedBy(V2Spacing.accentSwatchGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            swatches.forEach { swatch ->
                Box(
                    Modifier
                        .size(Swatch)
                        .clip(LauncherTheme.shapes.pill)
                        .background(swatch),
                )
            }
        }
    }
}
