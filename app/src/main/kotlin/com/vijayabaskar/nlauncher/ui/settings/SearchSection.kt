package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.commands.SearchEngine
import com.vijayabaskar.nlauncher.commands.defaultSearchEngines
import com.vijayabaskar.nlauncher.settings.AppListOrder
import com.vijayabaskar.nlauncher.theme.LauncherTheme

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
) {
    var isChoosing by rememberSaveable { mutableStateOf(false) }
    var isConfirmingClear by rememberSaveable { mutableStateOf(false) }
    val colors = LauncherTheme.colors

    SettingsSection(title = stringResource(R.string.settings_section_search)) {
        NavigationRow(
            label = stringResource(R.string.settings_search_engine),
            description = searchEngine.displayName,
            onClick = { isChoosing = true },
        )
        SettingsDivider()
        ChoiceRow(
            label = stringResource(R.string.settings_app_order),
            options = AppListOrder.entries,
            selected = appListOrder,
            optionLabel = { order -> appListOrderLabel(order) },
            onSelect = onAppListOrderChange,
        )
        SettingsDivider()
        SwitchRow(
            label = stringResource(R.string.settings_learn_usage),
            description = stringResource(R.string.settings_learn_usage_description),
            checked = learnFromUsage,
            onCheckedChange = onLearnFromUsageChange,
        )
        SettingsDivider()
        NavigationRow(
            label = stringResource(R.string.settings_clear_usage),
            onClick = { isConfirmingClear = true },
            showChevron = false,
            labelColor = colors.red,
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
private fun SearchEngineDialog(
    selected: SearchEngine,
    onSelect: (SearchEngine) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LauncherTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.settings_cancel),
                    style = LauncherTheme.typography.title,
                    color = colors.textSecondary,
                )
            }
        },
        title = { Text(text = stringResource(R.string.settings_search_engine), style = LauncherTheme.typography.heading) },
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
        shape = LauncherTheme.shapes.panel,
        containerColor = colors.backgroundSecondary,
        titleContentColor = colors.text,
        textContentColor = colors.textSecondary,
    )
}
