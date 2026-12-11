package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.settings.HomeSettings

/** Badges and the media card. Both read the phone's notifications. */
@Composable
internal fun NotificationsSection(home: HomeSettings, onHomeChange: HomeChange) {
    SettingsSection(title = stringResource(R.string.settings_section_notifications)) {
        SwitchRow(
            label = stringResource(R.string.settings_home_badges),
            description = stringResource(R.string.settings_home_badges_description),
            checked = home.showBadges,
            onCheckedChange = { isOn -> onHomeChange { current -> current.copy(showBadges = isOn) } },
        )
        SettingsDivider()
        SwitchRow(
            label = stringResource(R.string.settings_home_media),
            description = stringResource(R.string.settings_home_media_description),
            checked = home.showMedia,
            onCheckedChange = { isOn -> onHomeChange { current -> current.copy(showMedia = isOn) } },
        )
    }
}
