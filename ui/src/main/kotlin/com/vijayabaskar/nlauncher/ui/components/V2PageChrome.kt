package com.vijayabaskar.nlauncher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.uikit.R
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.V2Radii
import com.vijayabaskar.nlauncher.theme.V2Spacing
import kotlin.math.floor

/** The back arrow's visible size inside its 48 dp touch target. */
private val BackArrow = 24.dp

/** A page's back button: a plain arrow with no plate, in a 48 dp touch target. */
@Composable
fun V2BackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String = "",
) {
    val description = contentDescription.ifEmpty { stringResource(R.string.v2_back) }
    Box(
        modifier = modifier
            .size(V2Spacing.touchTarget)
            .v2PressScale()
            .v2NamedButton(label = description, onClickAction = onClick),
        contentAlignment = Alignment.Center,
    ) {
        V2Icon(V2Glyphs.ArrowLeft, BackArrow, LauncherTheme.colors.text)
    }
}

/**
 * A page's header: the back arrow, the dot title under it, then [V2Spacing.pageTitleBottomGap]
 * whatever comes first on the page. With no [onBack] it is a main page: no arrow, a larger title.
 * [scanTitle] is [V2PageTitle]'s `scan`, for a page opened going forward.
 */
@Composable
fun V2PageHeader(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    backDescription: String = "",
    scanTitle: Boolean = false,
) {
    Column(modifier = modifier.fillMaxWidth().padding(bottom = V2Spacing.pageTitleBottomGap)) {
        if (onBack != null) {
            // The arrow, not its touch target, lines up with the title.
            val touchOverhang = (V2Spacing.touchTarget - BackArrow) / 2
            V2BackButton(
                onClick = onBack,
                contentDescription = backDescription,
                modifier = Modifier.offset(x = V2Spacing.pageTitleInset - touchOverhang),
            )
            Spacer(Modifier.height(V2Spacing.backTitleGap))
        }
        V2PageTitle(
            title = title,
            compact = onBack != null,
            scan = scanTitle,
            maxLines = 2,
            modifier = Modifier.padding(horizontal = V2Spacing.pageTitleInset),
        )
    }
}

/** One column of the dot face, as a share of its font size: every glyph sits on this grid. */
private const val DotColumnEm = 0.1f

/**
 * A page title scanning on: the whole title shows in `dotOff` from the first frame, and [color]
 * fills it column by column from the left, once. A title restored with its page is already lit.
 */
@Composable
internal fun V2ScanningTitle(
    drawnTitle: String,
    style: TextStyle,
    color: Color,
    maxLines: Int,
    modifier: Modifier = Modifier,
) {
    val hasScanned = rememberSaveable { mutableStateOf(false) }
    val disabled = rememberAnimationsDisabled()
    val lit = remember { Animatable(if (hasScanned.value || disabled) 1f else 0f) }
    LaunchedEffect(disabled) {
        hasScanned.value = true
        if (disabled) {
            lit.snapTo(1f)
        } else {
            lit.animateTo(1f, tween(V2Motion.titleScanMs, V2Motion.titleScanDelayMs, V2Motion.titleScanEasing))
        }
    }
    V2TwoInkText(
        text = drawnTitle,
        style = style,
        ink = color,
        rest = LauncherTheme.colors.dotOff,
        maxLines = maxLines,
        modifier = modifier,
        inkSpan = {
            val column = style.fontSize.toPx() * DotColumnEm
            val end = if (lit.value >= 1f) size.width else floor(size.width * lit.value / column) * column
            0f..end
        },
    )
}

/**
 * A text in two inks: [ink] across the span of x positions [inkSpan] returns, [rest] either side of
 * it. The span is read while drawing, so moving it neither recomposes nor lays the text out again.
 */
