package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.homegrid.HomeGrid
import com.vijayabaskar.nlauncher.homegrid.HomeResult
import com.vijayabaskar.nlauncher.settings.HomeLayout
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import kotlin.math.roundToInt

/** Changes the home settings through a transform, like every other settings section. */
internal typealias HomeChange = (transform: (HomeSettings) -> HomeSettings) -> Unit

private val IconScaleRange = HomeLayout.MIN_ICON_SCALE..HomeLayout.MAX_ICON_SCALE
private val IconScaleSteps = (HomeLayout.MAX_ICON_SCALE - HomeLayout.MIN_ICON_SCALE) / HomeLayout.ICON_SCALE_STEP - 1
private val ColumnChoices = (HomeLayout.MIN_COLUMNS..HomeLayout.MAX_COLUMNS).toList()
private val RowChoices = (HomeLayout.MIN_ROWS..HomeLayout.MAX_ROWS).toList()

@Composable
internal fun HomeSection(home: HomeSettings, onHomeChange: HomeChange) {
    Column(verticalArrangement = Arrangement.spacedBy(SectionSpacing)) {
        SettingsSection(title = stringResource(R.string.settings_section_home)) {
            SwitchRow(
                label = stringResource(R.string.settings_home_clock),
                description = stringResource(R.string.settings_home_clock_description),
                checked = home.showClock,
                onCheckedChange = { isOn -> onHomeChange { current -> current.copy(showClock = isOn) } },
            )
        }
        HomeLayoutSection(home = home, onHomeChange = onHomeChange)
    }
}

/** The home grid and icon sizing. Every grid change goes through [HomeGrid.withGrid]. */
@Composable
private fun HomeLayoutSection(home: HomeSettings, onHomeChange: HomeChange) {
    val resources = LocalResources.current
    var showNoRoom by rememberSaveable { mutableStateOf(false) }
    val layout = home.layout

    fun changeGrid(columns: Int, rows: Int) {
        if (columns == home.layout.columns && rows == home.layout.rows) return
        onHomeChange { current ->
            when (val result = HomeGrid.withGrid(current, columns, rows)) {
                is HomeResult.Placed -> {
                    showNoRoom = false
                    result.home
                }
                HomeResult.NoRoom -> {
                    showNoRoom = true
                    current
                }
                // A new grid is never already applied, but the result type allows it.
                is HomeResult.AlreadyThere -> current
            }
        }
    }

    SettingsSection(title = stringResource(R.string.settings_section_home_layout)) {
        ChoiceRow(
            label = stringResource(R.string.settings_home_columns),
            options = ColumnChoices,
            selected = layout.columns,
            optionLabel = { columns -> columns.toString() },
            onSelect = { columns -> changeGrid(columns = columns, rows = layout.rows) },
        )
        SettingsDivider()
        ChoiceRow(
            label = stringResource(R.string.settings_home_rows),
            options = RowChoices,
            selected = layout.rows,
            optionLabel = { rows -> rows.toString() },
            onSelect = { rows -> changeGrid(columns = layout.columns, rows = rows) },
        )
        SettingsDivider()
        SliderRow(
            label = stringResource(R.string.settings_home_icon_size),
            value = layout.iconScalePercent.toFloat(),
            valueRange = IconScaleRange.first.toFloat()..IconScaleRange.last.toFloat(),
            steps = IconScaleSteps,
            valueText = { value -> resources.getString(R.string.settings_value_percent, value.roundToInt()) },
            spokenValue = { value -> resources.getString(R.string.settings_value_percent_spoken, value.roundToInt()) },
            onValueChangeFinished = { value ->
                val percent = ((value / HomeLayout.ICON_SCALE_STEP).roundToInt() * HomeLayout.ICON_SCALE_STEP)
                    .coerceIn(HomeLayout.MIN_ICON_SCALE, HomeLayout.MAX_ICON_SCALE)
                if (percent != home.layout.iconScalePercent) {
                    onHomeChange { current ->
                        current.copy(layout = current.layout.copy(iconScalePercent = percent))
                    }
                }
            },
        )
        SettingsDivider()
        SwitchRow(
            label = stringResource(R.string.settings_home_show_labels),
            description = stringResource(R.string.settings_home_show_labels_description),
            checked = layout.showLabels,
            onCheckedChange = { isOn -> onHomeChange { current -> current.copy(layout = current.layout.copy(showLabels = isOn)) } },
        )
    }

    if (showNoRoom) {
        GridNoRoomDialog(onDismiss = { showNoRoom = false })
    }
}

@Composable
private fun GridNoRoomDialog(onDismiss: () -> Unit) {
    val colors = LauncherTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.settings_ok),
                    style = LauncherTheme.typography.title,
                    color = colors.accent,
                )
            }
        },
        title = { Text(text = stringResource(R.string.settings_home_grid_no_room_title), style = LauncherTheme.typography.heading) },
        text = {
            Text(
                text = stringResource(R.string.settings_home_grid_no_room_message, HomeSettings.MAX_PAGES),
                style = LauncherTheme.typography.body,
            )
        },
        shape = LauncherTheme.shapes.panel,
        containerColor = colors.backgroundSecondary,
        titleContentColor = colors.text,
        textContentColor = colors.textSecondary,
    )
}
