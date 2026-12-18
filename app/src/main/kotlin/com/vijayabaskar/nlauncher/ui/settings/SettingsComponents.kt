package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2ActionButton
import com.vijayabaskar.nlauncher.ui.components.V2ActionStyle
import com.vijayabaskar.nlauncher.ui.components.V2DotSliderRow
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2PageHeader
import com.vijayabaskar.nlauncher.ui.components.V2SectionLabelRow
import com.vijayabaskar.nlauncher.ui.components.V2SectionTone
import com.vijayabaskar.nlauncher.ui.components.V2SegmentedControl
import com.vijayabaskar.nlauncher.ui.components.V2SettingsDivider
import com.vijayabaskar.nlauncher.ui.components.V2SettingsGroupCard
import com.vijayabaskar.nlauncher.ui.components.V2SettingsRow
import com.vijayabaskar.nlauncher.ui.components.V2SettingsTrailing
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import androidx.compose.foundation.selection.toggleable

internal val RowVerticalPadding = V2Spacing.pageNotePadding
internal val SectionSpacing = V2Spacing.pageTailSection
internal val SettingsRowMinHeight = V2Spacing.settingsRowHeight
private val DialogTonalElevation = 0.dp
private const val DISABLED_ALPHA = 0.38f

/** A note line inside a settings card, aligned with the rows' content padding. */
@Composable
internal fun SettingsNote(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = V2Spacing.pageRowPadding, vertical = V2Spacing.pageNotePadding),
    ) {
        Text(
            text = text,
            style = LauncherTheme.typography.subtitle,
            color = LauncherTheme.colors.text2,
        )
    }
}

@Composable
internal fun SettingsTopBar(title: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    V2PageHeader(
        title = title,
        onBack = onBack,
        backDescription = stringResource(R.string.settings_back),
        modifier = modifier.padding(start = V2Spacing.pageMargin, end = V2Spacing.pageMargin, top = V2Spacing.pageTopPadding),
    )
}

/** A titled group of rows on one solid v2-tile card. */
@Composable
internal fun SettingsSection(
    title: String,
    modifier: Modifier = Modifier,
    showTitle: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth().padding(horizontal = V2Spacing.pageMargin)) {
        if (showTitle) {
            V2SectionLabelRow(title = title, tone = V2SectionTone.Page, modifier = Modifier.fillMaxWidth())
        }
        V2SettingsGroupCard(modifier = Modifier.fillMaxWidth(), content = content)
    }
}

@Composable
internal fun SettingsDivider() {
    V2SettingsDivider()
}

/** Label and optional one-line description. Everything a row shows on its leading side. */
@Composable
internal fun RowLabel(label: String, description: String?, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val colors = LauncherTheme.colors
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(V2Spacing.hairline)) {
        Text(
            text = label,
            style = LauncherTheme.typography.title,
            color = if (enabled) colors.text else colors.text3,
        )
        if (description != null) {
            Text(
                text = description,
                style = LauncherTheme.typography.subtitle,
                color = if (enabled) colors.text2 else colors.text3,
            )
        }
    }
}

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
    V2SettingsRow(
        title = label,
        subtitle = description,
        modifier = modifier.fillMaxWidth(),
        trailing = if (showChevron) V2SettingsTrailing.Chevron else V2SettingsTrailing.None,
        leading = leading,
        onClick = onClick,
        titleColor = labelColor,
        attention = needsAttention,
    )
}

