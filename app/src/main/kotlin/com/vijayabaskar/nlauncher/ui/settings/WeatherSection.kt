package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.os.ConfigurationCompat
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.TemperatureUnitChoice
import com.vijayabaskar.nlauncher.settings.WeatherLocationMode
import com.vijayabaskar.nlauncher.settings.WeatherSettings
import com.vijayabaskar.nlauncher.ui.SettingRow
import com.vijayabaskar.nlauncher.ui.components.v2Glyph
import com.vijayabaskar.nlauncher.ui.home.builtin.WeatherService
import com.vijayabaskar.nlauncher.weather.TemperatureUnit
import com.vijayabaskar.nlauncher.weather.temperatureUnitFor
import java.util.Locale

/**
 * Settings → Home screen → Weather: the widget's switch, where its forecast is for, and its units.
 * The rows dim while online results are off, like the online sources on the Search page, since
 * weather sends nothing until both are on.
 */
@Composable
internal fun WeatherSettingsSection(home: HomeSettings, onlineResults: Boolean, onHomeChange: HomeChange) {
    val weather = home.weather
    val locale = ConfigurationCompat.getLocales(LocalConfiguration.current)[0] ?: Locale.getDefault()
    var choosingCity by rememberSaveable { mutableStateOf(false) }

    fun change(transform: (WeatherSettings) -> WeatherSettings) {
        onHomeChange { current -> current.copy(weather = transform(current.weather)) }
    }

    SettingsSectionLabel(title = stringResource(R.string.settings_weather_section))
    SettingsCard {
        Column(modifier = Modifier.fillMaxWidth().alpha(if (onlineResults) 1f else WAITING_ALPHA)) {
            SwitchRow(
                label = stringResource(R.string.settings_weather),
                description = stringResource(
                    if (onlineResults) R.string.settings_weather_description else R.string.settings_weather_needs_online,
                ),
                checked = weather.enabled,
                onCheckedChange = { isOn -> change { current -> current.copy(enabled = isOn) } },
                leading = { SettingsRowIcon(SettingRow.Weather) },
            )
            SettingsDivider()
            ChoiceRow(
                label = stringResource(R.string.settings_weather_location),
                options = WeatherLocationMode.entries,
                selected = weather.locationMode,
                optionLabel = { mode -> stringResource(locationModeLabel(mode)) },
                onSelect = { mode ->
                    if (mode == WeatherLocationMode.Manual && weather.place == null) choosingCity = true
                    change { current -> current.copy(locationMode = mode) }
                },
                leading = { SettingsRowIcon(SettingRow.WeatherLocation) },
            )
            if (weather.locationMode == WeatherLocationMode.Manual) {
                SettingsDivider()
                NavigationRow(
                    label = stringResource(R.string.settings_weather_city),
                    description = weather.place?.name ?: stringResource(R.string.settings_weather_city_none),
                    onClick = { choosingCity = true },
                    leading = { SettingsRowIcon(SettingRow.WeatherCity) },
                )
            }
            SettingsDivider()
            ChoiceRow(
                label = stringResource(R.string.settings_weather_units),
                options = TemperatureUnitChoice.entries,
                selected = weather.units,
                optionLabel = { choice -> unitLabel(choice, temperatureUnitFor(locale)) },
                onSelect = { choice -> change { current -> current.copy(units = choice) } },
                leading = { SettingsRowIcon(SettingRow.WeatherUnits) },
            )
        }
    }
    SettingsNote(text = stringResource(R.string.settings_weather_credit))

    if (choosingCity) {
        val context = LocalContext.current
        val service = remember(context) { WeatherService.get(context) }
        WeatherCityDialog(
            searchReady = onlineResults,
            search = { query -> service.places.search(query, locale.language) },
            onUse = { place ->
                choosingCity = false
                change { current -> current.copy(locationMode = WeatherLocationMode.Manual, place = place.sanitizedOrNull()) }
            },
            onDismiss = { choosingCity = false },
        )
    }
}

private fun locationModeLabel(mode: WeatherLocationMode): Int = when (mode) {
    WeatherLocationMode.Device -> R.string.settings_weather_location_device
    WeatherLocationMode.Manual -> R.string.settings_weather_location_manual
}

@Composable
private fun unitLabel(choice: TemperatureUnitChoice, localeUnit: TemperatureUnit): String = when (choice) {
    TemperatureUnitChoice.Auto -> stringResource(R.string.settings_weather_units_auto, stringResource(unitSymbol(localeUnit)))
    TemperatureUnitChoice.Celsius -> stringResource(R.string.settings_weather_units_celsius)
    TemperatureUnitChoice.Fahrenheit -> stringResource(R.string.settings_weather_units_fahrenheit)
}

private fun unitSymbol(unit: TemperatureUnit): Int = when (unit) {
    TemperatureUnit.Celsius -> R.string.settings_weather_units_celsius
    TemperatureUnit.Fahrenheit -> R.string.settings_weather_units_fahrenheit
}

/** A thermometer with two marks: the temperature units. */
internal val ThermometerGlyph: ImageVector = v2Glyph("setting_thermometer") {
    moveTo(9.5f, 13.6f)
    lineTo(9.5f, 5.5f)
    arcToRelative(2.5f, 2.5f, 0f, false, true, 5f, 0f)
    lineTo(14.5f, 13.6f)
    arcToRelative(4f, 4f, 0f, true, true, -5f, 0f)
    close()
    moveTo(12f, 9f)
    lineTo(12f, 17f)
    moveTo(17.5f, 6f)
    lineTo(19.5f, 6f)
    moveTo(17.5f, 9.5f)
    lineTo(19.5f, 9.5f)
}
