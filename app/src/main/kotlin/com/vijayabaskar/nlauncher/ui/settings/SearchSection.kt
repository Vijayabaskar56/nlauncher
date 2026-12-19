package com.vijayabaskar.nlauncher.ui.settings

import com.vijayabaskar.nlauncher.ui.SettingRow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.commands.SearchEngine
import com.vijayabaskar.nlauncher.commands.defaultSearchEngines
import com.vijayabaskar.nlauncher.settings.AllAppsLayout
import com.vijayabaskar.nlauncher.settings.AppListOrder
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.ui.components.V2ActionButton
import com.vijayabaskar.nlauncher.ui.components.V2ActionStyle

/** The engine an unprefixed web search uses, how the app list is ordered and how usage is learned. */
@Composable
internal fun SearchSection(
    searchEngine: SearchEngine,
    appListOrder: AppListOrder,
    learnFromUsage: Boolean,
    onSearchEngineChange: (SearchEngine) -> Unit,
    onAppListOrderChange: (AppListOrder) -> Unit,
    onLearnFromUsageChange: (Boolean) -> Unit,
    onClearUsageHistory: () -> Unit,
    showTitle: Boolean = true,
    allAppsLayout: AllAppsLayout = AllAppsLayout.List,
    onAllAppsLayoutChange: (AllAppsLayout) -> Unit = {},
) {
    var isChoosing by rememberSaveable { mutableStateOf(false) }
    var isConfirmingClear by rememberSaveable { mutableStateOf(false) }
    val colors = LauncherTheme.colors

    SettingsSection(title = stringResource(R.string.settings_section_search), showTitle = showTitle) {
        NavigationRow(
            label = stringResource(R.string.settings_search_engine),
            description = searchEngine.displayName,
            onClick = { isChoosing = true },
            leading = { SettingsRowIcon(SettingRow.SearchEngine) },
        )
        SettingsDivider()
        ChoiceRow(
            label = stringResource(R.string.settings_app_order),
            options = AppListOrder.entries,
            selected = appListOrder,
            optionLabel = { order -> appListOrderLabel(order) },
            onSelect = onAppListOrderChange,
            leading = { SettingsRowIcon(SettingRow.AppOrder) },
        )
        SettingsDivider()
        ChoiceRow(
            label = stringResource(R.string.settings_all_apps_layout),
            options = AllAppsLayout.entries,
            selected = allAppsLayout,
            optionLabel = { layout -> allAppsLayoutLabel(layout) },
            onSelect = onAllAppsLayoutChange,
            leading = { SettingsRowIcon(SettingRow.AllAppsLayout) },
        )
        SettingsDivider()
        SwitchRow(
            label = stringResource(R.string.settings_learn_usage),
            description = stringResource(R.string.settings_learn_usage_description),
            checked = learnFromUsage,
            onCheckedChange = onLearnFromUsageChange,
            leading = { SettingsRowIcon(SettingRow.LearnFromUsage) },
        )
        SettingsDivider()
        NavigationRow(
            label = stringResource(R.string.settings_clear_usage),
            onClick = { isConfirmingClear = true },
            showChevron = false,
            labelColor = colors.accent,
            leading = { SettingsRowIcon(SettingRow.ClearUsage, colors.accent) },
        )
    }

    if (isChoosing) {
        SearchEngineDialog(
            selected = searchEngine,
            onSelect = { engine ->
                onSearchEngineChange(engine)
                isChoosing = false
            },
            onDismiss = { isChoosing = false },
        )
    }

    if (isConfirmingClear) {
        ConfirmDialog(
            title = stringResource(R.string.settings_clear_usage_title),
            message = stringResource(R.string.settings_clear_usage_message),
            confirmLabel = stringResource(R.string.settings_clear_usage_confirm),
            destructive = true,
            onConfirm = {
                isConfirmingClear = false
                onClearUsageHistory()
            },
            onDismiss = { isConfirmingClear = false },
        )
    }
}

@Composable
private fun appListOrderLabel(order: AppListOrder): String = stringResource(
    when (order) {
        AppListOrder.Alphabetical -> R.string.settings_app_order_az
        AppListOrder.ReverseAlphabetical -> R.string.settings_app_order_za
        AppListOrder.MostUsed -> R.string.settings_app_order_most_used
    },
)

@Composable
private fun allAppsLayoutLabel(layout: AllAppsLayout): String = stringResource(
    when (layout) {
        AllAppsLayout.List -> R.string.settings_all_apps_layout_list
        AllAppsLayout.Grid -> R.string.settings_all_apps_layout_grid
    },
)

@Composable
private fun SearchEngineDialog(
    selected: SearchEngine,
    onSelect: (SearchEngine) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LauncherTheme.colors
    SettingsDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.settings_search_engine),
        dismissButton = {
            V2ActionButton(
                label = stringResource(R.string.settings_cancel),
                onClick = onDismiss,
                style = V2ActionStyle.Secondary,
            )
        },
        text = {
            RadioGroup {
                defaultSearchEngines.forEach { engine ->
                    RadioRow(
                        label = engine.displayName,
                        selected = engine == selected,
                        onClick = { onSelect(engine) },
                    )
                }
            }
        },
    )
}
