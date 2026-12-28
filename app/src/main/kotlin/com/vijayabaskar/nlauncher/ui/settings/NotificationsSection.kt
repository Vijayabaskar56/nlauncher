package com.vijayabaskar.nlauncher.ui.settings

import com.vijayabaskar.nlauncher.ui.SettingRow
import com.vijayabaskar.nlauncher.ui.components.V2SettingsTrailing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.notifications.hasNotificationAccess
import com.vijayabaskar.nlauncher.notifications.openNotificationAccessSettings
import com.vijayabaskar.nlauncher.settings.HomeSettings

/**
 * Badges, the media card and the players it follows. All read the phone's notifications, so access
 * comes first. [players] names and draws the apps whose playback can be left out.
 */
@Composable
internal fun NotificationsSection(
    home: HomeSettings,
    onHomeChange: HomeChange,
    showTitle: Boolean = true,
    players: SearchAppChoices = SearchAppChoices.None,
) {
    val context = LocalContext.current
    var choosingPlayers by rememberSaveable { mutableStateOf(false) }
    var hasAccess by remember { mutableStateOf(hasNotificationAccess(context)) }
    // The user grants access on a system page, so look again whenever they come back.
    LifecycleResumeEffect(context) {
        hasAccess = hasNotificationAccess(context)
        onPauseOrDispose {}
    }
    val needsAccess = stringResource(R.string.settings_needs_notification_access)

    SettingsSection(title = stringResource(R.string.settings_section_notifications), showTitle = showTitle) {
        val title = stringResource(R.string.settings_notification_access)
        if (hasAccess) {
            NavigationRow(
                label = title,
                about = RowAbout.NotificationAccess,
                description = stringResource(R.string.settings_notification_access_granted),
                onClick = { openNotificationAccessSettings(context) },
                leading = { SettingsRowIcon(SettingRow.NotificationAccess) },
            )
        } else {
            SettingsRow(
                title = title,
                about = RowAbout.NotificationAccess,
                subtitle = stringResource(R.string.settings_notification_access_missing),
                trailing = V2SettingsTrailing.None,
                leading = { SettingsRowIcon(SettingRow.NotificationAccess) },
                action = {
                    val allow = stringResource(R.string.access_allow)
                    NamedActionButton(
                        label = allow,
                        spokenLabel = "$allow, $title",
                        onClick = { openNotificationAccessSettings(context) },
                        compact = true,
                    )
                },
            )
        }
        SettingsDivider()
        SwitchRow(
            label = stringResource(R.string.settings_home_badges),
            about = RowAbout.Badges,
            description = if (hasAccess) stringResource(R.string.settings_home_badges_description) else needsAccess,
            checked = home.showBadges,
            onCheckedChange = { isOn -> onHomeChange { current -> current.copy(showBadges = isOn) } },
            waiting = !hasAccess,
            leading = { SettingsRowIcon(SettingRow.Badges) },
        )
        SettingsDivider()
        SwitchRow(
            label = stringResource(R.string.settings_home_media),
            about = RowAbout.MediaCard,
            description = if (hasAccess) stringResource(R.string.settings_home_media_description) else needsAccess,
            checked = home.showMedia,
            onCheckedChange = { isOn -> onHomeChange { current -> current.copy(showMedia = isOn) } },
            waiting = !hasAccess,
            leading = { SettingsRowIcon(SettingRow.MediaCard) },
        )
        SettingsDivider()
        NavigationRow(
            label = stringResource(R.string.settings_music_players),
            about = RowAbout.MusicPlayers,
            description = if (hasAccess) musicPlayersSummary(home.ignoredPlayers, players) else needsAccess,
            onClick = { choosingPlayers = true },
            showChevron = false,
            waiting = !hasAccess,
            leading = { SettingsRowIcon(SettingRow.MusicPlayers) },
        )
    }

    if (choosingPlayers) {
        MusicPlayersSheet(
            ignored = home.ignoredPlayers,
            apps = players,
            onFollowedChange = { packageName, isFollowed ->
                onHomeChange { current ->
                    val ignored = current.ignoredPlayers
                    current.copy(ignoredPlayers = if (isFollowed) ignored - packageName else ignored + packageName)
                }
            },
            onDismiss = { choosingPlayers = false },
        )
    }
}
