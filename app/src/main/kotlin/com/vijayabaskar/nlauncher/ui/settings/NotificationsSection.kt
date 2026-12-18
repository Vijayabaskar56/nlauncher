package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.notifications.hasNotificationAccess
import com.vijayabaskar.nlauncher.notifications.openNotificationAccessSettings
import com.vijayabaskar.nlauncher.settings.HomeSettings

/** Badges and the media card. Both read the phone's notifications, so access comes first. */
@Composable
internal fun NotificationsSection(home: HomeSettings, onHomeChange: HomeChange, showTitle: Boolean = true) {
    val context = LocalContext.current
    var hasAccess by remember { mutableStateOf(hasNotificationAccess(context)) }
    // The user grants access on a system page, so look again whenever they come back.
    LifecycleResumeEffect(context) {
        hasAccess = hasNotificationAccess(context)
        onPauseOrDispose {}
    }
    val needsAccess = stringResource(R.string.settings_needs_notification_access)

    SettingsSection(title = stringResource(R.string.settings_section_notifications), showTitle = showTitle) {
        NavigationRow(
            label = stringResource(R.string.settings_notification_access),
            description = stringResource(
                if (hasAccess) R.string.settings_notification_access_granted else R.string.settings_notification_access_missing,
            ),
            onClick = { openNotificationAccessSettings(context) },
            needsAttention = !hasAccess,
            leading = { V2Icon(V2Glyphs.Bell, V2Spacing.pageGlyph, LauncherTheme.colors.text) },
        )
        SettingsDivider()
        SwitchRow(
            label = stringResource(R.string.settings_home_badges),
            description = if (hasAccess) stringResource(R.string.settings_home_badges_description) else needsAccess,
            checked = home.showBadges,
            onCheckedChange = { isOn -> onHomeChange { current -> current.copy(showBadges = isOn) } },
            leading = { V2Icon(V2Glyphs.Bell, V2Spacing.pageGlyph, LauncherTheme.colors.text) },
        )
        SettingsDivider()
        SwitchRow(
            label = stringResource(R.string.settings_home_media),
            description = if (hasAccess) stringResource(R.string.settings_home_media_description) else needsAccess,
            checked = home.showMedia,
            onCheckedChange = { isOn -> onHomeChange { current -> current.copy(showMedia = isOn) } },
            leading = { V2Icon(V2Glyphs.Play, V2Spacing.pageGlyph, LauncherTheme.colors.text) },
        )
    }
}
