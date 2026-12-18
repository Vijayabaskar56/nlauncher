package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.settings.IconSettings
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.settings.resetAppearance
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2PageHeader
import com.vijayabaskar.nlauncher.ui.components.V2SettingsDivider
import com.vijayabaskar.nlauncher.ui.components.V2SettingsRow
import com.vijayabaskar.nlauncher.ui.components.V2SettingsTrailing

/** A v2 page with a back header, scrolled content and the page ground. */
@Composable
internal fun SettingsSectionPage(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scrollState = rememberScrollState()
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(LauncherTheme.colors.bg)
            .verticalScroll(scrollState)
            .padding(top = V2Spacing.pageTopPadding),
    ) {
        V2PageHeader(
            title = title,
            onBack = onBack,
            backDescription = stringResource(R.string.settings_back),
            modifier = Modifier.padding(horizontal = V2Spacing.pageMargin),
        )
        Spacer(Modifier.height(V2Spacing.pageTitleGap))
        content()
        Spacer(Modifier.height(V2Spacing.pageTailSection))
    }
}

/** A detail page whose own composable scrolls its content, such as the palette editor. */
@Composable
internal fun SettingsDetailPage(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxSize().background(LauncherTheme.colors.bg)) {
        V2PageHeader(
            title = title,
            onBack = onBack,
            backDescription = stringResource(R.string.settings_back),
            modifier = Modifier.padding(
                start = V2Spacing.pageMargin,
                end = V2Spacing.pageMargin,
                top = V2Spacing.pageTopPadding,
            ),
        )
        Spacer(Modifier.height(V2Spacing.pageTitleGap))
        content()
    }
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
            V2SettingsRow(
                title = stringResource(R.string.settings_title_about),
                subtitle = stringResource(R.string.app_name),
                trailing = V2SettingsTrailing.ValueOnly,
                value = versionLabel,
                leading = { V2Icon(V2Glyphs.Info, V2Spacing.pageGlyph, colors.text) },
            )
        }
        Spacer(Modifier.height(V2Spacing.pageTailSection))
        SettingsSection(title = stringResource(R.string.settings_section_reset), showTitle = true) {
            NavigationRow(
                label = stringResource(R.string.settings_reset_appearance),
                onClick = { pendingReset = PendingReset.Appearance },
                showChevron = false,
                labelColor = colors.accent,
                leading = { V2Icon(V2Glyphs.Palette, V2Spacing.pageGlyph, colors.accent) },
            )
            V2SettingsDivider()
            NavigationRow(
                label = stringResource(R.string.settings_reset_icons),
                onClick = { pendingReset = PendingReset.Icons },
                showChevron = false,
                labelColor = colors.accent,
                leading = { V2Icon(V2Glyphs.Widgets, V2Spacing.pageGlyph, colors.accent) },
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
