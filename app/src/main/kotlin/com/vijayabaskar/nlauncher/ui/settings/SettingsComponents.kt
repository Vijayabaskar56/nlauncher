package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2ActionButton
import com.vijayabaskar.nlauncher.ui.components.V2ActionStyle
import com.vijayabaskar.nlauncher.ui.components.V2BottomSheet
import com.vijayabaskar.nlauncher.ui.components.V2ChoiceRow
import com.vijayabaskar.nlauncher.ui.components.V2Dialog
import com.vijayabaskar.nlauncher.ui.components.V2DialogState
import com.vijayabaskar.nlauncher.ui.components.V2DotSliderRow
import com.vijayabaskar.nlauncher.ui.components.V2SegmentedControl
import com.vijayabaskar.nlauncher.ui.components.V2SettingsRow
import com.vijayabaskar.nlauncher.ui.components.V2SettingsTrailing
import com.vijayabaskar.nlauncher.ui.components.V2SheetHeader
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled
import com.vijayabaskar.nlauncher.ui.components.rememberV2DialogState
import com.vijayabaskar.nlauncher.ui.components.rememberV2SheetState
import com.vijayabaskar.nlauncher.ui.components.rememberV2StateFraction
import kotlin.math.roundToInt

/**
 * Names a whole clickable surface as one accessibility node, with its action and role restated. It
 * stays a node of its own inside a row that is read as one.
 */
internal fun Modifier.settingsNamedClickable(label: String, role: Role = Role.Button, onClick: () -> Unit): Modifier =
    semantics(mergeDescendants = true) {}.clearAndSetSemantics {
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

/** A line of explanation under a card, or inside one, aligned with the rows' content padding. */
@Composable
internal fun SettingsNote(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = LauncherTheme.typography.subtitle,
        color = LauncherTheme.colors.text2,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = V2Spacing.pageRowPadding, vertical = V2Spacing.pageNotePadding),
    )
}

/** A titled group of rows on one card, the title a small label above it. [isFirst] as in [SettingsSectionLabel]. */
@Composable
internal fun SettingsSection(
    title: String,
    modifier: Modifier = Modifier,
    showTitle: Boolean = true,
    isFirst: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (showTitle) {
            SettingsSectionLabel(title = title, isFirst = isFirst)
        }
        SettingsCard(content = content)
    }
}

/** Label and optional one-line description. Everything a row shows on its leading side. */
@Composable
internal fun RowLabel(label: String, description: String?, modifier: Modifier = Modifier) {
    val colors = LauncherTheme.colors
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(V2Spacing.hairline)) {
        Text(text = label, style = LauncherTheme.typography.title, color = colors.text)
        if (description != null) {
            Text(text = description, style = LauncherTheme.typography.subtitle, color = colors.text2)
        }
    }
}

/**
 * A row that opens something: another page, or a dialog. While [enabled] is false, or it is
 * [waiting] for another setting and still works, [description] stays readable to say why.
 */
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
    enabled: Boolean = true,
    waiting: Boolean = false,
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
        enabled = enabled,
        waiting = waiting,
    )
}

/**
 * While [enabled] is false, or it is [waiting] for another setting and still works, [description]
 * stays readable to say why.
 */
@Composable
internal fun SwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
    leading: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    waiting: Boolean = false,
) {
    V2SettingsRow(
        title = label,
        subtitle = description,
        trailing = V2SettingsTrailing.Switch,
        checked = checked,
        onCheckedChange = onCheckedChange,
        leading = leading,
        enabled = enabled,
        waiting = waiting,
        modifier = modifier.fillMaxWidth(),
    )
}

/**
 * A setting with a few named values, shown as one v2 segmented control under its label. [waiting]
 * dims it while another setting must go on first; it can still be chosen.
 */
