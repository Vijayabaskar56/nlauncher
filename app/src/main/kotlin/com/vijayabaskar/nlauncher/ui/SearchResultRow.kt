package com.vijayabaskar.nlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2KeycapHint
import com.vijayabaskar.nlauncher.ui.components.currentV2TextLayouts

private const val KindSeparator = "·"

/** Rows a screen shows, with their kinds, for a row drawn outside Search. */
private const val OwnRowTextLayouts = 24

/**
 * A Search result row's body: the same 56 dp row [com.vijayabaskar.nlauncher.ui.components.V2ResultRow]
 * draws (leading plate, title, a second line with the kind and any subtitle, the top hit's keycap
 * hint or [trailing] buttons), laid out by one node instead of nested rows and columns, with its
 * texts laid out through the shared text layouts. Each text keeps its own semantics node, so
 * TalkBack and UI tests read the same texts as before.
 */
@Composable
internal fun SearchResultRowBody(
    title: String,
    kind: String?,
    subtitle: String?,
    topHit: Boolean,
    highlight: Boolean,
    leading: @Composable () -> Unit,
    trailing: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
    /** The app's notifications, as a number before the hint or the buttons; 0 draws none. */
    count: Int = 0,
    /** The row lies on a card: its plate steps up a shade, and the lit row has the card's corners. */
    inCard: Boolean = false,
    /** False when [leading] draws its own shape, such as a picture. */
    drawsPlate: Boolean = true,
    /** The parts of [title] drawn heavier; read only while the title is measured and drawn. */
    titleMarks: State<List<IntRange>>? = null,
    /** Drawn in [subtitle]'s place, on a line as tall, for text that changes while the row stays. */
    liveSubtitle: (@Composable () -> Unit)? = null,
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val shape = if (inCard) LauncherTheme.shapes.group else LauncherTheme.shapes.row
    val glass = LauncherTheme.isLauncher
    val measurer = currentV2TextLayouts(OwnRowTextLayouts)
    // Grow with the user's font scale; at the default scale the row keeps its 56 dp design height.
    val growsWithFont = LocalDensity.current.fontScale > 1.01f
    val plateColor = when {
        inCard -> if (topHit) colors.tile3 else colors.tile2
        glass -> colors.glass2
        topHit -> colors.tile3
        else -> colors.tile
    }
    val rowModifier = when {
        !highlight -> modifier
        inCard -> modifier.background(colors.tile2, shape).border(V2Spacing.hairline, colors.glassLine, shape)
        glass -> modifier.background(colors.glass, shape).border(V2Spacing.hairline, colors.glassLine, shape)
        else -> modifier.background(colors.tile2, shape)
    }
    val hasTrailing = trailing != null || topHit || count > 0
    val hasKind = kind != null && liveSubtitle == null
    val hasSubtitle = subtitle != null || liveSubtitle != null
    val policy = remember(hasKind, hasSubtitle, hasTrailing, growsWithFont) {
        ResultRowMeasurePolicy(
            hasKind = hasKind,
            hasSubtitle = hasSubtitle,
            hasTrailing = hasTrailing,
            growsWithFont = growsWithFont,
        )
    }
    Layout(
        modifier = rowModifier,
        measurePolicy = policy,
        content = {
            Box(
                modifier = Modifier
                    .size(V2Spacing.leadingPlate)
                    .then(if (drawsPlate) Modifier.background(plateColor, LeadingPlateShape) else Modifier),
                contentAlignment = Alignment.Center,
            ) { leading() }
            RowText(title, if (topHit) typography.titleStrong else typography.title, colors.text, ellipsis = true, measurer, titleMarks)
            when {
                liveSubtitle != null -> Box { liveSubtitle() }
                kind != null && subtitle != null -> {
                    RowText(kind, typography.subtitle, colors.text2, ellipsis = false, measurer)
                    RowText(KindSeparator, typography.subtitle, colors.text2, ellipsis = false, measurer)
                    RowText(subtitle, typography.subtitle, colors.text2, ellipsis = true, measurer)
                }
                kind != null -> RowText(kind, typography.subtitle, colors.text2, ellipsis = true, measurer)
                subtitle != null -> RowText(subtitle, typography.subtitle, colors.text2, ellipsis = true, measurer)
            }
            // One node whatever the slot emits, so the policy's child count always holds.
            if (hasTrailing) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(V2Spacing.resultRowGap),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (count > 0) RowCount(count)
                    when {
                        // Buttons take the hint's place: beside them it would squeeze the subtitle, and the
                        // search pill already names what Enter opens.
                        trailing != null -> trailing()
                        // Decorative: its glyph carries no description and the row's second line speaks kind.
                        topHit -> V2KeycapHint()
                    }
                }
            }
        },
    )
}

