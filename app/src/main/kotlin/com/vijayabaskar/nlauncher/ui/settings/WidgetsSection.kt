package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.widgets.LocalWidgetAdder
import com.vijayabaskar.nlauncher.widgets.LocalWidgetHost
import com.vijayabaskar.nlauncher.widgets.MoveDirection
import com.vijayabaskar.nlauncher.widgets.moving
import com.vijayabaskar.nlauncher.widgets.removing
import com.vijayabaskar.nlauncher.widgets.resizing
import kotlin.math.roundToInt

/** The slider moves in steps this size, so a drag lands on round heights. */
private const val HEIGHT_STEP_DP = 8
private const val HEIGHT_STEPS = (PlacedWidget.MAX_HEIGHT_DP - PlacedWidget.MIN_HEIGHT_DP) / HEIGHT_STEP_DP - 1

/** The app widgets on the home list: add, reorder, resize and remove. */
@Composable
internal fun WidgetsSection(home: HomeSettings, onHomeChange: HomeChange) {
    val host = LocalWidgetHost.current
    val adder = LocalWidgetAdder.current
    var isPickerOpen by rememberSaveable { mutableStateOf(false) }
    val missingLabel = stringResource(R.string.widgets_missing)
    // Keyed on the ids, not the heights, so dragging a slider reads no labels.
    val widgetIds = home.widgets.map { widget -> widget.appWidgetId }
    val labels = remember(host, widgetIds) {
        widgetIds.associateWith { id -> host?.labelFor(id) ?: missingLabel }
    }

    SettingsSection(title = stringResource(R.string.settings_section_widgets)) {
        if (home.widgets.isEmpty()) {
            Box(modifier = Modifier.padding(horizontal = LauncherTheme.metrics.rowHorizontalPadding, vertical = RowVerticalPadding)) {
                Text(
                    text = stringResource(R.string.widgets_none),
                    style = LauncherTheme.typography.subtitle,
                    color = LauncherTheme.colors.textSecondary,
                )
            }
        }
        home.widgets.forEachIndexed { index, widget ->
            val id = widget.appWidgetId
            PlacedWidgetRow(
                widget = widget,
                label = labels[id] ?: missingLabel,
                canMoveUp = index > 0,
                canMoveDown = index < home.widgets.lastIndex,
                onMove = { direction -> onHomeChange { current -> current.copy(widgets = current.widgets.moving(id, direction)) } },
                onResize = { heightDp -> onHomeChange { current -> current.copy(widgets = current.widgets.resizing(id, heightDp)) } },
                onRemove = {
                    onHomeChange { current -> current.copy(widgets = current.widgets.removing(id)) }
                    host?.deleteWidget(id)
                },
            )
            SettingsDivider()
        }
        NavigationRow(
            label = stringResource(R.string.widgets_add),
            description = stringResource(R.string.widgets_add_description),
            onClick = { isPickerOpen = true },
            showChevron = false,
        )
    }

    if (isPickerOpen && host != null && adder != null) {
        WidgetPickerSheet(
            host = host,
            onPick = { widget ->
                isPickerOpen = false
                adder.add(widget)
            },
            onDismiss = { isPickerOpen = false },
        )
    }
}

@Composable
private fun PlacedWidgetRow(
    widget: PlacedWidget,
    label: String,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMove: (MoveDirection) -> Unit,
    onResize: (heightDp: Int) -> Unit,
    onRemove: () -> Unit,
) {
    val resources = LocalResources.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = LauncherTheme.metrics.rowHorizontalPadding, top = RowVerticalPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = LauncherTheme.typography.body,
                color = LauncherTheme.colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Row(horizontalArrangement = Arrangement.End) {
                WidgetAction(
                    text = stringResource(R.string.widgets_move_up),
                    spoken = stringResource(R.string.widgets_move_up_spoken, label),
                    enabled = canMoveUp,
                    onClick = { onMove(MoveDirection.Up) },
                )
                WidgetAction(
                    text = stringResource(R.string.widgets_move_down),
                    spoken = stringResource(R.string.widgets_move_down_spoken, label),
                    enabled = canMoveDown,
                    onClick = { onMove(MoveDirection.Down) },
                )
                WidgetAction(
                    text = stringResource(R.string.widgets_remove),
                    spoken = stringResource(R.string.widgets_remove_spoken, label),
                    onClick = onRemove,
                    isDestructive = true,
                )
            }
        }
        SliderRow(
            label = stringResource(R.string.widgets_height),
            value = widget.heightDp.toFloat(),
            valueRange = PlacedWidget.MIN_HEIGHT_DP.toFloat()..PlacedWidget.MAX_HEIGHT_DP.toFloat(),
            steps = HEIGHT_STEPS,
            valueText = { value -> resources.getString(R.string.settings_value_dp, value.roundToInt()) },
            spokenValue = { value -> resources.getString(R.string.settings_value_dp_spoken, value.roundToInt()) },
            onValueChangeFinished = { value -> onResize(value.roundToInt()) },
        )
    }
}

@Composable
private fun WidgetAction(text: String, spoken: String, onClick: () -> Unit, enabled: Boolean = true, isDestructive: Boolean = false) {
    val colors = LauncherTheme.colors
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.semantics { contentDescription = spoken },
    ) {
        Text(
            text = text,
            // The button speaks [spoken], which names the widget; the bare verb would repeat it.
            modifier = Modifier.clearAndSetSemantics {},
            style = LauncherTheme.typography.accessory,
            color = when {
                !enabled -> colors.textTertiary
                isDestructive -> colors.red
                else -> colors.accent
            },
        )
    }
}
