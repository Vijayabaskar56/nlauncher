package com.vijayabaskar.nlauncher.ui.home.builtin

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import com.vijayabaskar.nlauncher.search.RequiredAccess
import com.vijayabaskar.nlauncher.settings.DataStoreSettingsRepository
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import com.vijayabaskar.nlauncher.settings.SettingsRepository
import com.vijayabaskar.nlauncher.settings.TemperatureUnitChoice
import com.vijayabaskar.nlauncher.settings.WeatherLocationMode
import com.vijayabaskar.nlauncher.settings.WeatherPlace
import com.vijayabaskar.nlauncher.system.Permissions
import com.vijayabaskar.nlauncher.system.SystemActions
import com.vijayabaskar.nlauncher.ui.OnlineServices
import com.vijayabaskar.nlauncher.weather.DeviceLocator
import com.vijayabaskar.nlauncher.weather.MetForecastSource
import com.vijayabaskar.nlauncher.weather.PlaceSearchSource
import com.vijayabaskar.nlauncher.weather.RefreshOutcome
import com.vijayabaskar.nlauncher.weather.StoredForecast
import com.vijayabaskar.nlauncher.weather.WeatherCell
import com.vijayabaskar.nlauncher.weather.WeatherInputs
import com.vijayabaskar.nlauncher.weather.WeatherStore
import com.vijayabaskar.nlauncher.weather.yrForecastUrl
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File

/** What the widget draws from: the state's inputs and the unit setting. */
internal data class WeatherSnapshot(val inputs: WeatherInputs, val units: TemperatureUnitChoice)

/**
 * The weather widget's data, one per process so every placed weather widget shares one forecast,
 * one location lookup and the shared online client. Nothing is sent until a widget asks
 * ([keepFresh]), and never while weather or online results are off.
 */
internal class WeatherService(
    private val settingsRepository: SettingsRepository,
    private val granted: StateFlow<Set<RequiredAccess>>,
    private val refreshGranted: () -> Unit,
    private val currentCell: suspend () -> WeatherCell?,
    private val forecasts: MetForecastSource,
    val places: PlaceSearchSource,
) {
    private val refreshLock = Mutex()

    private data class Progress(
        val deviceCell: WeatherCell? = null,
        val locating: Boolean = false,
        val stored: StoredForecast? = null,
        val fetching: Boolean = false,
        val lastRefreshFailed: Boolean = false,
        val loaded: Boolean = false,
    )

    private val progress = MutableStateFlow(Progress())

    val snapshot: Flow<WeatherSnapshot> = combine(settingsRepository.settings, granted, progress) { settings, granted, current ->
        val weather = settings.home.weather
        WeatherSnapshot(
            inputs = WeatherInputs(
                enabled = settings.weatherReady(),
                mode = weather.locationMode,
                place = weather.place,
                locationGranted = RequiredAccess.Location in granted,
                deviceCell = current.deviceCell,
                locating = current.locating,
                stored = current.stored,
                fetching = current.fetching,
                lastRefreshFailed = current.lastRefreshFailed,
            ),
            units = weather.units,
        )
    }

    /**
     * Keeps the forecast current while the caller runs: at once, again whenever the switches, the
     * place or the permission change, and every [CHECK_INTERVAL_MS] after. A check sends nothing
     * until the stored forecast's time is up.
     */
    suspend fun keepFresh() {
        refreshGranted()
        val triggers = combine(settingsRepository.settings, granted) { settings, granted ->
            val weather = settings.home.weather
            listOf(settings.weatherReady(), weather.locationMode, weather.place, RequiredAccess.Location in granted)
        }.distinctUntilChanged()
        triggers.collectLatest {
            while (true) {
                refresh(force = false)
                delay(CHECK_INTERVAL_MS)
            }
        }
    }

    /** Looks the place up and brings its forecast up to date. [force] retries at once after a failure. */
    suspend fun refresh(force: Boolean) = refreshLock.withLock {
        if (!progress.value.loaded) {
            val stored = forecasts.load()
            progress.update { current -> current.copy(stored = stored, loaded = true) }
        }
        val settings = settingsRepository.settings.first()
        if (!settings.weatherReady()) return@withLock
        val weather = settings.home.weather
        val cell = when (weather.locationMode) {
            WeatherLocationMode.Manual -> weather.place?.let(WeatherCell::of)
            WeatherLocationMode.Device -> if (RequiredAccess.Location in granted.value) locate() else null
        } ?: return@withLock
        progress.update { current -> current.copy(fetching = true) }
        val outcome = try {
            forecasts.refresh(cell, force)
        } finally {
            progress.update { current -> current.copy(fetching = false) }
        }
        progress.update { current ->
            current.copy(stored = outcome.stored, lastRefreshFailed = outcome.kind == RefreshOutcome.Kind.Failed)
        }
    }

    /** Saves [place] as the forecast's place and switches to it. */
    suspend fun useCity(place: WeatherPlace) {
        settingsRepository.update { current ->
            val weather = current.home.weather.copy(locationMode = WeatherLocationMode.Manual, place = place.sanitizedOrNull())
            current.copy(home = current.home.copy(weather = weather))
        }
    }

    val weatherSearchReady: Flow<Boolean> = settingsRepository.settings.map { settings -> settings.onlineResults }

    private suspend fun locate(): WeatherCell? {
        progress.update { current -> current.copy(locating = true) }
        val found = try {
            currentCell()
        } finally {
            progress.update { current -> current.copy(locating = false) }
        }
        if (found != null) progress.update { current -> current.copy(deviceCell = found) }
        return found ?: progress.value.deviceCell
    }

    companion object {
        /** Under `noBackupFilesDir`: never in the cloud backup, and not cleared with the cache. */
        private const val FORECAST_FILE = "weather/forecast.json"
        private const val CHECK_INTERVAL_MS = 5 * 60 * 1000L

        @Volatile
        private var instance: WeatherService? = null

        fun get(context: Context): WeatherService = instance ?: synchronized(this) {
            instance ?: create(context.applicationContext).also { built -> instance = built }
        }

        private fun create(appContext: Context): WeatherService {
            val http = OnlineServices.get(appContext).http
            val permissions = Permissions.getInstance(appContext)
            return WeatherService(
                settingsRepository = DataStoreSettingsRepository.getInstance(appContext),
                granted = permissions.granted,
                refreshGranted = permissions::refresh,
                currentCell = DeviceLocator(appContext)::currentCell,
                forecasts = MetForecastSource(http, WeatherStore(File(appContext.noBackupFilesDir, FORECAST_FILE))),
                places = PlaceSearchSource(http),
            )
        }
    }
}

/** Weather sends nothing unless both its own switch and the online-results gate are on. */
internal fun LauncherSettings.weatherReady(): Boolean = home.weather.enabled && onlineResults

/** The category a weather app may declare on its launcher activity; few do, so yr.no is the fallback. */
private const val CATEGORY_APP_WEATHER = "android.intent.category.APP_WEATHER"

/** Opens the phone's weather app when one says it is one, else MET's yr.no page for [cell]. */
internal fun openForecast(context: Context, cell: WeatherCell) {
    val weatherApp = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, CATEGORY_APP_WEATHER)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(weatherApp)
        return
    } catch (_: ActivityNotFoundException) {
        // No app declares the weather category.
    } catch (_: SecurityException) {
        // The app that matched refused the launch.
    }
    SystemActions(context).openLink(yrForecastUrl(cell))
}
