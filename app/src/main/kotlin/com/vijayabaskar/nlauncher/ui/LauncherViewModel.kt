package com.vijayabaskar.nlauncher.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.vijayabaskar.nlauncher.apps.AppRepository
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.icons.IconPack
import com.vijayabaskar.nlauncher.search.searchByLabel
import com.vijayabaskar.nlauncher.settings.AppOverride
import com.vijayabaskar.nlauncher.settings.IconRef
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

private const val STOP_SHARING_AFTER_MS = 5_000L

class LauncherViewModel(application: Application) : AndroidViewModel(application) {
    private val appRepository = AppRepository(application)

    private val installedApps: StateFlow<List<InstalledApp>> = appRepository.installedApps
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_SHARING_AFTER_MS), emptyList())

    // FAKE: overrides live in memory until the settings store is wired in.
    private val overrides = MutableStateFlow<Map<String, AppOverride>>(emptyMap())
    val appOverrides: StateFlow<Map<String, AppOverride>> = overrides.asStateFlow()

    // FAKE: the icon engine is not merged yet, so the picker reads two generated packs.
    val iconPacks: List<IconPack> = FakeIconPacks.packs

    var query by mutableStateOf("")
        private set

    /** The app being customised, carrying its own label rather than the overridden one. */
    var customizingApp by mutableStateOf<InstalledApp?>(null)
        private set

    val results: StateFlow<List<InstalledApp>> =
        combine(installedApps, overrides, snapshotFlow { query }) { apps, appOverrides, currentQuery ->
            searchByLabel(apps.withOverriddenLabels(appOverrides), currentQuery, InstalledApp::label)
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

    fun startCustomizing(app: InstalledApp) {
        customizingApp = installedApps.value.firstOrNull { installed -> installed.id == app.id } ?: app
    }

    fun stopCustomizing() {
        customizingApp = null
    }

    fun saveOverride(app: InstalledApp, override: AppOverride?) {
        overrides.update { current -> if (override == null) current - app.id else current + (app.id to override) }
    }

    /** The icon a result row shows: the overriding pack icon when one is set, else the app's own. */
    suspend fun loadIcon(app: InstalledApp, sizePx: Int): ImageBitmap? {
        val overrideIcon = overrides.value[app.id]?.icon
        return overrideIcon?.let { icon -> loadPackIcon(icon, sizePx) } ?: loadOwnIcon(app, sizePx)
    }

    suspend fun loadOwnIcon(app: InstalledApp, sizePx: Int): ImageBitmap? = appRepository.loadIcon(app, sizePx)

    suspend fun packIcons(packPackage: String): List<IconRef> = FakeIconPacks.packIcons(packPackage)

    suspend fun loadPackIcon(icon: IconRef, sizePx: Int): ImageBitmap? = FakeIconPacks.loadPackIcon(icon, sizePx)
}

private fun List<InstalledApp>.withOverriddenLabels(overrides: Map<String, AppOverride>): List<InstalledApp> {
    if (overrides.isEmpty()) return this
    return map { app -> overrides[app.id]?.label?.let { label -> app.copy(label = label) } ?: app }
        .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { app -> app.label })
}
