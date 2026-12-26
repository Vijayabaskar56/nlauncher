package com.vijayabaskar.nlauncher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import com.vijayabaskar.nlauncher.uikit.R
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.ThemeSpec
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.theme.V2Surface

enum class V2ResultSurface { Solid, Glass }

/**
 * A result row, 56 high: leading plate, title and a second line carrying the kind and any
 * subtitle. The kind sits under the title rather than at the trailing edge, where the A-Z rail
 * runs on lists, and a top hit keeps its keycap hint at the trailing edge.
 */
@Composable
fun V2ResultRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    kind: String? = null,
    topHit: Boolean = false,
    /** Whether this row paints its own top-hit plate; false when a moving plate is drawn around it. */
    highlight: Boolean = topHit,
    surface: V2ResultSurface = if (LauncherTheme.isLauncher) V2ResultSurface.Glass else V2ResultSurface.Solid,
    showHint: Boolean = topHit,
    glyph: ImageVector? = null,
    leading: (@Composable () -> Unit)? = null,
    /** Buttons at the trailing edge, such as a contact's Call and Message, in place of the top hit's keycap hint. */
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    val colors = LauncherTheme.colors
    val shapes = LauncherTheme.shapes
    val typography = LauncherTheme.typography
    val shape = shapes.row
    // Grow with the user's font scale; at the default scale the row keeps its 56 dp design height.
    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    var rowModifier = modifier
        .then(
            if (fontScale > 1.01f) {
                Modifier.heightIn(min = V2Spacing.resultRowHeight)
            } else {
                Modifier.height(V2Spacing.resultRowHeight)
            },
        )
    if (highlight) {
        when (surface) {
            V2ResultSurface.Solid -> rowModifier = rowModifier.background(colors.tile2, shape)
            V2ResultSurface.Glass -> rowModifier = rowModifier
                .background(colors.glass, shape)
                .border(V2Spacing.hairline, colors.glassLine, shape)
        }
    }
    // The plate and border already follow the shape and the content sits inside the padding, so
    // only a pressed fill needs a clip; a clip is a layer, which a row in a long list should not pay.
    if (onClick != null) {
        // The default fill is the solid plate's own colour and would not show on it.
        val press = if (highlight && surface == V2ResultSurface.Solid) V2FillIndication(colors.tile3) else LocalIndication.current
        rowModifier = rowModifier
            .clip(shape)
            .clickable(interactionSource = null, indication = press, role = Role.Button, onClick = onClick)
    }
    val plateColor = when (surface) {
        V2ResultSurface.Solid -> if (topHit) colors.tile3 else colors.tile
        V2ResultSurface.Glass -> colors.glass2
    }
    Row(
        modifier = rowModifier.padding(
            start = V2Spacing.resultRowPaddingStart,
            end = V2Spacing.resultRowPaddingEnd,
            top = V2Spacing.resultRowVerticalPadding,
            bottom = V2Spacing.resultRowVerticalPadding,
        ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(V2Spacing.resultRowGap),
    ) {
        Box(
            modifier = Modifier
                .size(V2Spacing.leadingPlate)
                .background(plateColor, RoundedCornerShape(50)),
            contentAlignment = Alignment.Center,
        ) {
            when {
                leading != null -> leading()
                glyph != null -> V2Icon(glyph, V2Spacing.leadingGlyph, colors.text)
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(V2Spacing.hairline),
        ) {
            Text(
                text = title,
                style = if (topHit) typography.titleStrong else typography.title,
                color = colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            ResultSecondLine(kind = kind, subtitle = subtitle)
        }
        when {
            // Buttons take the hint's place: beside them it would squeeze the subtitle, and the
            // search pill already names what Enter opens.
            trailing != null -> trailing()
            // Decorative: its glyph carries no description and the row's second line speaks kind.
            topHit && showHint -> V2KeycapHint()
        }
    }
}

/** The subtitle line under a result title: the kind alone, a subtitle alone, or kind · subtitle. */
@Composable
private fun ResultSecondLine(kind: String?, subtitle: String?) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    when {
        kind != null && subtitle != null -> Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(V2Spacing.stackGap / 2),
        ) {
            Text(
                text = kind,
                style = typography.subtitle,
                color = colors.text2,
                maxLines = 1,
            )
            Text(
                text = "·",
                style = typography.subtitle,
                color = colors.text2,
                maxLines = 1,
            )
            Text(
                text = subtitle,
                style = typography.subtitle,
                color = colors.text2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
        kind != null -> Text(
            text = kind,
            style = typography.subtitle,
            color = colors.text2,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        subtitle != null -> Text(
            text = subtitle,
            style = typography.subtitle,
            color = colors.text2,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** What sits at the end of a settings row. */
enum class V2SettingsTrailing { None, Chevron, Switch, Value, ValueOnly }

/**
 * Draws a disabled component's glyph, title or control at [V2Spacing.disabledAlpha], fading with
 * [enabled] (1f enabled, 0f disabled). Leave a line that says why it is disabled out of it.
 *
 * It takes a layer only while something is dimmed; `alpha()` would hold one on every row.
 */
internal fun Modifier.v2DisabledAlpha(enabled: State<Float>): Modifier = drawWithContent {
    val dimmed = V2Spacing.disabledAlpha + (1f - V2Spacing.disabledAlpha) * enabled.value
    if (dimmed >= 1f) {
        drawContent()
        return@drawWithContent
    }
    drawContext.canvas.saveLayer(size.toRect(), Paint().apply { alpha = dimmed })
    drawContent()
    drawContext.canvas.restore()
}

/**
 * Lets a row's trailing control keep its own height, touch target included, without making the row
 * taller: it reports at most [V2Spacing.pageGlyph], less than a title's line, and is centred on it.
 */
private fun Modifier.v2InsideRowHeight(): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
    val height = minOf(placeable.height, V2Spacing.pageGlyph.roundToPx())
    layout(placeable.width, height) { placeable.place(0, (height - placeable.height) / 2) }
}

/**
 * What every page and sheet row is made of: a leading glyph or icon, a title over a second line,
 * and [end]. With a glyph it is 52, 71 or 90 dp high for one, two or three lines, whatever [end]
 * holds; led by a real icon of [V2Spacing.leadingPlate] it is 60. A title too long for the row wraps
 * once and makes it taller. [modifier] carries the row's click, so its fill covers the padding.
 */
@Composable
internal fun V2RowBody(
    title: String,
    subtitle: String?,
    leading: (@Composable () -> Unit)?,
    leadingSize: Dp,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    titleColor: Color = LauncherTheme.colors.text,
    end: (@Composable RowScope.() -> Unit)? = null,
) {
    val typography = LauncherTheme.typography
    val enabledFraction = rememberV2StateFraction(enabled)
    val isLedByIcon = leading != null && leadingSize > V2Spacing.pageGlyph
    Row(
        modifier = modifier
            .heightIn(min = if (isLedByIcon) V2Spacing.rowHeightWithIcon else V2Spacing.settingsRowHeight)
            .padding(
                horizontal = V2Spacing.pageRowPadding,
                vertical = if (isLedByIcon) IconRowVerticalPadding else V2Spacing.pageRowVerticalPadding,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(V2Spacing.pageRowGap),
    ) {
        if (leading != null) {
            Box(Modifier.size(leadingSize).v2DisabledAlpha(enabledFraction), contentAlignment = Alignment.Center) { leading() }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(V2Spacing.hairline)) {
            Text(
                text = title,
                style = typography.title,
                color = titleColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.v2DisabledAlpha(enabledFraction),
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = typography.subtitle,
                    color = LauncherTheme.colors.text2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (end != null) {
            Row(
                modifier = Modifier.v2InsideRowHeight().v2DisabledAlpha(enabledFraction),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(V2Spacing.pageRowGap),
                content = end,
            )
        }
    }
}

/** Above and below a 40 dp icon: room for two lines of text inside [V2Spacing.rowHeightWithIcon]. */
private val IconRowVerticalPadding = 8.dp

/**
 * A settings row: a leading glyph, a title, a second line, and a chevron, switch or value trailing.
 * It is 52, 71 or 90 dp high for one, two or three lines, whatever trails.
 *
 * - [subtitle] is also where a chosen value goes; [value] is for figures and versions.
 * - [enabled] false dims the glyph, title and control. [subtitle] stays readable, to say why.
 * - [waiting] looks the same but still works: the choice is kept until the setting it waits for is on.
 * - [leadingSize] is [V2Spacing.leadingPlate] for a real app or person icon; the row is then 60 high.
 * - [action] is a control of its own after the trailing part, such as a [V2Stepper] or a remove
 *   button. It never makes the row taller. [actionLeads] puts it before the trailing part, so a
 *   switch keeps its place in the column of switches.
 * - [onLongClick] runs on a hold, with a haptic, on a disabled row too: that is where a hint helps most.
 *   A button in the row keeps its own touches. [onLongClickLabel] says what the hold does.
 *
 * A row that does nothing itself is read as one, and a button in it stays a stop of its own.
 */
@Composable
fun V2SettingsRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: V2SettingsTrailing = V2SettingsTrailing.Chevron,
    value: String? = null,
    checked: Boolean = false,
    onCheckedChange: ((Boolean) -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    titleColor: Color? = null,
    attention: Boolean = false,
    switchState: V2SwitchState? = null,
    enabled: Boolean = true,
    waiting: Boolean = false,
    leadingSize: Dp = V2Spacing.pageGlyph,
    interactionSource: MutableInteractionSource? = null,
    actionLeads: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null,
    action: (@Composable () -> Unit)? = null,
) {
    val colors = LauncherTheme.colors
    val haptic = LocalHapticFeedback.current
    val switchStateText = stringResource(if (checked) R.string.v2_on else R.string.v2_off)
    val isSwitch = trailing == V2SettingsTrailing.Switch
    val onToggle = { next: Boolean ->
        haptic.performV2Haptic(if (next) V2HapticType.ToggleOn else V2HapticType.ToggleOff)
        onCheckedChange?.invoke(next)
        Unit
    }
    // Only a row that answers a tap has a clickable to take the hold as well. On any other the hold goes
    // inside: a disabled clickable takes the touch from whatever is around it.
    val isTapped = enabled && (isSwitch || onClick != null)
    val hold = if (onLongClick == null || isTapped) {
        Modifier
    } else {
        Modifier.v2Hold(onHold = onLongClick).semantics {
            onLongClick(onLongClickLabel) {
                onLongClick()
                true
            }
        }
    }
    val rowModifier = when {
        onLongClick != null && isTapped -> modifier
            .combinedClickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = if (isSwitch) Role.Switch else Role.Button,
                onLongClickLabel = onLongClickLabel,
                // Compose adds the haptic of a long press itself.
                onLongClick = onLongClick,
                onClick = { if (isSwitch) onToggle(!checked) else onClick?.invoke() },
            )
            .then(
                if (isSwitch) {
                    Modifier.semantics {
                        toggleableState = ToggleableState(checked)
                        stateDescription = switchStateText
                    }
                } else {
                    Modifier
                },
            )
        isSwitch -> modifier
            .toggleable(
                value = checked,
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onToggle,
            )
            .semantics { stateDescription = switchStateText }
        onClick != null -> modifier.clickable(
            interactionSource = interactionSource,
            indication = LocalIndication.current,
            enabled = enabled,
            role = Role.Button,
            onClick = onClick,
        )
        else -> modifier.semantics(mergeDescendants = true) { if (!enabled) disabled() }
    }.then(hold)
    val shownValue = value?.takeIf { trailing == V2SettingsTrailing.Value || trailing == V2SettingsTrailing.ValueOnly }
    val hasChevron = onClick != null &&
        (trailing == V2SettingsTrailing.Chevron || (trailing == V2SettingsTrailing.Value && value != null))
    val hasEnd = attention || shownValue != null || hasChevron || trailing == V2SettingsTrailing.Switch || action != null
    V2RowBody(
        title = title,
        subtitle = subtitle,
        leading = leading,
        leadingSize = leadingSize,
        enabled = enabled && !waiting,
        modifier = rowModifier,
        titleColor = titleColor ?: colors.text,
        end = if (!hasEnd) {
            null
        } else {
            {
                if (actionLeads) action?.invoke()
                if (attention) V2AttentionDot()
                if (shownValue != null) {
                    Text(
                        text = shownValue.uppercase(),
                        style = LauncherTheme.typography.accessory,
                        color = colors.text2,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = V2Spacing.settingsValueMaxWidth),
                    )
                }
                if (hasChevron) V2Icon(V2Glyphs.ChevronRight, V2Spacing.leadingGlyph, colors.text3)
                if (trailing == V2SettingsTrailing.Switch) {
                    V2Switch(checked = checked, onCheckedChange = null, state = switchState)
                }
                if (!actionLeads) action?.invoke()
            }
        },
    )
}

@Composable
private fun V2AttentionDot() {
    val label = stringResource(R.string.v2_needs_attention)
    Box(
        Modifier
            .size(V2Spacing.attentionDot)
            .background(LauncherTheme.colors.inverse, LauncherTheme.shapes.pill)
            .clearAndSetSemantics { contentDescription = label },
    )
}

/** One card of settings rows on a page, corner 16, as wide as the page. */
@Composable
fun V2SettingsGroupCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(LauncherTheme.shapes.group)
            .background(LauncherTheme.colors.tile),
        content = content,
    )
}

/**
 * One row's part of a [V2SettingsGroupCard] whose rows a lazy list draws, since such a list cannot wrap
 * them in one card: the card's corners on the first and last, and the cut above every other.
 */
@Composable
fun V2SettingsGroupPart(
    isFirst: Boolean,
    isLast: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(LauncherTheme.shapes.group.part(isFirst = isFirst, isLast = isLast))
            .background(LauncherTheme.colors.tile),
    ) {
        if (!isFirst) V2SettingsDivider()
        content()
    }
}

private val ZeroCorner = CornerSize(0)

/** The corners a row of a card keeps: the top ones on the first row, the bottom ones on the last. */
private fun CornerBasedShape.part(isFirst: Boolean, isLast: Boolean): CornerBasedShape = copy(
    topStart = if (isFirst) topStart else ZeroCorner,
    topEnd = if (isFirst) topEnd else ZeroCorner,
    bottomStart = if (isLast) bottomStart else ZeroCorner,
    bottomEnd = if (isLast) bottomEnd else ZeroCorner,
)

/** The thin cut between two rows of a [V2SettingsGroupCard], where the page ground shows through. */
@Composable
fun V2SettingsDivider(
    modifier: Modifier = Modifier,
    startIndent: Dp = 0.dp,
) {
    Box(
        modifier
            .fillMaxWidth()
            .padding(start = startIndent)
            .height(V2Spacing.hairline)
            .background(LauncherTheme.colors.bg),
    )
}

/** A long-press menu item pill, 52 high, glass with an optional note. */
@Composable
fun V2MenuItemPill(
    label: String,
    modifier: Modifier = Modifier,
    note: String? = null,
    highlighted: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
    leadingSize: Dp = V2Spacing.leadingGlyph,
    onClick: () -> Unit = {},
) {
    val colors = LauncherTheme.colors
    val shapes = LauncherTheme.shapes
    val typography = LauncherTheme.typography
    val shape = shapes.pill
    val isLauncher = LauncherTheme.isLauncher
    var pillModifier = modifier
        .heightIn(min = V2Spacing.menuItemHeight)
        .v2PressScale()
        .clip(shape)
    pillModifier = if (isLauncher) {
        pillModifier
            .background(if (highlighted) colors.glass2 else colors.glass, shape)
            .border(V2Spacing.hairline, colors.glassLine, shape)
    } else {
        pillModifier.background(if (highlighted) colors.tile2 else colors.tile, shape)
    }
    Row(
        modifier = pillModifier
            .clickable(interactionSource = null, indication = V2FocusRing, role = Role.Button, onClick = onClick)
            .padding(horizontal = V2Spacing.menuItemPaddingHorizontal),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(V2Spacing.menuItemGap),
    ) {
        if (leading != null) {
            Box(Modifier.size(leadingSize), contentAlignment = Alignment.Center) { leading() }
        }
        Text(
            text = label,
            style = if (highlighted) typography.menuItemStrong else typography.menuItem,
            color = colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (note != null) {
            Text(
                text = note.uppercase(),
                style = typography.accessory,
                color = colors.text2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = V2Spacing.menuItemNoteMaxWidth),
            )
        }
    }
}

/**
 * State for [V2SegmentedControl]'s sliding selected pill. The pill follows the selected option
 * with a spring, and every value is read in a draw lambda so sliding never recomposes. A resize
 * keeps the pill on its option without sliding.
 */
@Stable
class V2SegmentedState {
    /** Where the pill is, counted in options from the start: 0.5 is halfway between the first two. */
    private val position = Animatable(0f)
    private var isPlaced = false
    private val optionWidth = mutableFloatStateOf(0f)

    /** Current pill offset from the start of the track in pixels; for tests and draw lambdas. */
    val pillLeftPx: Float get() = position.value * optionWidth.floatValue

    /** Current pill width in pixels; for tests and draw lambdas. */
    val pillWidthPx: Float get() = optionWidth.floatValue

    internal fun measured(optionWidthPx: Float) {
        optionWidth.floatValue = optionWidthPx
    }

    internal suspend fun moveTo(index: Int, disabled: Boolean) {
        val target = index.toFloat()
        if (disabled || !isPlaced) {
            isPlaced = true
            position.snapTo(target)
        } else {
            position.animateTo(target, V2Motion.settle())
        }
    }
}

/**
 * Lays the options out at one width: an equal share of the track where there is one to fill, and
 * otherwise the widest label's own. Only a compact control can scroll, once its share is too narrow.
 */
private class SegmentMeasurePolicy(private val state: V2SegmentedState) : MeasurePolicy {
    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val height = constraints.maxHeight
        if (measurables.isEmpty()) return layout(constraints.minWidth, height) {}
        val share = constraints.minWidth / measurables.size.toFloat()
        val optionWidth = if (constraints.hasBoundedWidth) {
            constraints.maxWidth / measurables.size.toFloat()
        } else {
            val widest = measurables.maxOf { option -> option.maxIntrinsicWidth(height) }
            if (share >= widest) share else widest + 2 * SegmentSparePadding.toPx()
        }
        state.measured(optionWidth)
        val edges = List(measurables.size + 1) { index -> (index * optionWidth).roundToInt() }
        val placeables = measurables.mapIndexed { index, option ->
            option.measure(Constraints.fixed(edges[index + 1] - edges[index], height))
        }
        return layout(edges.last(), height) {
            placeables.forEachIndexed { index, placeable -> placeable.placeRelative(edges[index], 0) }
        }
    }
}

/** The least a label keeps clear of its segment's sides; it gets the rest where there is room. */
private val SegmentMinPadding = 4.dp
private val SegmentSparePadding = V2Spacing.segmentedOptionPaddingHorizontal - SegmentMinPadding

/**
 * A segmented control: one of a few, always in view. 44 high on a page, or 32 with [compact].
 * Options are equally wide, and each label takes the pill's ink exactly where the pill covers it.
 *
 * Set [onCard] inside a card, whose colour the page's track shares. [enabled] false dims it and
 * stops it answering; [waiting] only dims it, for a choice that counts once another setting is on.
 */
@Composable
fun V2SegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    state: V2SegmentedState? = null,
    enabled: Boolean = true,
    waiting: Boolean = false,
    onCard: Boolean = false,
) {
    val colors = LauncherTheme.colors
    val shapes = LauncherTheme.shapes
    val typography = LauncherTheme.typography
    val shape = shapes.pill
    val disabled = rememberAnimationsDisabled()
    val haptic = LocalHapticFeedback.current
    val enabledFraction = rememberV2StateFraction(enabled && !waiting)
    val segmentState = state ?: remember { V2SegmentedState() }
    val visualHeight = if (compact) V2Spacing.segmentedCompactHeight else V2Spacing.segmentedVisualHeight
    val optionHeight = if (compact) V2Spacing.segmentedCompactOptionHeight else V2Spacing.segmentedOptionHeight
    val trackColor = when {
        onCard -> colors.tile2
        compact -> colors.glass2
        else -> colors.tile
    }
    val hasSelection = selectedIndex in options.indices
    LaunchedEffect(segmentState, selectedIndex, disabled) {
        if (hasSelection) segmentState.moveTo(selectedIndex, disabled)
    }
    val measurePolicy = remember(segmentState) { SegmentMeasurePolicy(segmentState) }
    Box(
        modifier = modifier.heightIn(min = V2Spacing.touchTarget),
        contentAlignment = Alignment.Center,
        // A compact control shares out the width its caller gave it.
        propagateMinConstraints = true,
    ) {
        Box(
            Modifier
                .matchParentSize()
                // Its own height even in a row lower than the touch target.
                .wrapContentHeight(unbounded = true)
                .height(visualHeight)
                .clip(shape)
                .background(trackColor, shape),
        )
        var rowModifier = Modifier
            .height(V2Spacing.touchTarget)
            .padding(horizontal = if (compact) V2Spacing.segmentedCompactTrackPadding else V2Spacing.segmentedTrackPadding)
            .selectableGroup()
        rowModifier = if (compact) {
            rowModifier.horizontalScroll(rememberScrollState())
        } else {
            rowModifier.fillMaxWidth()
        }
        Layout(
            measurePolicy = measurePolicy,
            modifier = rowModifier
                .v2DisabledAlpha(enabledFraction)
                .drawBehind {
                    val pillWidth = segmentState.pillWidthPx
                    if (!hasSelection || pillWidth <= 0f) return@drawBehind
                    val pillHeight = optionHeight.toPx()
                    val fromStart = segmentState.pillLeftPx
                    drawRoundRect(
                        color = colors.inverse,
                        topLeft = Offset(
                            x = if (layoutDirection == LayoutDirection.Ltr) fromStart else size.width - fromStart - pillWidth,
                            y = (size.height - pillHeight) / 2f,
                        ),
                        size = Size(pillWidth, pillHeight),
                        cornerRadius = CornerRadius(pillHeight / 2f),
                    )
                },
            content = {
                options.forEachIndexed { index, option ->
                    val selected = index == selectedIndex
                    Box(
                        modifier = Modifier
                            .clip(shape)
                            // No press of its own: the pill sliding over is the answer.
                            .selectable(
                                selected = selected,
                                interactionSource = null,
                                indication = V2FocusRing,
                                enabled = enabled,
                                role = Role.Tab,
                                onClick = {
                                    if (!selected) haptic.performV2Haptic(V2HapticType.Tick)
                                    onSelect(index)
                                },
                            )
                            .padding(
                                horizontal = SegmentMinPadding,
                                vertical = V2Spacing.segmentedOptionPaddingVertical,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        V2TwoInkText(
                            text = option,
                            style = when {
                                compact && selected -> typography.compactOptionSelected
                                compact -> typography.compactOption
                                selected -> typography.optionSelected
                                else -> typography.option
                            },
                            ink = colors.onInverse,
                            rest = colors.text2,
                            inkSpan = {
                                val pillWidth = segmentState.pillWidthPx
                                if (!hasSelection || pillWidth <= 0f) {
                                    0f..0f
                                } else {
                                    // The label is centred in its segment, which is as wide as the pill.
                                    val fromSegment = segmentState.pillLeftPx - index * pillWidth
                                    val pillLeft = if (layoutDirection == LayoutDirection.Ltr) fromSegment else -fromSegment
                                    val start = pillLeft - (pillWidth - size.width) / 2f
                                    start..start + pillWidth
                                }
                            },
                        )
                    }
                }
            },
        )
    }
}

/**
 * A settings row with a dot slider on a line of its own, so neither the title nor [subtitle] is cut
 * to make room for it, and the mono value at the title's end. [steps] is the number of dots.
 *
 * [enabled] false dims it, all but [subtitle], and stops it answering. [titleModifier] goes on the
 * title's line, which a screen reader stops on apart from the slider.
 */
@Composable
fun V2DotSliderRow(
    title: String,
    valueLabel: String,
    value: Float,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    steps: Int = 13,
    leading: (@Composable () -> Unit)? = null,
    onValueChange: ((Float) -> Unit)? = null,
    onValueChangeFinished: ((Float) -> Unit)? = null,
    sliderDescription: String? = null,
    sliderStateDescription: String? = null,
    enabled: Boolean = true,
    titleModifier: Modifier = Modifier,
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val enabledFraction = rememberV2StateFraction(enabled)
    Row(
        // Nothing under the slider: its touch target already leaves the dots clear of the edge.
        modifier = modifier.padding(
            start = V2Spacing.pageRowPadding,
            end = V2Spacing.pageRowPadding,
            top = V2Spacing.pageRowVerticalPadding,
        ),
        horizontalArrangement = Arrangement.spacedBy(V2Spacing.pageRowGap),
    ) {
        if (leading != null) {
            Box(Modifier.size(V2Spacing.pageGlyph).v2DisabledAlpha(enabledFraction), contentAlignment = Alignment.Center) { leading() }
        }
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = titleModifier.v2DisabledAlpha(enabledFraction),
                horizontalArrangement = Arrangement.spacedBy(V2Spacing.pageRowGap),
            ) {
                Text(
                    text = title,
                    style = typography.title,
                    color = colors.text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).alignByBaseline(),
                )
                Text(
                    text = valueLabel.uppercase(),
                    style = typography.accessory,
                    color = colors.text2,
                    maxLines = 1,
                    modifier = Modifier.alignByBaseline(),
                )
            }
            if (subtitle != null) {
                Spacer(Modifier.height(V2Spacing.hairline))
                Text(subtitle, style = typography.subtitle, color = colors.text2, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            V2DotSlider(
                value = value,
                steps = steps,
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished,
                sliderDescription = sliderDescription ?: title,
                sliderStateDescription = sliderStateDescription,
                enabled = enabled,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Preview(name = "Rows / dark", widthDp = 412, heightDp = 420)
@Composable
private fun RowsDarkPreview() {
    NLauncherTheme(ThemeSpec(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
        Column(Modifier.background(LauncherTheme.colors.bg).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            V2ResultRow(
                title = "Chromecast",
                subtitle = "Connected devices",
                kind = "Setting",
                glyph = V2Glyphs.Chromecast,
                modifier = Modifier.fillMaxWidth(),
            )
            V2ResultRow(
                title = "Chrome",
                kind = "Open",
                topHit = true,
                glyph = V2Glyphs.Chrome,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                V2Switch(checked = false, onCheckedChange = {})
                V2Switch(checked = true, onCheckedChange = {})
            }
            V2MenuItemPill(
                label = "Navigate to Studio",
                note = "8 min",
                highlighted = true,
                leading = { V2Icon(V2Glyphs.Tag, 20.dp, LauncherTheme.colors.text) },
                modifier = Modifier.width(300.dp),
            )
        }
    }
}

@Preview(name = "Rows / page", widthDp = 412, heightDp = 360)
@Composable
private fun RowsPagePreview() {
    NLauncherTheme(ThemeSpec(mode = ThemeMode.Light), surface = V2Surface.Page) {
        Column(Modifier.background(LauncherTheme.colors.bg).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            V2SettingsGroupCard(Modifier.fillMaxWidth()) {
                V2SettingsRow(
                    title = "Appearance",
                    subtitle = "Theme, type, icon shape",
                    leading = { V2Icon(V2Glyphs.Palette, 22.dp, LauncherTheme.colors.text) },
                )
                V2SettingsDivider()
                V2SettingsRow(
                    title = "Appearance",
                    subtitle = "Palette, type, icon shape",
                    trailing = V2SettingsTrailing.Switch,
                    checked = true,
                    onCheckedChange = {},
                    leading = { V2Icon(V2Glyphs.Palette, 22.dp, LauncherTheme.colors.text) },
                )
                V2SettingsDivider()
                V2SettingsRow(
                    title = "Appearance",
                    subtitle = "Palette, type, icon shape",
                    trailing = V2SettingsTrailing.Value,
                    value = "Dark",
                    leading = { V2Icon(V2Glyphs.Palette, 22.dp, LauncherTheme.colors.text) },
                )
            }
            V2PageCard(Modifier.fillMaxWidth()) {
                Text("Page card", style = LauncherTheme.typography.title, color = LauncherTheme.colors.text)
            }
            V2SegmentedControl(
                options = listOf("Light", "Dark", "System"),
                selectedIndex = 0,
                onSelect = {},
                modifier = Modifier.fillMaxWidth(),
            )
            V2DotSliderRow(
                title = "Corner radius",
                valueLabel = "24 DP",
                value = 10f / 13f,
                leading = { V2Icon(V2Glyphs.Settings, 22.dp, LauncherTheme.colors.text) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
