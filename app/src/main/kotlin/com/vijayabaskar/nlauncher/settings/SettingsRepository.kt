package com.vijayabaskar.nlauncher.settings

import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    /** The stored settings. Emits defaults when nothing is stored or the stored file cannot be read. */
    val settings: Flow<LauncherSettings>

    /**
     * The stored settings, or null when the store could not be read. Never falls back to defaults:
     * a caller that acts on the list (widget reconciliation) must not mistake a failed read for an
     * empty document.
     */
    suspend fun storedOrNull(): LauncherSettings?

    /** Applies [transform] to the stored settings atomically. */
    suspend fun update(transform: (LauncherSettings) -> LauncherSettings)
}
