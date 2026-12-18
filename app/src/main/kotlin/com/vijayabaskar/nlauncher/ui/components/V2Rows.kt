package com.vijayabaskar.nlauncher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.settings.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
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
    onClick: (() -> Unit)? = null,
) {
    val colors = LauncherTheme.colors
    val shapes = LauncherTheme.shapes
    val typography = LauncherTheme.typography
    val shape = shapes.row
    var rowModifier = modifier
        .height(V2Spacing.resultRowHeight)
        .clip(shape)
    if (highlight) {
        when (surface) {
            V2ResultSurface.Solid -> rowModifier = rowModifier.background(colors.tile2, shape)
            V2ResultSurface.Glass -> rowModifier = rowModifier
                .background(colors.glass, shape)
                .border(1.dp, colors.glassLine, shape)
        }
    }
    if (onClick != null) rowModifier = rowModifier.v2PressScale().clickable(role = Role.Button, onClick = onClick)
    val plateColor = when (surface) {
        V2ResultSurface.Solid -> if (topHit) colors.tile3 else colors.tile
        V2ResultSurface.Glass -> colors.glass2
    }
    Row(
        modifier = rowModifier.padding(start = 8.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(V2Spacing.leadingPlate)
                .background(plateColor, RoundedCornerShape(50)),
            contentAlignment = Alignment.Center,
        ) {
            when {
                leading != null -> leading()
                glyph != null -> V2Icon(glyph, 20.dp, colors.text)
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                text = title,
                style = if (topHit) typography.titleStrong else typography.title,
                color = colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            ResultSecondLine(
                kind = kind,
                subtitle = subtitle,
                // The keycap already speaks the top hit's kind; its second line is visual only.
                quietKind = topHit,
            )
        }
        if (topHit && showHint) {
            // The keycap stands in for the kind, so it carries the kind for screen readers. It pops
            // when this row becomes the best match.
            Box(modifier = Modifier.v2PopOnChange(key = title)) {
                V2KeycapHint(
                    modifier = if (kind != null) {
                        Modifier.clearAndSetSemantics { text = AnnotatedString(kind) }
                    } else {
                        Modifier
                    },
                )
            }
        }
    }
}

/** The subtitle line under a result title: the kind alone, a subtitle alone, or kind · subtitle. */
@Composable
private fun ResultSecondLine(kind: String?, subtitle: String?, quietKind: Boolean = false) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val kindModifier = if (quietKind) Modifier.clearAndSetSemantics {} else Modifier
    when {
        kind != null && subtitle != null -> Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = kind,
                style = typography.subtitle,
                color = colors.text2,
                maxLines = 1,
                modifier = kindModifier,
            )
            Text(
                text = "·",
                style = typography.subtitle,
                color = colors.text2,
                maxLines = 1,
                modifier = Modifier.clearAndSetSemantics {},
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
            modifier = kindModifier,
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
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    var rowModifier = modifier.height(V2Spacing.settingsRowHeight)
    if (trailing == V2SettingsTrailing.Switch) {
        rowModifier = rowModifier.toggleable(
            value = checked,
            role = Role.Switch,
            onValueChange = onCheckedChange ?: {},
        )
    } else if (onClick != null) {
        rowModifier = rowModifier.clickable(role = Role.Button, onClick = onClick)
    }
    Row(
        modifier = rowModifier.padding(horizontal = V2Spacing.pageRowPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(V2Spacing.pageRowGap),
    ) {
        if (leading != null) {
            Box(Modifier.size(V2Spacing.pageGlyph), contentAlignment = Alignment.Center) { leading() }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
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
                    .size(8.dp)
                    .background(colors.accent, LauncherTheme.shapes.pill),
            )
        }
        when (trailing) {
            V2SettingsTrailing.None -> Unit
            V2SettingsTrailing.Chevron -> V2Icon(V2Glyphs.ChevronRight, 20.dp, colors.text3)
            V2SettingsTrailing.Switch -> V2Switch(
                checked = checked,
                onCheckedChange = null,
            )
            V2SettingsTrailing.Value -> Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(V2Spacing.pageRowGap),
            ) {
                if (value != null) {
                    Text(
                        text = value.uppercase(),
                        style = typography.accessory,
                        color = colors.text2,
                        maxLines = 1,
                    )
                }
                V2Icon(V2Glyphs.ChevronRight, 20.dp, colors.text3)
            }
            V2SettingsTrailing.ValueOnly -> if (value != null) {
                Text(
                    text = value.uppercase(),
                    style = typography.accessory,
                    color = colors.text2,
                    maxLines = 1,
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
    leadingSize: Dp = 20.dp,
    onClick: () -> Unit = {},
) {
    val colors = LauncherTheme.colors
    val shapes = LauncherTheme.shapes
    val typography = LauncherTheme.typography
    val shape = shapes.pill
    Row(
        modifier = modifier
            .height(V2Spacing.menuItemHeight)
            .clip(shape)
            .background(if (highlighted) colors.glass2 else colors.glass, shape)
            .border(1.dp, colors.glassLine, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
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
            )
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
) {
    val colors = LauncherTheme.colors
    val shapes = LauncherTheme.shapes
    val typography = LauncherTheme.typography
    val shape = shapes.pill
    if (compact) {
        Row(
            modifier = modifier
                .height(32.dp)
                .background(colors.glass2, shape)
                .padding(3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            options.forEachIndexed { index, option ->
                val selected = index == selectedIndex
                Box(
                    modifier = Modifier
                        .height(26.dp)
                        .clip(shape)
                        .then(if (selected) Modifier.background(colors.inverse) else Modifier)
                        .clickable(role = Role.Tab, onClick = { onSelect(index) })
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = option,
                        style = if (selected) typography.compactOptionSelected else typography.compactOption,
                        color = if (selected) colors.onInverse else colors.text2,
                        maxLines = 1,
                    )
                }
            }
        }
    } else {
        Row(
            modifier = modifier
                .height(44.dp)
                .background(colors.tile, shape)
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            options.forEachIndexed { index, option ->
                val selected = index == selectedIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .clip(shape)
                        .then(if (selected) Modifier.background(colors.inverse) else Modifier)
                        .clickable(role = Role.Tab, onClick = { onSelect(index) }),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = option,
                        style = if (selected) typography.optionSelected else typography.option,
                        color = if (selected) colors.onInverse else colors.text2,
                        maxLines = 1,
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
    Row(
        modifier = modifier.height(V2Spacing.settingsRowHeight).padding(horizontal = V2Spacing.pageRowPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(V2Spacing.pageRowGap),
    ) {
        if (leading != null) {
            Box(Modifier.size(V2Spacing.pageGlyph), contentAlignment = Alignment.Center) { leading() }
        }
        if (subtitle != null) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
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
            sliderDescription = sliderDescription,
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
    NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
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
    NLauncherTheme(ThemeSettings(mode = ThemeMode.Light), surface = V2Surface.Page) {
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
