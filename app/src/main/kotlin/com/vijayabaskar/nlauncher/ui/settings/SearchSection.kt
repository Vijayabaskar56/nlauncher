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
import com.vijayabaskar.nlauncher.theme.LauncherTheme

/** The engine an unprefixed web search uses. */
@Composable
internal fun SearchSection(selected: SearchEngine, onSearchEngineChange: (SearchEngine) -> Unit) {
    var isChoosing by rememberSaveable { mutableStateOf(false) }

    SettingsSection(title = stringResource(R.string.settings_section_search)) {
        NavigationRow(
            label = stringResource(R.string.settings_search_engine),
            description = selected.displayName,
            onClick = { isChoosing = true },
        )
    }

    if (isChoosing) {
        SearchEngineDialog(
            selected = selected,
            onSelect = { engine ->
                onSearchEngineChange(engine)
                isChoosing = false
            },
            onDismiss = { isChoosing = false },
        )
    }
}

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
