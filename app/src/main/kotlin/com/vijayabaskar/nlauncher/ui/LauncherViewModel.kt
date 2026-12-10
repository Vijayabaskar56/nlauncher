package com.vijayabaskar.nlauncher.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.vijayabaskar.nlauncher.apps.AppRepository
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.icons.IconPack
import com.vijayabaskar.nlauncher.icons.IconStyle
import com.vijayabaskar.nlauncher.icons.LauncherIconSource
import com.vijayabaskar.nlauncher.search.searchByLabel
import com.vijayabaskar.nlauncher.settings.AppOverride
import com.vijayabaskar.nlauncher.settings.DataStoreSettingsRepository
import com.vijayabaskar.nlauncher.settings.IconRef
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import com.vijayabaskar.nlauncher.settings.SettingsRepository
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val STOP_SHARING_AFTER_MS = 5_000L

class LauncherViewModel(application: Application) : AndroidViewModel(application) {
    private val appRepository = AppRepository(application)
    private val settingsRepository: SettingsRepository = DataStoreSettingsRepository.getInstance(application)

    // Listens for package changes until closed, so it lives exactly as long as this view model.
    private val iconSource = LauncherIconSource(application)

    /** Counts app list reloads. An updated app can ship a new icon, so screens reload icons when it moves. */
    var appListGeneration by mutableIntStateOf(0)
        private set

    /** The day calendar icons were last drawn for. */
    var iconDay by mutableLongStateOf(LocalDate.now().toEpochDay())
        private set

    private val installedApps: StateFlow<List<InstalledApp>> = appRepository.installedApps
        .onEach { appListGeneration++ }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_SHARING_AFTER_MS), emptyList())

    /** Null until the stored settings are read, so the first frame is never drawn in the wrong theme. */
    val settings: StateFlow<LauncherSettings?> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val iconPacks: StateFlow<List<IconPack>> = iconSource.iconPacks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_SHARING_AFTER_MS), emptyList())

    var query by mutableStateOf("")
        private set

    var isSettingsOpen by mutableStateOf(false)
        private set

    /** The app being customised, carrying its own label rather than the overridden one. */
    var customizingApp by mutableStateOf<InstalledApp?>(null)
        private set

    private val appOverrides = settings
        .map { currentSettings -> currentSettings?.appOverrides.orEmpty() }
        .distinctUntilChanged()

    val results: StateFlow<List<InstalledApp>> =
        combine(installedApps, appOverrides, snapshotFlow { query }) { apps, overrides, currentQuery ->
            searchByLabel(apps.withOverriddenLabels(overrides), currentQuery, InstalledApp::label)
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_SHARING_AFTER_MS), emptyList())

    fun onQueryChange(newQuery: String) {
        query = newQuery
    }

    fun clearQuery() {
        query = ""
    }

    fun launch(app: InstalledApp) {
        appRepository.launch(app)
    }

    fun openSettings() {
        isSettingsOpen = true
    }

    fun closeSettings() {
        isSettingsOpen = false
    }

    fun updateSettings(transform: (LauncherSettings) -> LauncherSettings) {
        viewModelScope.launch { settingsRepository.update(transform) }
    }

    fun startCustomizing(app: InstalledApp) {
        customizingApp = installedApps.value.firstOrNull { installed -> installed.id == app.id } ?: app
    }

    fun stopCustomizing() {
        customizingApp = null
    }

    fun saveOverride(app: InstalledApp, override: AppOverride?) {
        updateSettings { current ->
            val overrides = if (override == null) current.appOverrides - app.id else current.appOverrides + (app.id to override)
            current.copy(appOverrides = overrides)
        }
    }

    /** Call when the launcher comes back to the front, so a calendar icon never shows yesterday. */
    fun refreshIconDay() {
        iconDay = LocalDate.now().toEpochDay()
    }

    /** The icon a result row shows, with the user's replacement for [app] applied. */
    suspend fun loadIcon(app: InstalledApp, sizePx: Int, style: IconStyle): ImageBitmap? {
        val replacement = settings.value?.appOverrides?.get(app.id)?.icon
        return iconSource.loadIcon(app, sizePx, style, replacement)
    }

    /** The icon [app] has without the user's replacement, for the "use app icon" choice. */
    suspend fun loadOwnIcon(app: InstalledApp, sizePx: Int, style: IconStyle): ImageBitmap? =
        iconSource.loadIcon(app, sizePx, style)

    suspend fun packIcons(packPackage: String): List<IconRef> = iconSource.packIcons(packPackage)

    suspend fun loadPackIcon(icon: IconRef, sizePx: Int): ImageBitmap? = iconSource.loadPackIcon(icon, sizePx)

    override fun onCleared() {
        iconSource.close()
    }
}

private fun List<InstalledApp>.withOverriddenLabels(overrides: Map<String, AppOverride>): List<InstalledApp> {
    if (overrides.isEmpty()) return this
    return map { app -> overrides[app.id]?.label?.let { label -> app.copy(label = label) } ?: app }
        .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { app -> app.label })
}