@Composable
internal fun V2TwoInkText(
    text: String,
    style: TextStyle,
    ink: Color,
    rest: Color,
    inkSpan: DrawScope.() -> ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    maxLines: Int = 1,
) {
    val pass = remember { InkPass() }
    BasicText(
        text = text,
        style = style,
        // Asked again on each drawContent() below, so one text layout draws in either ink.
        color = { if (pass.isInked) ink else rest },
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.drawWithContent {
            val span = inkSpan()
            val start = span.start.coerceIn(0f, size.width)
            val end = span.endInclusive.coerceIn(0f, size.width)
            if (start > 0f || end < size.width) {
                pass.isInked = false
                clipRect(left = start, right = end, clipOp = ClipOp.Difference) { this@drawWithContent.drawContent() }
            }
            if (end > start) {
                pass.isInked = true
                clipRect(left = start, right = end) { this@drawWithContent.drawContent() }
            }
        },
    )
}

/** Which ink [V2TwoInkText] is drawing now; written and read inside one draw, so it is not state. */
private class InkPass {
    var isInked = false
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
        modifier = modifier
            .heightIn(min = V2Spacing.settingsRowHeight)
            .padding(start = V2Spacing.pageRowPadding, end = V2Spacing.sectionPageEndPadding),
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
                V2AccentSwatch(color = color, selected = index == selectedIndex)
            }
        }
    }
}

@Composable
private fun V2AccentSwatch(color: Color, selected: Boolean) {
    val colors = LauncherTheme.colors
    val shape = LauncherTheme.shapes.pill
    val selection = rememberV2StateFraction(selected)
    val density = LocalDensity.current
    val hairlinePx = with(density) { V2Spacing.hairline.toPx() }
    val outlinePx = with(density) { V2Spacing.radioOutline.toPx() }
    Box(
        modifier = Modifier
            .size(V2Spacing.accentSwatch)
            .clip(shape)
            .drawBehind {
                val progress = selection.value
                if (progress > 0f) {
                    val strokeWidth = hairlinePx + (outlinePx - hairlinePx) * progress
                    drawCircle(
                        color = colors.text,
                        alpha = progress,
                        radius = (size.minDimension - strokeWidth) / 2f,
                        style = Stroke(width = strokeWidth),
                    )
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(V2Spacing.accentSwatchInner)
                .background(color, shape),
        )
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
    val selection = rememberV2StateFraction(selected)
    val density = LocalDensity.current
    val outlinePx = with(density) { V2Spacing.radioOutline.toPx() }
    Column(
        modifier = modifier
            .heightIn(min = V2Spacing.fontTileHeight)
            .v2PressScale()
            .clip(shape)
            .background(colors.tile, shape)
            .drawBehind {
                val progress = selection.value
                if (progress > 0f) {
                    val strokeWidth = outlinePx * progress
                    val inset = strokeWidth / 2f
                    val baseCorner = shape.topStart.toPx(size, this)
                    drawRoundRect(
                        color = colors.text,
                        alpha = progress,
                        topLeft = Offset(inset, inset),
                        size = Size(size.width - strokeWidth, size.height - strokeWidth),
                        cornerRadius = CornerRadius(
                            (baseCorner - inset).coerceAtLeast(0f),
                            (baseCorner - inset).coerceAtLeast(0f),
                        ),
                        style = Stroke(width = strokeWidth),
                    )
                }
            }
            .selectable(
                selected = selected,
                interactionSource = null,
                indication = V2FocusRing(shape),
                role = Role.RadioButton,
                onClick = onClick,
            )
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
        BasicText(
            text = name.uppercase(),
            style = typography.section,
            // Turns with the outline, in the same draw.
            color = { lerp(colors.text2, colors.text, selection.value) },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.clearAndSetSemantics { text = AnnotatedString(name) },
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
    val cardShape = LauncherTheme.shapes.group
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(colors.tile, cardShape)
            .padding(horizontal = V2Spacing.pageRowPadding, vertical = V2Spacing.pageRowVerticalPadding),
        horizontalArrangement = Arrangement.spacedBy(V2Spacing.previewGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MiniHomePhone()
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(V2Spacing.pagePreviewGap),
        ) {
            Text(
                text = kicker.uppercase(),
                style = typography.section,
                color = colors.text2,
                maxLines = 1,
                modifier = Modifier.clearAndSetSemantics { text = AnnotatedString(kicker) },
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
            .border(V2Spacing.hairline, colors.line, phoneShape)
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
