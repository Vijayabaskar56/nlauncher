package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.settings.IconSettings
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.settings.resetAppearance
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.ui.SettingRow
import com.vijayabaskar.nlauncher.ui.components.V2SettingsTrailing

/** A settings page with a back header and scrolled content. */
@Composable
internal fun SettingsSectionPage(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    SettingsScrollPage(title = title, onBack = onBack, modifier = modifier, content = content)
}

private enum class PendingReset { Appearance, Icons }

/** About: the launcher version and the existing appearance and icon reset actions. */
@Composable
internal fun SettingsAboutPage(
    versionLabel: String,
    onThemeChange: (transform: (ThemeSettings) -> ThemeSettings) -> Unit,
    onIconsChange: (transform: (IconSettings) -> IconSettings) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var pendingReset by rememberSaveable { mutableStateOf<PendingReset?>(null) }
    val colors = LauncherTheme.colors
    SettingsSectionPage(
        title = stringResource(R.string.settings_title_about),
        onBack = onBack,
        modifier = modifier,
    ) {
        SettingsSection(title = stringResource(R.string.settings_title_about), showTitle = false) {
            SettingsRow(
                title = stringResource(R.string.settings_about_version),
                about = RowAbout.Version,
                subtitle = stringResource(R.string.app_name),
                trailing = V2SettingsTrailing.ValueOnly,
                value = versionLabel,
                leading = { SettingsRowIcon(SettingRow.Version) },
            )
        }
        SettingsSection(title = stringResource(R.string.settings_section_reset), showTitle = true) {
            NavigationRow(
                label = stringResource(R.string.settings_reset_appearance),
                about = RowAbout.ResetAppearance,
                onClick = { pendingReset = PendingReset.Appearance },
                showChevron = false,
                labelColor = colors.accent,
                leading = { SettingsRowIcon(SettingRow.ResetAppearance, colors.accent) },
            )
            SettingsDivider()
            NavigationRow(
                label = stringResource(R.string.settings_reset_icons),
                about = RowAbout.ResetIcons,
                onClick = { pendingReset = PendingReset.Icons },
                showChevron = false,
                labelColor = colors.accent,
                leading = { SettingsRowIcon(SettingRow.ResetIcons, colors.accent) },
            )
        }
    }

    when (pendingReset) {
        PendingReset.Appearance -> ConfirmDialog(
            title = stringResource(R.string.settings_reset_appearance_title),
            message = stringResource(R.string.settings_reset_appearance_message),
            confirmLabel = stringResource(R.string.settings_reset_confirm),
            destructive = true,
            onConfirm = {
                pendingReset = null
                onThemeChange { theme -> theme.resetAppearance() }
            },
            onDismiss = { pendingReset = null },
        )
        PendingReset.Icons -> ConfirmDialog(
            title = stringResource(R.string.settings_reset_icons_title),
            message = stringResource(R.string.settings_reset_icons_message),
            confirmLabel = stringResource(R.string.settings_reset_confirm),
            destructive = true,
            onConfirm = {
                pendingReset = null
                onIconsChange { IconSettings() }
            },
            onDismiss = { pendingReset = null },
        )
        null -> Unit
    }
}