@Composable
internal fun <T> ChoiceRow(
    label: String,
    options: List<T>,
    selected: T,
    optionLabel: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    waiting: Boolean = false,
) {
    val labels = options.map { option -> optionLabel(option) }
    val selectedIndex = options.indexOf(selected).coerceAtLeast(0)
    val readyFraction = rememberV2StateFraction(!waiting)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = V2Spacing.pageRowPadding, vertical = V2Spacing.pageRowVerticalPadding),
        verticalArrangement = Arrangement.spacedBy(V2Spacing.stackGap),
    ) {
        Row(
            modifier = Modifier.graphicsLayer {
                alpha = V2Spacing.disabledAlpha + (1f - V2Spacing.disabledAlpha) * readyFraction.value
            },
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
            waiting = waiting,
            onCard = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** The dots a slider shows when its stops are too few to look like a scale, or too many to count. */
private const val DefaultSliderDots = 13
private val CountableSliderDots = 8..20

/**
 * A slider that shows the dragged value at once but reports it only when the drag ends, so a
 * drag is one write to disk instead of one per frame. The number shown, and what letting go rests
 * on, is the nearest of [steps] stops between the ends of [valueRange]; 0 steps leaves it
 * continuous, for a caller that rounds. Each dot is one stop where that makes a readable scale.
 *
 * While [enabled] is false, [description] stays readable to say why.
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
    // What the finger is on, and after it the stop it let go at, until the save comes back as [value].
    var draggedValue by remember(value) { mutableStateOf<Float?>(null) }
    val span = (valueRange.endInclusive - valueRange.start).takeIf { it > 0f } ?: 1f
    val stops = steps + 1

    fun nearestStop(raw: Float): Float = if (steps == 0) {
        raw
    } else {
        valueRange.start + ((raw - valueRange.start) / span * stops).roundToInt() * span / stops
    }

    val shownValue = draggedValue?.let(::nearestStop) ?: value
    V2DotSliderRow(
        title = label,
        subtitle = description,
        valueLabel = valueText(shownValue),
        value = (((draggedValue ?: value) - valueRange.start) / span).coerceIn(0f, 1f),
        steps = if (stops in CountableSliderDots) stops else DefaultSliderDots,
        leading = leading,
        onValueChange = { fraction -> draggedValue = valueRange.start + fraction * span },
        onValueChangeFinished = { fraction ->
            val finalValue = nearestStop(valueRange.start + fraction * span)
            draggedValue = finalValue
            onValueChangeFinished(finalValue)
        },
        sliderDescription = label,
        sliderStateDescription = spokenValue(shownValue),
        enabled = enabled,
        modifier = modifier.fillMaxWidth(),
    )
}

/**
 * Rows of a card that only apply while a setting above them is on: they open and close in place, and
 * a change of mind part way turns them around from where they are.
 */
@Composable
internal fun ColumnScope.DependentRows(visible: Boolean, content: @Composable ColumnScope.() -> Unit) {
    val animationsDisabled = rememberAnimationsDisabled()
    AnimatedVisibility(
        visible = visible,
        enter = if (animationsDisabled) {
            EnterTransition.None
        } else {
            expandVertically(V2Motion.contentSizeSpring) +
                fadeIn(tween(V2Motion.contentFadeInMs, easing = V2Motion.smallStateEasing))
        },
        exit = if (animationsDisabled) {
            ExitTransition.None
        } else {
            shrinkVertically(V2Motion.contentSizeSpring) +
                fadeOut(tween(V2Motion.removeMs, easing = V2Motion.smallStateEasing))
        },
        label = "dependentRows",
    ) {
        Column(content = content)
    }
}

/** Lets a dialog's own buttons close it the way Back does. */
@Stable
internal class SettingsDialogScope(private val state: V2DialogState) {
    /** Plays the exit, then runs the dialog's dismiss callback. */
    fun close() = state.requestClose()

    /** As [close], then runs [action]. Hides the dialog first, so [action] may open another. */
    fun closeThen(action: () -> Unit) = state.closeThen(action)
}

/**
 * Tells a dialog that was answered from one that was dismissed, for a caller whose dismissal drops
 * what the answer needs. Pass [leave] as the dialog's `onDismissRequest` and give the answer inside
 * `closeThen`.
 */
@Stable
internal class DialogAnswer {
    internal var hasLeft by mutableStateOf(false)
        private set
    internal var isGiven = false
        private set

    fun leave() {
        hasLeft = true
    }

    fun give(answer: () -> Unit) {
        isGiven = true
        answer()
    }
}

/** A [DialogAnswer] that runs [onDismiss] when its dialog has left without one. */
@Composable
internal fun rememberDialogAnswer(onDismiss: () -> Unit): DialogAnswer {
    val answer = remember { DialogAnswer() }
    // A dialog reports that it has left just before it runs its answer, in one call. An effect cannot
    // run before that call ends, so by now it is known whether an answer came.
    LaunchedEffect(answer.hasLeft) { if (answer.hasLeft && !answer.isGiven) onDismiss() }
    return answer
}

/** "Cancel", which leaves a dialog as Back does. */
@Composable
internal fun SettingsDialogScope.CancelButton() {
    V2ActionButton(
        label = stringResource(R.string.settings_cancel),
        onClick = ::close,
        style = V2ActionStyle.Secondary,
    )
}

/**
 * A dialog with a title, [text] under it and its buttons at the trailing edge. Its buttons close it
 * through [SettingsDialogScope], so every way out plays the same exit; [onDismissRequest] runs once
 * it has.
 */
@Composable
internal fun SettingsDialog(
    onDismissRequest: () -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    confirmButton: @Composable SettingsDialogScope.() -> Unit = {},
    dismissButton: (@Composable SettingsDialogScope.() -> Unit)? = null,
    text: @Composable SettingsDialogScope.() -> Unit,
) {
    // Its own window, so the scrim covers the whole screen: composed inline, the dialog was laid
    // out at the end of the scrolling page with no scrim over the rows.
    SettingsSheet(onDismiss = onDismissRequest) {
        val state = rememberV2DialogState()
        val scope = remember(state) { SettingsDialogScope(state) }
        V2Dialog(
            onDismiss = onDismissRequest,
            state = state,
            modifier = modifier,
            title = title,
        ) {
            Column {
                V2SheetHeader(title = title, horizontalPadding = 0.dp)
                Column(verticalArrangement = Arrangement.spacedBy(V2Spacing.pageMargin)) { scope.text() }
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(V2Spacing.stackGap, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(V2Spacing.stackGap),
            ) {
                dismissButton?.invoke(scope)
                scope.confirmButton()
            }
        }
    }
}

/**
 * Asks before something that cannot be undone. Exactly one of [onConfirm] and [onDismiss] runs, once
 * the dialog has left, and each must hide it.
 */
@Composable
internal fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false,
) {
    // Some callers drop what is being confirmed when they are dismissed.
    val answer = rememberDialogAnswer(onDismiss)
    SettingsDialog(
        onDismissRequest = answer::leave,
        title = title,
        confirmButton = {
            V2ActionButton(
                label = confirmLabel,
                onClick = { closeThen { answer.give(onConfirm) } },
                destructive = destructive,
            )
        },
        dismissButton = { CancelButton() },
        text = { Text(text = message, style = LauncherTheme.typography.body, color = LauncherTheme.colors.text) },
    )
}

/** One line of a [SettingsPickerSheet]. */
internal class SettingsChoice(
    val title: String,
    val selected: Boolean,
    val subtitle: String? = null,
    val onPick: () -> Unit,
)

/** Picks one of [choices] from a bottom sheet. A pick runs once the sheet has left, after [onDismiss]. */
@Composable
internal fun SettingsPickerSheet(title: String, choices: List<SettingsChoice>, onDismiss: () -> Unit) {
    SettingsSheet(onDismiss = onDismiss) {
        val sheet = rememberV2SheetState()
        V2BottomSheet(onDismiss = onDismiss, state = sheet, title = title) {
            V2SheetHeader(title = title)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = V2Spacing.pageMargin)
                    .selectableGroup(),
            ) {
                choices.forEach { choice ->
                    V2ChoiceRow(
                        title = choice.title,
                        subtitle = choice.subtitle,
                        selected = choice.selected,
                        onClick = { sheet.closeThen(choice.onPick) },
                        horizontalPadding = V2Spacing.sheetPadding,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}
