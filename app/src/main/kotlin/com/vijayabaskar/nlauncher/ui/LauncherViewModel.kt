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
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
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

/** Icons the warm-up asks for at once. Matches the icon source's render threads, so a row's own load waits behind at most this many. */
private const val WARM_WORKERS = 4

/** More rows than the tallest phone shows at the most compact density. */
private const val FIRST_SCREEN_ROWS = 24
private const val FIRST_SCREEN_WAIT_MS = 250L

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

    /** Every app as the list shows it with no query: renamed apps carry their new label and order. */
    val apps: StateFlow<List<InstalledApp>> = combine(installedApps, appOverrides) { installed, overrides ->
        installed.withOverriddenLabels(overrides)
    }
        .onEach { list -> drawFirstScreen(list) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_SHARING_AFTER_MS), emptyList())

    val results: StateFlow<List<InstalledApp>> =
        combine(apps, snapshotFlow { query }) { allApps, currentQuery ->
            searchByLabel(allApps, currentQuery, InstalledApp::label)
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_SHARING_AFTER_MS), emptyList())

    /**
     * The icon each row showed last, in any style. A row whose icon must be drawn again (a new
     * style, a new day) shows this until the new one lands, instead of going blank.
     */
    private val shownIcons = ConcurrentHashMap<String, ImageBitmap>()

    /** The size and style rows last drew their icons at; null until the list first asks. */
    @Volatile
    private var rowIconRequest: RowIconRequest? = null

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
    suspend fun loadIcon(app: InstalledApp, sizePx: Int, style: IconStyle): ImageBitmap? =
        iconSource.loadIcon(app, sizePx, style, replacementIcon(app))?.also { icon -> shownIcons[app.id] = icon }

    /** [loadIcon]'s result if it is in memory; cheap enough to call while composing. */
    fun cachedIcon(app: InstalledApp, sizePx: Int, style: IconStyle): ImageBitmap? =
        iconSource.cachedIcon(app, sizePx, style, replacementIcon(app))

    /** The icon [app]'s row showed last, in whatever style was current then. */
    fun lastShownIcon(app: InstalledApp): ImageBitmap? = shownIcons[app.id]

    /**
     * Draws every app's row icon ahead of time, in list order, so a row has its icon before it
     * scrolls into view. Then it lists the chosen pack's icons, so the icon picker opens at once.
     * Call it again whenever the apps or the style change; cancelling it leaves finished icons cached.
     */
    suspend fun warmIcons(apps: List<InstalledApp>, sizePx: Int, style: IconStyle) {
        rowIconRequest = RowIconRequest(sizePx, style)
        // Before the app list arrives there is nothing to draw, and listing the pack now would
        // compete with the first screen's icons for the pack's resources.
        if (apps.isEmpty()) return
        val ids = apps.mapTo(HashSet()) { app -> app.id }
        shownIcons.keys.retainAll(ids)
        val next = AtomicInteger()
        coroutineScope {
            repeat(WARM_WORKERS) {
                launch {
                    while (true) {
                        val app = apps.getOrNull(next.getAndIncrement()) ?: break
                        loadIcon(app, sizePx, style)
                    }
                }
            }
        }
        style.settings.iconPackPackage?.let { pack -> iconSource.packIcons(pack) }
    }

    /** The icon [app] has without the user's replacement, for the "use app icon" choice. */
    suspend fun loadOwnIcon(app: InstalledApp, sizePx: Int, style: IconStyle): ImageBitmap? =
        iconSource.loadIcon(app, sizePx, style)

    fun cachedOwnIcon(app: InstalledApp, sizePx: Int, style: IconStyle): ImageBitmap? =
        iconSource.cachedIcon(app, sizePx, style)

    suspend fun packIcons(packPackage: String): List<IconRef> = iconSource.packIcons(packPackage)

    suspend fun loadPackIcon(icon: IconRef, sizePx: Int): ImageBitmap? = iconSource.loadPackIcon(icon, sizePx)

    fun cachedPackIcon(icon: IconRef, sizePx: Int): ImageBitmap? = iconSource.cachedPackIcon(icon, sizePx)

    private fun replacementIcon(app: InstalledApp): IconRef? = settings.value?.appOverrides?.get(app.id)?.icon

    /**
     * Holds a new app list back until its first screen of icons is in memory, for at most
     * [FIRST_SCREEN_WAIT_MS], so rows appear with their icons instead of filling in a moment later.
     * From the disk cache that takes a few frames; with nothing cached it gives up and shows the rows.
     */
    private suspend fun drawFirstScreen(apps: List<InstalledApp>) {
        val request = rowIconRequest ?: return
        withTimeoutOrNull(FIRST_SCREEN_WAIT_MS) {
            coroutineScope {
                apps.take(FIRST_SCREEN_ROWS).forEach { app -> launch { loadIcon(app, request.sizePx, request.style) } }
            }
        }
    }

    private class RowIconRequest(val sizePx: Int, val style: IconStyle)

    override fun onCleared() {
        iconSource.close()
    }
}

private fun List<InstalledApp>.withOverriddenLabels(overrides: Map<String, AppOverride>): List<InstalledApp> {
    if (overrides.isEmpty()) return this
    return map { app -> overrides[app.id]?.label?.let { label -> app.copy(label = label) } ?: app }
        .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { app -> app.label })
}
