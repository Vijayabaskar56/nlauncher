package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.glass

internal val RowVerticalPadding = 10.dp
internal val SectionSpacing = 24.dp
internal val SettingsRowMinHeight = 56.dp
private val DescriptionSpacing = 2.dp
private val ChoiceSpacing = 8.dp
private val ChevronSize = 20.dp
private val TitleStartPadding = 24.dp
private val TitleBottomPadding = 8.dp
private val DividerStartInset = 16.dp
private val DividerThickness = 1.dp
private val AttentionDotSize = 8.dp
private val AttentionDotGap = 8.dp
private val DialogTonalElevation = 0.dp
private const val DISABLED_ALPHA = 0.38f

@Composable
internal fun SettingsTopBar(title: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LauncherTheme.colors
    val metrics = LauncherTheme.metrics
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = metrics.searchFieldHeight)
                .padding(horizontal = metrics.screenEdgePadding - metrics.rowHorizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = SettingsIcons.Back,
                    contentDescription = stringResource(R.string.settings_back),
                    tint = colors.text,
                )
            }
        }
        Text(
            text = title,
            style = LauncherTheme.typography.pageTitle,
            color = colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = TitleStartPadding,
                    end = metrics.screenEdgePadding,
                    bottom = TitleBottomPadding,
                )
                .semantics { heading() },
        )
    }
}

/** A titled group of rows on one card, the way a preferences pane groups related settings. */
@Composable
internal fun SettingsSection(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val metrics = LauncherTheme.metrics
    Column(modifier = modifier.fillMaxWidth().padding(horizontal = metrics.screenEdgePadding)) {
        Text(
            text = title.uppercase(),
            style = LauncherTheme.typography.section,
            color = LauncherTheme.colors.textTertiary,
            modifier = Modifier
                .heightIn(min = metrics.sectionHeaderHeight)
                .padding(horizontal = metrics.rowHorizontalPadding)
                .semantics { heading() },
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(LauncherTheme.shapes.panel)
                .background(LauncherTheme.colors.backgroundSecondary),
            content = content,
        )
    }
}

@Composable
internal fun SettingsDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = DividerStartInset),
        thickness = DividerThickness,
        color = LauncherTheme.colors.separator,
    )
}

/** Label and optional one-line description. Everything a row shows on its leading side. */
@Composable
internal fun RowLabel(label: String, description: String?, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val colors = LauncherTheme.colors
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(DescriptionSpacing)) {
        Text(
            text = label,
            style = LauncherTheme.typography.title,
            color = if (enabled) colors.text else colors.textTertiary,
        )
        if (description != null) {
            Text(
                text = description,
                style = LauncherTheme.typography.subtitle,
                color = if (enabled) colors.textSecondary else colors.textTertiary,
            )
        }
    }
}

private fun Modifier.rowPadding(horizontal: Dp): Modifier =
    this.padding(horizontal = horizontal, vertical = RowVerticalPadding)

@Composable
private fun Modifier.settingsRow(): Modifier = this
    .fillMaxWidth()
    .heightIn(min = SettingsRowMinHeight)
    .rowPadding(LauncherTheme.metrics.rowHorizontalPadding)

/** A row that opens something: another page, or a dialog. */
@Composable
internal fun NavigationRow(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
    leading: (@Composable () -> Unit)? = null,
    showChevron: Boolean = true,
    labelColor: Color? = null,
    needsAttention: Boolean = false,
) {
    Row(
        modifier = modifier
            .clickable(role = Role.Button, onClick = onClick)
            .settingsRow(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(modifier = Modifier.width(LauncherTheme.metrics.rowIconGap))
        }
        if (labelColor == null) {
            RowLabel(label = label, description = description, modifier = Modifier.weight(1f))
        } else {
            Text(
                text = label,
                style = LauncherTheme.typography.title,
                color = labelColor,
                modifier = Modifier.weight(1f),
            )
        }
        if (needsAttention) {
            Box(
                modifier = Modifier
                    .size(AttentionDotSize)
                    .clip(LauncherTheme.shapes.pill)
                    .background(LauncherTheme.colors.accent),
            )
            if (showChevron) Spacer(modifier = Modifier.width(AttentionDotGap))
        }
        if (showChevron) {
            Icon(
                imageVector = SettingsIcons.Chevron,
                contentDescription = null,
                tint = LauncherTheme.colors.textTertiary,
                modifier = Modifier.size(ChevronSize),
            )
        }
    }
}

@Composable
internal fun SwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
) {
    val colors = LauncherTheme.colors
    Row(
        modifier = modifier
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .settingsRow(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowLabel(label = label, description = description, modifier = Modifier.weight(1f))
        Spacer(modifier = Modifier.width(LauncherTheme.metrics.rowIconGap))
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.onInverse,
                checkedTrackColor = colors.inverse,
                checkedBorderColor = Color.Transparent,
                uncheckedThumbColor = colors.textTertiary,
                uncheckedTrackColor = colors.surfaceVariant,
                uncheckedBorderColor = Color.Transparent,
            ),
        )
    }
}

@Composable
internal fun RadioRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
) {
    Row(
        modifier = modifier
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .settingsRow(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            colors = RadioButtonDefaults.colors(
                selectedColor = LauncherTheme.colors.inverse,
                unselectedColor = LauncherTheme.colors.textTertiary,
            ),
        )
        Spacer(modifier = Modifier.width(LauncherTheme.metrics.rowIconGap))
        RowLabel(label = label, description = description, modifier = Modifier.weight(1f))
    }
}

