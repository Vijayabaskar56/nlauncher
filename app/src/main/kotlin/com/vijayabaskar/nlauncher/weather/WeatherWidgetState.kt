package com.vijayabaskar.nlauncher.weather

import com.vijayabaskar.nlauncher.settings.WeatherLocationMode
import com.vijayabaskar.nlauncher.settings.WeatherPlace
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/** Everything the widget's state depends on, gathered by the weather service. */
data class WeatherInputs(
    /** The weather switch and online results both on. */
    val enabled: Boolean,
    val mode: WeatherLocationMode,
    val place: WeatherPlace?,
    val locationGranted: Boolean,
    /** The phone's last coarse location as a cell, or null before one is known. */
    val deviceCell: WeatherCell?,
    /** A location lookup is running. */
    val locating: Boolean,
    val stored: StoredForecast?,
    val fetching: Boolean,
    val lastRefreshFailed: Boolean,
) {
    /** The cell to fetch, or null while weather is off or no place is known. */
    val targetCell: WeatherCell?
        get() = when {
            !enabled -> null
            mode == WeatherLocationMode.Manual -> place?.let(WeatherCell::of)
            !locationGranted -> null
            else -> deviceCell
        }
}

/** What the widget draws. */
sealed interface WeatherWidgetState {
    /** Weather or online results are off: nothing is fetched and nothing stored is shown. */
    data object Off : WeatherWidgetState

    /** Following the phone's location without the permission to read it. */
    data object NeedsPermission : WeatherWidgetState

    /** Set to a chosen place, but none is chosen. */
    data object NeedsCity : WeatherWidgetState

    data object Locating : WeatherWidgetState

    /** The phone has no location to give, even with the permission. */
    data object NoLocation : WeatherWidgetState

    data object Loading : WeatherWidgetState

    /** Nothing to show and the last request failed. */
    data object Failed : WeatherWidgetState

    data class Ready(
        val report: WeatherReport,
        /** Where the forecast is for, for the tap that opens a fuller one. */
        val cell: WeatherCell,
        /** The chosen place's name; null when following the phone. */
        val placeName: String?,
        /** How old the forecast is, shown when it is old or a refresh failed; null while it is current. */
        val age: Duration?,
    ) : WeatherWidgetState
}

/** Past this age a forecast says how old it is even while refreshes have not failed. */
val SHOW_AGE_AFTER: Duration = Duration.ofHours(3)

/**
 * What the widget shows at [now] in [zone]. A stored forecast shows only for the place being
 * followed, or while the phone's location is still being looked up, so a new city never shows the
 * last one's weather. Its age shows once a refresh has failed or it has grown old.
 */
fun weatherWidgetState(inputs: WeatherInputs, now: Instant, zone: ZoneId): WeatherWidgetState {
    if (!inputs.enabled) return WeatherWidgetState.Off
    if (inputs.mode == WeatherLocationMode.Manual && inputs.place == null) return WeatherWidgetState.NeedsCity
    if (inputs.mode == WeatherLocationMode.Device && !inputs.locationGranted) return WeatherWidgetState.NeedsPermission

    val target = inputs.targetCell
    val stored = inputs.stored?.takeIf { forecast -> target == null || forecast.cell == target }
    val report = stored?.forecast()?.let { forecast -> weatherReport(forecast, now, zone) }
    if (stored != null && report != null) {
        val age = Duration.between(stored.fetchedAt, now).coerceAtLeast(Duration.ZERO)
        val showAge = age >= SHOW_AGE_AFTER || (inputs.lastRefreshFailed && age >= MIN_REFRESH_INTERVAL)
        val placeName = inputs.place?.name?.takeIf { inputs.mode == WeatherLocationMode.Manual }
        return WeatherWidgetState.Ready(report, stored.cell, placeName, if (showAge) age else null)
    }
    return when {
        target == null && inputs.locating -> WeatherWidgetState.Locating
        target == null -> WeatherWidgetState.NoLocation
        inputs.fetching -> WeatherWidgetState.Loading
        inputs.lastRefreshFailed -> WeatherWidgetState.Failed
        else -> WeatherWidgetState.Loading
    }
}

private fun Duration.coerceAtLeast(minimum: Duration): Duration = if (this < minimum) minimum else this