private val LeadingPlateShape = RoundedCornerShape(50)

/** The layout a single-line Text gets from [TextMeasurer]; kept between measure and draw. */
private class RowTextLayout {
    var result: TextLayoutResult? = null
}

/**
 * One line of text, laid out like a one-line Text (`maxLines = 1`, clipped or ellipsized) but
 * through the shared [measurer], so a text another row already showed costs a cache lookup.
 *
 * [marks] are the parts drawn heavier. They change on every keystroke, so they are read only while
 * measuring and drawing: a change lays this one text out again and recomposes nothing.
 */
@Composable
internal fun RowText(
    text: String,
    style: TextStyle,
    color: Color,
    ellipsis: Boolean,
    measurer: TextMeasurer,
    marks: State<List<IntRange>>? = null,
) {
    val layout = remember { RowTextLayout() }
    val policy = remember(text, style, ellipsis, measurer, marks) {
        MeasurePolicy { _, constraints ->
            val result = measurer.measure(
                text = markedText(text, marks?.value.orEmpty()),
                style = style,
                overflow = if (ellipsis) TextOverflow.Ellipsis else TextOverflow.Clip,
                maxLines = 1,
                constraints = Constraints(minWidth = constraints.minWidth, maxWidth = constraints.maxWidth),
            )
            layout.result = result
            layout(result.size.width, result.size.height) {}
        }
    }
    Layout(
        modifier = Modifier
            .semantics { this.text = AnnotatedString(text) }
            .drawBehind {
                // Reads [text], so a new text is a new draw block and the row redraws; and the marks,
                // since heavier letters can take the same room as before.
                marks?.value
                val laidOut = layout.result ?: return@drawBehind
                if (laidOut.layoutInput.text.text == text) drawText(laidOut, color)
            },
        measurePolicy = policy,
    )
}

private val MarkedLetters = SpanStyle(fontWeight = FontWeight.SemiBold)

private fun markedText(text: String, marks: List<IntRange>): AnnotatedString {
    if (marks.isEmpty()) return AnnotatedString(text)
    // A title and its marks change together, but never draw past the end if they once do not.
    val spans = marks.filter { range -> range.first >= 0 && range.last < text.length }
        .map { range -> AnnotatedString.Range(MarkedLetters, range.first, range.last + 1) }
    return AnnotatedString(text, spans)
}

/**
 * What the query matched in each title of the typed list, by result id. Rows keep their instance
 * across keystrokes and never compose for new marks; their titles read them while measuring.
 */
@Stable
internal class TitleMarks {
    private val byId = HashMap<String, MutableState<List<IntRange>>>()

    fun of(id: String): State<List<IntRange>> = byId.getOrPut(id) { mutableStateOf(emptyList()) }

    /** Call while composing the list, before its rows are, so they are right in the same frame. */
    fun show(results: List<LauncherResult>) {
        for (result in results) {
            val marks = wordStartHighlights(result.title, result.titleHighlights)
            byId.getOrPut(result.id) { mutableStateOf(marks) }.value = marks
        }
    }
}

/**
 * Places what [SearchResultRowBody] emits, in order: the plate, the title, the second line (kind,
 * separator and subtitle; the kind or subtitle alone; or nothing) and the trailing slot. The
 * geometry is V2ResultRow's: 8/14 dp side padding, 4 dp vertical, 12 dp between plate, texts and
 * trailing, 1 dp between the lines, 4 dp between the second line's parts, all centred vertically.
 */
