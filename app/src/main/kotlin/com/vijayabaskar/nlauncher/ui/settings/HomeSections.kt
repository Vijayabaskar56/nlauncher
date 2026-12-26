package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.settings.ClockFace
import com.vijayabaskar.nlauncher.settings.HomeLayout
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.SettingRow
import com.vijayabaskar.nlauncher.ui.components.V2HapticType
import com.vijayabaskar.nlauncher.ui.components.performV2Haptic
import kotlin.math.roundToInt

/** Changes the home settings through a transform, like every other settings section. */
internal typealias HomeChange = (transform: (HomeSettings) -> HomeSettings) -> Unit

private fun clockFaceLabel(face: ClockFace): Int = when (face) {
    ClockFace.DotDigital -> R.string.settings_home_clock_face_dot
    ClockFace.DotAnalog -> R.string.settings_home_clock_face_analog
    ClockFace.Minimal -> R.string.settings_home_clock_face_minimal
}

private val ColumnChoices = (HomeLayout.MIN_COLUMNS..HomeLayout.MAX_COLUMNS).toList()
private val RowChoices = (HomeLayout.MIN_ROWS..HomeLayout.MAX_ROWS).toList()

private fun iconScaleStop(value: Float): Int = ((value / HomeLayout.ICON_SCALE_STEP).roundToInt() * HomeLayout.ICON_SCALE_STEP)
    .coerceIn(HomeLayout.MIN_ICON_SCALE, HomeLayout.MAX_ICON_SCALE)

/**
 * The Home screen page: a live preview of Home, layout rows and the home settings below the fold.
 */