/** A setting with a few named values, shown as one segmented control under its label. */
@Composable
internal fun <T> ChoiceRow(
    label: String,
    options: List<T>,
    selected: T,
    optionLabel: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LauncherTheme.colors
    val pillShape = LauncherTheme.shapes.pill
    val segmentColors = SegmentedButtonDefaults.colors(
        activeContainerColor = colors.inverse,
        activeContentColor = colors.onInverse,
        activeBorderColor = Color.Transparent,
        inactiveContainerColor = colors.surfaceVariant,
        inactiveContentColor = colors.textSecondary,
        inactiveBorderColor = Color.Transparent,
    )
    Column(
        modifier = modifier.settingsRow(),
        verticalArrangement = Arrangement.spacedBy(ChoiceSpacing),
    ) {
        // The segmented row already announces each option and its state, so the label is read with the group.
        RowLabel(label = label, description = null, modifier = Modifier.clearAndSetSemantics {})
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = label },
            space = ChoiceSpacing,
        ) {
            options.forEachIndexed { index, option ->
                SegmentedButton(
                    selected = option == selected,
                    onClick = { onSelect(option) },
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = options.size,
                        baseShape = pillShape,
                    ),
                    colors = segmentColors,
                    icon = {},
                    label = {
                        Text(
                            text = optionLabel(option),
                            style = LauncherTheme.typography.accessory,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                )
            }
        }
    }
}

/**
 * A slider that shows the dragged value at once but reports it only when the drag ends, so a
 * drag is one write to disk instead of one per frame.
 */
@Composable
internal fun SliderRow(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    valueText: (Float) -> String,
    spokenValue: (Float) -> String,
    onValueChangeFinished: (Float) -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
    enabled: Boolean = true,
) {
    // Keyed on the stored value: the dragged value holds until the store reports the new one, so the
    // thumb does not jump back for the moment between drag end and the write landing.
    var draggedValue by remember(value) { mutableStateOf<Float?>(null) }
    val shownValue = draggedValue ?: value
    val sliderState = remember(valueRange, steps) { SliderState(value = shownValue, steps = steps, trackRange = valueRange) }
    SideEffect { sliderState.value = shownValue }
    val spokenLabel = if (description == null) label else "$label, $description"

    Column(
        modifier = modifier
            .fillMaxWidth()
            .rowPadding(LauncherTheme.metrics.rowHorizontalPadding),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RowLabel(label = label, description = description, enabled = enabled, modifier = Modifier.weight(1f))
            Text(
                text = valueText(shownValue),
                style = LauncherTheme.typography.accessory,
                color = if (enabled) LauncherTheme.colors.textSecondary else LauncherTheme.colors.textTertiary,
            )
        }
        Slider(
            state = sliderState,
            onValueChange = { newValue -> draggedValue = newValue },
            onValueChangeFinished = { draggedValue?.let(onValueChangeFinished) },
            enabled = enabled,
            colors = settingsSliderColors(),
            modifier = Modifier
                .fillMaxWidth()
                .semantics {
                    contentDescription = spokenLabel
                    stateDescription = spokenValue(shownValue)
                },
        )
    }
}

@Composable
internal fun settingsSliderColors(): SliderColors {
    val colors = LauncherTheme.colors
    return SliderDefaults.colors(
        thumbColor = colors.inverse,
        activeTrackColor = colors.inverse,
        inactiveTrackColor = colors.selection,
        // Sliders here have up to forty steps; tick marks that dense read as noise.
        activeTickColor = Color.Transparent,
        inactiveTickColor = Color.Transparent,
        disabledThumbColor = colors.textTertiary,
        disabledActiveTrackColor = colors.textTertiary.copy(alpha = DISABLED_ALPHA),
        disabledInactiveTrackColor = colors.selection,
        disabledActiveTickColor = Color.Transparent,
        disabledInactiveTickColor = Color.Transparent,
    )
}

@Composable
internal fun SettingsDialog(
    onDismissRequest: () -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    confirmButton: @Composable () -> Unit = {},
    dismissButton: (@Composable () -> Unit)? = null,
    text: @Composable () -> Unit,
) {
    val colors = LauncherTheme.colors
    val shape = LauncherTheme.shapes.panel
    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = confirmButton,
        modifier = modifier.glass(shape, solid = true),
        dismissButton = dismissButton,
        title = { Text(text = title, style = LauncherTheme.typography.cardHeader) },
        text = text,
        shape = shape,
        containerColor = Color.Transparent,
        titleContentColor = colors.text,
        textContentColor = colors.textSecondary,
        tonalElevation = DialogTonalElevation,
    )
}

@Composable
internal fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false,
) {
    val colors = LauncherTheme.colors
    SettingsDialog(
        onDismissRequest = onDismiss,
        title = title,
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = confirmLabel,
                    style = LauncherTheme.typography.title,
                    color = if (destructive) colors.red else colors.text,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.settings_cancel),
                    style = LauncherTheme.typography.title,
                    color = colors.textSecondary,
                )
            }
        },
        text = { Text(text = message, style = LauncherTheme.typography.body) },
    )
}

/** Groups radio rows so accessibility services announce them as one set of choices. */
@Composable
internal fun RadioGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier = modifier.selectableGroup(), content = content)
}