private class ResultRowMeasurePolicy(
    private val hasKind: Boolean,
    private val hasSubtitle: Boolean,
    private val hasTrailing: Boolean,
    private val growsWithFont: Boolean,
) : MeasurePolicy {
    override fun androidx.compose.ui.layout.MeasureScope.measure(
        measurables: List<androidx.compose.ui.layout.Measurable>,
        constraints: Constraints,
    ): androidx.compose.ui.layout.MeasureResult {
        val padStart = V2Spacing.resultRowPaddingStart.roundToPx()
        val padEnd = V2Spacing.resultRowPaddingEnd.roundToPx()
        val padVertical = V2Spacing.resultRowVerticalPadding.roundToPx()
        val gap = V2Spacing.resultRowGap.roundToPx()
        val lineGap = V2Spacing.hairline.roundToPx()
        val partGap = (V2Spacing.stackGap / 2).roundToPx()
        val designHeight = V2Spacing.resultRowHeight.roundToPx()

        val width = constraints.maxWidth
        val innerWidth = (width - padStart - padEnd).coerceAtLeast(0)
        val loose = Constraints(maxWidth = innerWidth)

        var index = 0
        val plate = measurables[index++].measure(loose)
        val titleMeasurable = measurables[index++]
        val secondLine = when {
            hasKind && hasSubtitle -> listOf(measurables[index++], measurables[index++], measurables[index++])
            hasKind || hasSubtitle -> listOf(measurables[index++])
            else -> emptyList()
        }
        // Like a Row: the plate and the trailing slot first, the texts take what is left.
        val trailingPlaceable = if (hasTrailing) {
            measurables[index].measure(loose.copy(maxWidth = (innerWidth - plate.width - gap).coerceAtLeast(0)))
        } else {
            null
        }
        val gaps = gap * if (trailingPlaceable != null) 2 else 1
        val textWidth = (innerWidth - plate.width - (trailingPlaceable?.width ?: 0) - gaps).coerceAtLeast(0)
        val title = titleMeasurable.measure(Constraints(maxWidth = textWidth))
        val lineParts = measureSecondLine(secondLine, textWidth, partGap)
        val lineHeight = lineParts.maxOfOrNull(Placeable::height) ?: 0
        val textsHeight = title.height + if (lineParts.isEmpty()) 0 else lineGap + lineHeight

        val contentHeight = maxOf(plate.height, textsHeight, trailingPlaceable?.height ?: 0)
        val height = if (growsWithFont) {
            maxOf(designHeight, contentHeight + 2 * padVertical)
        } else {
            designHeight
        }.coerceIn(constraints.minHeight, constraints.maxHeight)
        val innerHeight = height - 2 * padVertical

        return layout(width, height) {
            fun centred(placeable: Placeable) = padVertical + (innerHeight - placeable.height) / 2
            plate.placeRelative(padStart, centred(plate))
            val textX = padStart + plate.width + gap
            val textsTop = padVertical + (innerHeight - textsHeight) / 2
            title.placeRelative(textX, textsTop)
            val lineTop = textsTop + title.height + lineGap
            var partX = textX
            lineParts.forEach { part ->
                part.placeRelative(partX, lineTop + (lineHeight - part.height) / 2)
                partX += part.width + partGap
            }
            trailingPlaceable?.let { placeable ->
                placeable.placeRelative(textX + textWidth + gap, centred(placeable))
            }
        }
    }

    /** The kind and separator at their own width; the last part ellipsizes into what is left. */
    private fun measureSecondLine(
        parts: List<androidx.compose.ui.layout.Measurable>,
        width: Int,
        partGap: Int,
    ): List<Placeable> {
        var left = width
        return parts.mapIndexed { i, part ->
            val placeable = part.measure(Constraints(maxWidth = left.coerceAtLeast(0)))
            if (i < parts.lastIndex) left -= placeable.width + partGap
            placeable
        }
    }
}
