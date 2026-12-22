package com.vijayabaskar.nlauncher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.text
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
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
    if (onClick != null) rowModifier = rowModifier.clip(shape).clickable(role = Role.Button, onClick = onClick)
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
 * One page opening's row enter indices. Rows ask it for an index once when composed, so the
 * capped stagger from [v2ListEnter] plays once on page open and never again on recomposition.
 */
@Stable
class V2ListEnterGroup {
    private var next = 0
    internal fun nextIndex(): Int = next++
}

val LocalV2ListEnterGroup = staticCompositionLocalOf<V2ListEnterGroup?> { null }

/** This row's stable enter index, or -1 outside a [LocalV2ListEnterGroup]. */
@Composable
fun rememberV2ListEnterIndex(): Int {
    val group = LocalV2ListEnterGroup.current ?: return -1
    return remember { group.nextIndex() }
}

/** Applies [v2ListEnter] at [index] when the row belongs to a settings page group. */
@Composable
fun Modifier.v2SettingsEnter(index: Int): Modifier =
    if (index >= 0) v2ListEnter(index = index) else this

/** A settings row, 64 high, with a leading glyph and a chevron, switch or value trailing. */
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
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val enterIndex = rememberV2ListEnterIndex()
    val switchStateText = stringResource(if (checked) R.string.v2_on else R.string.v2_off)
    val attentionLabel = stringResource(R.string.v2_needs_attention)
    var rowModifier = modifier
        .v2SettingsEnter(enterIndex)
        .heightIn(min = V2Spacing.settingsRowHeight)
    if (trailing == V2SettingsTrailing.Switch) {
        rowModifier = rowModifier
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange ?: {},
            )
            .semantics { stateDescription = switchStateText }
    } else if (onClick != null) {
        rowModifier = rowModifier.clickable(role = Role.Button, onClick = onClick)
    }
    Row(
        modifier = rowModifier.padding(
            horizontal = V2Spacing.pageRowPadding,
            vertical = V2Spacing.pageRowVerticalPadding,
        ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(V2Spacing.pageRowGap),
    ) {
        if (leading != null) {
            Box(Modifier.size(V2Spacing.pageGlyph), contentAlignment = Alignment.Center) { leading() }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(V2Spacing.hairline)) {
            Text(
                text = title,
                style = typography.title,
                color = titleColor ?: colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = typography.subtitle,
                    color = colors.text2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (attention) {
            Box(
                Modifier
                    .size(V2Spacing.attentionDot)
                    .background(colors.inverse, LauncherTheme.shapes.pill)
                    .clearAndSetSemantics { contentDescription = attentionLabel },
            )
        }
        when (trailing) {
            V2SettingsTrailing.None -> Unit
            V2SettingsTrailing.Chevron -> if (onClick != null) {
                V2Icon(V2Glyphs.ChevronRight, V2Spacing.leadingGlyph, colors.text3)
            }
            V2SettingsTrailing.Switch -> V2Switch(
                checked = checked,
                onCheckedChange = null,
                state = switchState,
            )
            V2SettingsTrailing.Value -> if (value != null) Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(V2Spacing.pageRowGap),
            ) {
                Text(
                    text = value.uppercase(),
                    style = typography.accessory,
                    color = colors.text2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = V2Spacing.settingsValueMaxWidth),
                )
                if (onClick != null) {
                    V2Icon(V2Glyphs.ChevronRight, V2Spacing.leadingGlyph, colors.text3)
                }
            }
            V2SettingsTrailing.ValueOnly -> if (value != null) {
                Text(
                    text = value.uppercase(),
                    style = typography.accessory,
                    color = colors.text2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = V2Spacing.settingsValueMaxWidth),
                )
            }
        }
    }
}

/** A solid v2-tile settings group card, corner 24. */
@Composable
fun V2SettingsGroupCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .clip(LauncherTheme.shapes.group)
            .background(LauncherTheme.colors.tile),
        content = content,
    )
}

