package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.foundation.background
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2ActionButton
import com.vijayabaskar.nlauncher.ui.components.V2ActionStyle
import com.vijayabaskar.nlauncher.ui.components.V2Dialog
import com.vijayabaskar.nlauncher.ui.components.V2DotSliderRow
import com.vijayabaskar.nlauncher.ui.components.V2SegmentedControl
import com.vijayabaskar.nlauncher.ui.components.V2SettingsRow
import com.vijayabaskar.nlauncher.ui.components.V2SettingsTrailing
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled
import com.vijayabaskar.nlauncher.ui.components.rememberV2ListEnterIndex
import com.vijayabaskar.nlauncher.ui.components.v2PressScale
import com.vijayabaskar.nlauncher.ui.components.v2SettingsEnter

/** Names a whole clickable surface as one accessibility node, with its action and role restated. */
internal fun Modifier.settingsNamedClickable(label: String, role: Role = Role.Button, onClick: () -> Unit): Modifier =
    clearAndSetSemantics {
        contentDescription = label
        this.role = role
        onClick {
            onClick()
            true
        }
    }

/** A shared pill action whose accessibility label can name its target, as one leaf button node. */
@Composable
internal fun NamedActionButton(
    label: String,
    spokenLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    style: V2ActionStyle = V2ActionStyle.Primary,
    destructive: Boolean = false,
) {
    Box(modifier = modifier.settingsNamedClickable(spokenLabel, onClick = onClick)) {
        V2ActionButton(
            label = label,
            onClick = onClick,
            compact = compact,
            style = style,
            destructive = destructive,
        )
    }
}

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

/** A titled group of rows on one card, the title a small label above it. */
@Composable
internal fun SettingsSection(
    title: String,
    modifier: Modifier = Modifier,
    showTitle: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (showTitle) {
            SettingsSectionLabel(title = title)
        }
        SettingsCard(content = content)
    }
}

/** The cut between two rows of a card. */
@Composable
internal fun SettingsDivider() {
    SettingsRowGap()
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
    val state = stringResource(if (checked) R.string.settings_state_on else R.string.settings_state_off)
    V2SettingsRow(
        title = label,
        subtitle = description,
        trailing = V2SettingsTrailing.Switch,
        checked = checked,
        onCheckedChange = onCheckedChange,
        leading = leading,
        modifier = modifier.fillMaxWidth().semantics { stateDescription = state },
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
    val enterIndex = rememberV2ListEnterIndex()
    Row(
        modifier = modifier
            .v2SettingsEnter(enterIndex)
            .fillMaxWidth()
            .heightIn(min = V2Spacing.settingsRowHeight)
            .v2PressScale()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = V2Spacing.pageRowPadding, vertical = V2Spacing.fieldLabelGap),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(V2Spacing.pageRowGap),
    ) {
        Box(Modifier.size(V2Spacing.pageGlyph), contentAlignment = Alignment.Center) {
            if (leading != null) {
                leading()
            } else {
                RadioDot(selected = selected)
            }
        }
        RowLabel(label = label, description = description, modifier = Modifier.weight(1f))
    }
}