@Composable
internal fun SwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
    leading: (@Composable () -> Unit)? = null,
) {
    V2SettingsRow(
        title = label,
        subtitle = description,
        trailing = V2SettingsTrailing.Switch,
        checked = checked,
        onCheckedChange = onCheckedChange,
        leading = leading,
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
internal fun RadioRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
    leading: (@Composable () -> Unit)? = null,
) {
    val colors = LauncherTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = V2Spacing.settingsRowHeight)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = V2Spacing.pageRowPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(V2Spacing.pageRowGap),
    ) {
        Box(Modifier.size(V2Spacing.pageGlyph), contentAlignment = Alignment.Center) {
            if (leading != null) {
                leading()
            } else {
                val shape = LauncherTheme.shapes.pill
                Box(
                    modifier = Modifier
                        .size(V2Spacing.radioDot)
                        .clip(shape)
                        .then(
                            if (selected) {
                                Modifier.background(colors.inverse, shape)
                            } else {
                                Modifier.border(V2Spacing.radioOutline, colors.text3, shape)
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (selected) {
                        Box(Modifier.size(V2Spacing.radioDotInner).background(colors.onInverse, shape))
                    }
                }
            }
        }
        RowLabel(label = label, description = description, modifier = Modifier.weight(1f))
    }
}

/** A setting with a few named values, shown as one v2 segmented control under its label. */
@Composable
internal fun <T> ChoiceRow(
    label: String,
    options: List<T>,
    selected: T,
    optionLabel: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val labels = options.map { option -> optionLabel(option) }
    val selectedIndex = options.indexOf(selected).coerceAtLeast(0)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = V2Spacing.pageRowPadding, vertical = V2Spacing.choiceRowPadding),
        verticalArrangement = Arrangement.spacedBy(V2Spacing.stackGap),
    ) {
        Text(
            text = label,
            style = LauncherTheme.typography.title,
            color = LauncherTheme.colors.text,
        )
        V2SegmentedControl(
            options = labels,
            selectedIndex = selectedIndex,
            onSelect = { index -> onSelect(options[index]) },
            modifier = Modifier.fillMaxWidth(),
        )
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
    leading: (@Composable () -> Unit)? = null,
) {
    var draggedValue by remember(value) { mutableStateOf<Float?>(null) }
    val shownValue = draggedValue ?: value
    val span = (valueRange.endInclusive - valueRange.start).takeIf { it > 0f } ?: 1f
    val fraction = ((shownValue - valueRange.start) / span).coerceIn(0f, 1f)
    V2DotSliderRow(
        title = label,
        subtitle = description,
        valueLabel = valueText(shownValue),
        value = fraction,
        steps = 13,
        leading = leading,
        onValueChange = if (enabled) {
            { next -> draggedValue = valueRange.start + next * span }
        } else {
            null
        },
        onValueChangeFinished = if (enabled) {
            { next ->
                val finalValue = valueRange.start + next * span
                draggedValue = null
                onValueChangeFinished(finalValue)
            }
        } else {
            null
        },
        sliderDescription = if (description == null) label else "$label, $description",
        sliderStateDescription = spokenValue(shownValue),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
internal fun settingsSliderColors(): SliderColors {
    val colors = LauncherTheme.colors
    return SliderDefaults.colors(
        thumbColor = colors.inverse,
        activeTrackColor = colors.inverse,
        inactiveTrackColor = colors.tile3,
        activeTickColor = Color.Transparent,
        inactiveTickColor = Color.Transparent,
        disabledThumbColor = colors.text3,
        disabledActiveTrackColor = colors.text3.copy(alpha = DISABLED_ALPHA),
        disabledInactiveTrackColor = colors.tile3,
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
    val shape = LauncherTheme.shapes.group
    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = confirmButton,
        modifier = modifier,
        dismissButton = dismissButton,
        title = { Text(text = title, style = LauncherTheme.typography.cardHeader) },
        text = text,
        shape = shape,
        containerColor = colors.tile,
        titleContentColor = colors.text,
        textContentColor = colors.text2,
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
    SettingsDialog(
        onDismissRequest = onDismiss,
        title = title,
        confirmButton = {
            V2ActionButton(label = confirmLabel, onClick = onConfirm, destructive = destructive)
        },
        dismissButton = {
            V2ActionButton(
                label = stringResource(R.string.settings_cancel),
                onClick = onDismiss,
                style = V2ActionStyle.Secondary,
            )
        },
        text = { Text(text = message, style = LauncherTheme.typography.body) },
    )
}

/** Groups radio rows so accessibility services announce them as one set of choices. */
@Composable
internal fun RadioGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier = modifier.selectableGroup(), content = content)
}