/** The hairline between settings rows: starts where the row text starts (54 dp in by default). */
@Composable
fun V2SettingsDivider(
    modifier: Modifier = Modifier,
    startIndent: Dp = V2Spacing.settingsDividerInset,
) {
    Box(
        modifier
            .fillMaxWidth()
            .padding(start = startIndent)
            .height(V2Spacing.hairline)
            .background(LauncherTheme.colors.line),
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
 * with a spring, and every value is read in a draw lambda so sliding never recomposes.
 */
@Stable
class V2SegmentedState {
    internal val left = Animatable(0f)
    internal val width = Animatable(0f)
    private var placed = false

    /** Current pill left in pixels; for tests and draw lambdas. */
    val pillLeftPx: Float get() = left.value

    /** Current pill width in pixels; for tests and draw lambdas. */
    val pillWidthPx: Float get() = width.value

    internal suspend fun place(x: Float, w: Float, disabled: Boolean) {
        if (!placed) {
            placed = true
            left.snapTo(x)
            width.snapTo(w)
            return
        }
        if (disabled) {
            left.snapTo(x)
            width.snapTo(w)
            return
        }
        kotlinx.coroutines.coroutineScope {
            launch { left.animateTo(x, V2Motion.smallStateSpring) }
            launch { width.animateTo(w, V2Motion.smallStateSpring) }
        }
    }
}

/** A segmented control: the 44 high page switch or the 32 high compact profile switch. */
@Composable
fun V2SegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    state: V2SegmentedState? = null,
) {
    val colors = LauncherTheme.colors
    val shapes = LauncherTheme.shapes
    val typography = LauncherTheme.typography
    val shape = shapes.pill
    val disabled = rememberAnimationsDisabled()
    val segmentState = state ?: remember { V2SegmentedState() }
    val visualHeight = if (compact) V2Spacing.segmentedCompactHeight else V2Spacing.segmentedVisualHeight
    val optionHeight = if (compact) V2Spacing.segmentedCompactOptionHeight else V2Spacing.segmentedOptionHeight
    val trackColor = if (compact) colors.glass2 else colors.tile
    val positions = remember { mutableStateMapOf<Int, Pair<Float, Float>>() }
    val target = positions[selectedIndex]
    LaunchedEffect(target, disabled) {
        target?.let { (x, w) -> segmentState.place(x, w, disabled) }
    }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val optionHeightPx = with(density) { optionHeight.toPx() }
    Box(
        modifier = modifier.heightIn(min = V2Spacing.touchTarget),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .matchParentSize()
                .padding(vertical = (V2Spacing.touchTarget - visualHeight) / 2)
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
        Row(
            modifier = rowModifier.drawBehind {
                    val widthPx = segmentState.pillWidthPx
                    if (widthPx > 0f) {
                        val top = (size.height - optionHeightPx) / 2f
                        drawRoundRect(
                            color = colors.inverse,
                            topLeft = Offset(segmentState.pillLeftPx, top),
                            size = Size(widthPx, optionHeightPx),
                            cornerRadius = CornerRadius(optionHeightPx / 2f),
                        )
                    }
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            options.forEachIndexed { index, option ->
                val selected = index == selectedIndex
                val optionModifier = if (compact) Modifier else Modifier.weight(1f)
                Box(
                    modifier = optionModifier
                        .fillMaxHeight()
                        .onGloballyPositioned { coordinates ->
                            val bounds = coordinates.boundsInParent()
                            positions[index] = bounds.left to bounds.width
                        }
                        .clip(shape)
                        // No press of its own: the pill sliding over is the answer.
                        .selectable(
                            selected = selected,
                            interactionSource = null,
                            indication = V2FocusRing,
                            role = Role.Tab,
                            onClick = { onSelect(index) },
                        )
                        .padding(
                            horizontal = V2Spacing.segmentedOptionPaddingHorizontal,
                            vertical = V2Spacing.segmentedOptionPaddingVertical,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = option,
                        style = when {
                            compact && selected -> typography.compactOptionSelected
                            compact -> typography.compactOption
                            selected -> typography.optionSelected
                            else -> typography.option
                        },
                        color = if (selected) colors.onInverse else colors.text2,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** A settings row carrying a dot slider and its mono value. */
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
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val enterIndex = rememberV2ListEnterIndex()
    Row(
        modifier = modifier
            .v2SettingsEnter(enterIndex)
            .heightIn(min = V2Spacing.settingsRowHeight)
            .padding(horizontal = V2Spacing.pageRowPadding, vertical = V2Spacing.pageRowVerticalPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(V2Spacing.pageRowGap),
    ) {
        if (leading != null) {
            Box(Modifier.size(V2Spacing.pageGlyph), contentAlignment = Alignment.Center) { leading() }
        }
        if (subtitle != null) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(V2Spacing.hairline)) {
                Text(title, style = typography.title, color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = typography.subtitle, color = colors.text2, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        } else {
            Text(
                text = title,
                style = typography.title,
                color = colors.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        V2DotSlider(
            value = value,
            steps = steps,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            sliderDescription = sliderDescription ?: title,
            sliderStateDescription = sliderStateDescription,
            modifier = Modifier.width(V2Spacing.sliderWidth),
        )
        Text(
            text = valueLabel.uppercase(),
            style = typography.accessory,
            color = colors.text2,
            maxLines = 1,
            textAlign = TextAlign.End,
            modifier = Modifier.width(V2Spacing.sliderValueWidth),
        )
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