@Composable
internal fun SettingsHomeScreenPage(
    home: HomeSettings,
    theme: ThemeSettings,
    onHomeChange: HomeChange,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    initialScrollToClock: Boolean = false,
    onlineResults: Boolean = false,
    preview: HomePreviewSource = HomePreviewSource.None,
) {
    val messages = LocalSettingsMessages.current
    val haptic = LocalHapticFeedback.current
    val resources = LocalResources.current
    val scrollState = rememberScrollState()
    val layout = home.layout
    // Where the icon size slider is under the finger, which the preview follows before it is saved.
    val shownIconScale = remember(layout.iconScalePercent) { mutableIntStateOf(layout.iconScalePercent) }
    var clockAnchor by remember { mutableStateOf<Int?>(null) }
    var didScroll by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(clockAnchor) {
        val target = clockAnchor
        if (initialScrollToClock && !didScroll && target != null) {
            scrollState.scrollTo(target)
            didScroll = true
        }
    }

    fun changeGrid(change: GridChange) {
        if (applyGridChange(home, change) == null) {
            haptic.performV2Haptic(V2HapticType.Reject)
            messages.show(resources.getString(R.string.settings_home_grid_no_room, HomeSettings.MAX_PAGES))
            return
        }
        // Worked out again on the stored settings, which may be newer than the ones on screen.
        onHomeChange { current -> applyGridChange(current, change) ?: current }
    }

    SettingsScrollPage(
        title = stringResource(R.string.settings_title_home_screen),
        onBack = onBack,
        modifier = modifier,
        scrollState = scrollState,
    ) {
        SettingsHomePreview(home = home, iconScalePercent = { shownIconScale.intValue }, theme = theme, source = preview)
        SettingsSectionLabel(title = stringResource(R.string.settings_page_layout))
        SettingsCard {
            ChoiceRow(
                label = stringResource(R.string.settings_home_columns),
                about = RowAbout.Columns,
                options = ColumnChoices,
                selected = layout.columns,
                optionLabel = { columns -> columns.toString() },
                onSelect = { columns -> changeGrid(GridChange.Columns(columns)) },
                leading = { SettingsRowIcon(SettingRow.Columns) },
            )
            SettingsDivider()
            ChoiceRow(
                label = stringResource(R.string.settings_home_rows),
                about = RowAbout.Rows,
                options = RowChoices,
                selected = layout.rows,
                optionLabel = { rows -> rows.toString() },
                onSelect = { rows -> changeGrid(GridChange.Rows(rows)) },
                leading = { SettingsRowIcon(SettingRow.Rows) },
            )
            SettingsDivider()
            SliderRow(
                label = stringResource(R.string.settings_home_icon_size),
                about = RowAbout.IconSize,
                value = layout.iconScalePercent.toFloat(),
                valueRange = HomeLayout.MIN_ICON_SCALE.toFloat()..HomeLayout.MAX_ICON_SCALE.toFloat(),
                steps = (HomeLayout.MAX_ICON_SCALE - HomeLayout.MIN_ICON_SCALE) / HomeLayout.ICON_SCALE_STEP - 1,
                valueText = { value -> resources.getString(R.string.settings_value_percent, value.roundToInt()) },
                spokenValue = { value -> resources.getString(R.string.settings_value_percent_spoken, value.roundToInt()) },
                onValueChange = { value -> shownIconScale.intValue = iconScaleStop(value) },
                onValueChangeFinished = { value ->
                    val percent = iconScaleStop(value)
                    if (percent != home.layout.iconScalePercent) {
                        onHomeChange { current ->
                            current.copy(layout = current.layout.copy(iconScalePercent = percent))
                        }
                    }
                },
                leading = { SettingsRowIcon(SettingRow.IconSize) },
            )
            SettingsDivider()
            SwitchRow(
                label = stringResource(R.string.settings_home_app_labels),
                about = RowAbout.AppLabels,
                description = stringResource(R.string.settings_subtitle_app_labels),
                checked = layout.showLabels,
                onCheckedChange = { isOn ->
                    onHomeChange { current -> current.copy(layout = current.layout.copy(showLabels = isOn)) }
                },
                leading = { SettingsRowIcon(SettingRow.AppLabels) },
            )
        }
        SettingsSectionLabel(
            title = stringResource(R.string.builtin_widget_clock),
            modifier = Modifier.onPlaced { coordinates -> clockAnchor = coordinates.positionInParent().y.roundToInt() },
        )
        SettingsCard {
            ChoiceRow(
                label = stringResource(R.string.settings_home_clock_face),
                about = RowAbout.ClockFace,
                options = ClockFace.entries,
                selected = home.clockFace,
                optionLabel = { face -> stringResource(clockFaceLabel(face)) },
                onSelect = { face -> onHomeChange { current -> current.copy(clockFace = face) } },
                leading = { SettingsRowIcon(SettingRow.ClockFace) },
            )
            SettingsDivider()
            SwitchRow(
                label = stringResource(R.string.settings_home_next_alarm),
                about = RowAbout.NextAlarm,
                description = stringResource(R.string.settings_home_next_alarm_description),
                checked = home.showNextAlarm,
                onCheckedChange = { isOn -> onHomeChange { current -> current.copy(showNextAlarm = isOn) } },
                leading = { SettingsRowIcon(SettingRow.NextAlarm) },
            )
            SettingsDivider()
            SwitchRow(
                label = stringResource(R.string.settings_home_battery),
                about = RowAbout.ClockBattery,
                description = stringResource(R.string.settings_home_battery_description),
                checked = home.showBattery,
                onCheckedChange = { isOn -> onHomeChange { current -> current.copy(showBattery = isOn) } },
                leading = { SettingsRowIcon(SettingRow.ClockBattery) },
            )
        }
        SettingsSection(title = stringResource(R.string.settings_section_home)) {
            SwitchRow(
                label = stringResource(R.string.settings_home_hide_status_bar),
                about = RowAbout.HideStatusBar,
                description = stringResource(R.string.settings_home_hide_status_bar_description),
                checked = home.hideStatusBar,
                onCheckedChange = { isOn -> onHomeChange { current -> current.copy(hideStatusBar = isOn) } },
                leading = { SettingsRowIcon(SettingRow.HideStatusBar) },
            )
        }
        SettingsSection(title = stringResource(R.string.builtin_widget_calendar)) {
            SwitchRow(
                label = stringResource(R.string.settings_home_all_day_events),
                about = RowAbout.AllDayEvents,
                description = stringResource(R.string.settings_home_all_day_events_description),
                checked = home.showAllDayEvents,
                onCheckedChange = { isOn -> onHomeChange { current -> current.copy(showAllDayEvents = isOn) } },
                leading = { SettingsRowIcon(SettingRow.AllDayEvents) },
            )
        }
        WeatherSettingsSection(home = home, onlineResults = onlineResults, onHomeChange = onHomeChange)
        Spacer(Modifier.height(V2Spacing.pageTailHome))
    }
}
