package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.settings.HomeSettings

/** Changes the home settings through a transform, like every other settings section. */
internal typealias HomeChange = (transform: (HomeSettings) -> HomeSettings) -> Unit

@Composable
internal fun HomeSection(home: HomeSettings, onHomeChange: HomeChange) {
    SettingsSection(title = stringResource(R.string.settings_section_home)) {
        SwitchRow(
            label = stringResource(R.string.settings_home_clock),
            description = stringResource(R.string.settings_home_clock_description),
            checked = home.showClock,
            onCheckedChange = { isOn -> onHomeChange { current -> current.copy(showClock = isOn) } },
        )
    }
}
