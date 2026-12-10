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
import com.vijayabaskar.nlauncher.search.searchByLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

private const val STOP_SHARING_AFTER_MS = 5_000L

class LauncherViewModel(application: Application) : AndroidViewModel(application) {
    private val appRepository = AppRepository(application)

    var query by mutableStateOf("")
        private set

    val results: StateFlow<List<InstalledApp>> =
        combine(appRepository.installedApps, snapshotFlow { query }) { apps, currentQuery ->
            searchByLabel(apps, currentQuery, InstalledApp::label)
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

    suspend fun loadIcon(app: InstalledApp, sizePx: Int): ImageBitmap? = appRepository.loadIcon(app, sizePx)
}