/** A radio dot whose fill, ring and inner dot tween between states in the draw phase. */
@Composable
private fun RadioDot(selected: Boolean) {
    val colors = LauncherTheme.colors
    val disabled = rememberAnimationsDisabled()
    val progress = remember { Animatable(if (selected) 1f else 0f) }
    LaunchedEffect(selected, disabled) {
        val target = if (selected) 1f else 0f
        if (disabled) {
            progress.snapTo(target)
        } else {
            progress.animateTo(target, tween(V2Motion.smallStateDurationMs, easing = V2Motion.smallStateEasing))
        }
    }
    val shape = LauncherTheme.shapes.pill
    Box(
        modifier = Modifier
            .size(V2Spacing.radioDot)
            .clip(shape)
            .drawWithCache {
                val hairlinePx = V2Spacing.hairline.toPx()
                val ringPx = V2Spacing.radioOutline.toPx()
                val unselectedStroke = Stroke(width = hairlinePx)
                val selectedStroke = Stroke(width = ringPx)
                onDrawBehind {
                    val p = progress.value
                    val radius = size.minDimension / 2f
                    val center = Offset(size.width / 2f, size.height / 2f)
                    if (p < 1f) {
                        drawCircle(
                            color = colors.text3.copy(alpha = 1f - p),
                            radius = radius - hairlinePx / 2f,
                            center = center,
                            style = unselectedStroke,
                        )
                    }
                    if (p > 0f) {
                        drawCircle(
                            color = colors.inverse.copy(alpha = p),
                            radius = (radius - ringPx / 2f).coerceAtLeast(0f),
                            center = center,
                        )
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(V2Spacing.radioDotInner)
                .graphicsLayer {
                    val p = progress.value
                    alpha = p
                    scaleX = 0.4f + 0.6f * p
                    scaleY = 0.4f + 0.6f * p
                }
                .clip(shape)
                .background(colors.onInverse, shape),
        )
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
    leading: (@Composable () -> Unit)? = null,
) {
    val labels = options.map { option -> optionLabel(option) }
    val selectedIndex = options.indexOf(selected).coerceAtLeast(0)
    val enterIndex = rememberV2ListEnterIndex()
    Column(
        modifier = modifier
            .v2SettingsEnter(enterIndex)
            .fillMaxWidth()
            .padding(horizontal = V2Spacing.pageRowPadding, vertical = V2Spacing.choiceRowPadding),
        verticalArrangement = Arrangement.spacedBy(V2Spacing.stackGap),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(V2Spacing.pageRowGap),
        ) {
            if (leading != null) {
                Box(Modifier.size(V2Spacing.pageGlyph), contentAlignment = Alignment.Center) { leading() }
            }
            Text(
                text = label,
                style = LauncherTheme.typography.title,
                color = LauncherTheme.colors.text,
            )
        }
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
internal fun SettingsDialog(
    onDismissRequest: () -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    confirmButton: @Composable () -> Unit = {},
    dismissButton: (@Composable () -> Unit)? = null,
    text: @Composable () -> Unit,
) {
    val colors = LauncherTheme.colors
    // Its own window, so the scrim covers the whole screen: composed inline, the dialog was laid
    // out at the end of the scrolling page with no scrim over the rows. V2Dialog handles Back and
    // draws the scrim, but its light-theme scrim is a faint white that barely shows on the light
    // page ground, so the window dims the page in light theme only.
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        val dimAmount = if (colors.isDark) 0f else LIGHT_DIALOG_DIM
        SideEffect { window?.setDimAmount(dimAmount) }
        SettingsDialogPanel(
            onDismissRequest = onDismissRequest,
            title = title,
            modifier = modifier,
            confirmButton = confirmButton,
            dismissButton = dismissButton,
            text = text,
        )
    }
}

/** How much the window darkens the page behind a settings dialog in light theme. */
private const val LIGHT_DIALOG_DIM = 0.32f

@Composable
private fun SettingsDialogPanel(
    onDismissRequest: () -> Unit,
    title: String,
    modifier: Modifier,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)?,
    text: @Composable () -> Unit,
) {
    val colors = LauncherTheme.colors
    V2Dialog(
        onDismiss = onDismissRequest,
        modifier = modifier,
        title = title,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(V2Spacing.pageMargin),
        ) {
            Text(
                text = title,
                style = LauncherTheme.typography.cardHeader,
                color = colors.text,
            )
            text()
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(V2Spacing.stackGap, Alignment.End),
            verticalArrangement = Arrangement.spacedBy(V2Spacing.stackGap),
        ) {
            dismissButton?.invoke()
            confirmButton()
        }
    }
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
