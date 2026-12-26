package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.settings.WeatherPlace
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2ActionButton
import com.vijayabaskar.nlauncher.ui.components.V2SettingsRow
import com.vijayabaskar.nlauncher.ui.components.V2SettingsTrailing
import com.vijayabaskar.nlauncher.ui.components.V2TextField
import com.vijayabaskar.nlauncher.weather.PlaceMatch
import com.vijayabaskar.nlauncher.weather.typedCoordinates
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Where a town search stands in the dialog. */
private sealed interface CitySearch {
    data object Idle : CitySearch
    data object Blank : CitySearch
    data object Searching : CitySearch
    data object NeedsOnline : CitySearch
    data object Failed : CitySearch
    data class Found(val matches: List<PlaceMatch>) : CitySearch
}

/**
 * Picks the weather's place: typed coordinates are used as they are, with nothing sent; a town
 * name is looked up once per tap on Search, and only while online results are on ([searchReady]).
 * [search] returns null when the lookup could not be made. A place closes the dialog: [onDismiss]
 * runs, then [onUse].
 */
@Composable
internal fun WeatherCityDialog(
    searchReady: Boolean,
    search: suspend (String) -> List<PlaceMatch>?,
    onUse: (WeatherPlace) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf("") }
    var state by remember { mutableStateOf<CitySearch>(CitySearch.Idle) }
    var running by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    fun SettingsDialogScope.submit() {
        val coordinates = typedCoordinates(text)
        if (coordinates != null) {
            closeThen { onUse(coordinates) }
            return
        }
        // A new search, or none, replaces the one still running, whose answer would be for older text.
        running?.cancel()
        if (text.isBlank()) {
            state = CitySearch.Blank
            return
        }
        if (!searchReady) {
            state = CitySearch.NeedsOnline
            return
        }
        state = CitySearch.Searching
        val query = text
        running = scope.launch {
            val matches = search(query)
            state = if (matches == null) CitySearch.Failed else CitySearch.Found(matches)
        }
    }
    SettingsDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.weather_city_title),
        confirmButton = {
            V2ActionButton(label = stringResource(R.string.weather_city_search), onClick = { submit() })
        },
        dismissButton = { CancelButton() },
        text = {
            val focusRequester = remember { FocusRequester() }
            LaunchedEffect(Unit) { focusRequester.requestFocus() }
            Column(verticalArrangement = Arrangement.spacedBy(V2Spacing.stackGap)) {
                V2TextField(
                    value = text,
                    onValueChange = { typed ->
                        text = typed.take(MAX_CITY_QUERY_LENGTH)
                        if (state !is CitySearch.Found && state != CitySearch.Searching) state = CitySearch.Idle
                    },
                    label = stringResource(R.string.weather_city_field),
                    supportingText = stringResource(if (state == CitySearch.Blank) R.string.weather_city_blank else R.string.weather_city_hint),
                    isError = state == CitySearch.Blank,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { submit() }),
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                )
                CityResults(state, onUse = { place -> closeThen { onUse(place) } })
            }
        },
    )
}

@Composable
private fun CityResults(state: CitySearch, onUse: (WeatherPlace) -> Unit) {
    val colors = LauncherTheme.colors
    val note = when (state) {
        CitySearch.NeedsOnline -> R.string.weather_city_needs_online
        CitySearch.Failed -> R.string.weather_city_failed
        is CitySearch.Found -> if (state.matches.isEmpty()) R.string.weather_city_none else null
        CitySearch.Searching -> R.string.weather_city_searching
        // The field says so itself.
        CitySearch.Idle, CitySearch.Blank -> null
    }
    if (note != null) {
        Text(text = stringResource(note), style = LauncherTheme.typography.subtitle, color = colors.text2)
    }
    if (state is CitySearch.Found && state.matches.isNotEmpty()) {
        // Results to act on, not a choice already made, so no row carries a mark.
        SettingsCard {
            state.matches.forEachIndexed { index, match ->
                if (index > 0) SettingsDivider()
                V2SettingsRow(
                    title = match.title,
                    subtitle = match.detail.ifEmpty { null },
                    trailing = V2SettingsTrailing.None,
                    onClick = { onUse(match.place) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        Text(text = stringResource(R.string.weather_city_source), style = LauncherTheme.typography.smallLabel, color = colors.text2)
    }
}

private const val MAX_CITY_QUERY_LENGTH = 100
