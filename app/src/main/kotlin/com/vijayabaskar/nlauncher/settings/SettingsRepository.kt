package com.vijayabaskar.nlauncher.settings

import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    /** The stored settings. Emits defaults when nothing is stored or the stored file cannot be read. */
    val settings: Flow<LauncherSettings>

    /** Applies [transform] to the stored settings atomically. */
    suspend fun update(transform: (LauncherSettings) -> LauncherSettings)
}
