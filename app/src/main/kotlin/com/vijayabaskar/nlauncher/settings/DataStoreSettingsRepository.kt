package com.vijayabaskar.nlauncher.settings

import android.content.Context
import android.util.Log
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataMigration
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import com.vijayabaskar.nlauncher.widgets.WidgetLog
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private const val SETTINGS_FILE_NAME = "launcher_settings.json"
private const val LOG_TAG = "SettingsRepository"

/**
 * Stores [LauncherSettings] in one JSON file. Get the process-wide instance with [getInstance]:
 * DataStore refuses a second instance on the same file.
 */
class DataStoreSettingsRepository internal constructor(
    private val dataStore: DataStore<LauncherSettings>,
    /** Told the widget list before and after each write, including what sanitizing changed. */
    private val onWidgetsWritten: (before: List<PlacedWidget>, after: List<PlacedWidget>) -> Unit = { _, _ -> },
) : SettingsRepository {

    // This is the Home app, so any read error must degrade to defaults rather than crash on every start.
    override val settings: Flow<LauncherSettings> = dataStore.data.map(TagMigration::migrate).catch { error ->
        if (error is CancellationException) throw error
        Log.w(LOG_TAG, "Settings could not be read; showing defaults", error)
        emit(LauncherSettings().sanitized())
    }.distinctUntilChanged()

    override suspend fun update(transform: (LauncherSettings) -> LauncherSettings) {
        try {
            var before: List<PlacedWidget>? = null
            val written = dataStore.updateData { current ->
                before = current.home.widgets
                // Migrated before the edit, so it sees what the flow showed; and after, so restoring
                // an older backup's app-keyed fields is stored migrated.
                TagMigration.migrate(transform(TagMigration.migrate(current))).sanitized()
            }
            before?.let { widgets -> onWidgetsWritten(widgets, written.home.widgets) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            // A full or read-only disk loses this one change; crashing the launcher would lose more.
            Log.w(LOG_TAG, "Settings could not be written", error)
        }
    }

    companion object {
        @Volatile
        private var instance: DataStoreSettingsRepository? = null

        fun getInstance(context: Context): DataStoreSettingsRepository =
            instance ?: synchronized(this) {
                // DataStore keeps produceFile for the life of the process, so it must not hold an Activity.
                val appContext = context.applicationContext
                instance ?: DataStoreSettingsRepository(
                    createSettingsDataStore(
                        scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
                        produceFile = { appContext.dataStoreFile(SETTINGS_FILE_NAME) },
                        onWidgetsRead = { stored, kept ->
                            if (kept < stored) WidgetLog.info("read: kept $kept of $stored stored widget entries")
                        },
                    ),
                    onWidgetsWritten = WidgetLog::write,
                ).also { created -> instance = created }
            }
    }
}

/** The document a fresh install starts from: a Home with only the clock, that never seeds its dock from favourites. */
private val FreshSettings = LauncherSettings(home = HomeSettings(tiles = emptyList())).sanitized()

/**
 * Creates a DataStore for settings. Call it once per file per process; [DataStoreSettingsRepository.getInstance] does.
 * [onWidgetsRead] hears how many widget entries the file held and how many the read kept.
 */
internal fun createSettingsDataStore(
    scope: CoroutineScope,
    produceFile: () -> File,
    onWidgetsRead: (stored: Int, kept: Int) -> Unit = { _, _ -> },
): DataStore<LauncherSettings> =
    DataStoreFactory.create(
        serializer = WidgetCountingSerializer(onWidgetsRead),
        corruptionHandler = ReplaceFileCorruptionHandler { FreshSettings },
        migrations = listOf(RewriteOldSnapshots),
        scope = scope,
        produceFile = produceFile,
    )

/**
 * Writes a file holding old snapshot fields again at once, without them. The settings flow already
 * hides them; this keeps them from sitting on disk, where the cloud backup copies them, until the
 * next edit.
 */
private object RewriteOldSnapshots : DataMigration<LauncherSettings> {
    override suspend fun shouldMigrate(currentData: LauncherSettings): Boolean = currentData.holdsOldSnapshots

    override suspend fun migrate(currentData: LauncherSettings): LauncherSettings = TagMigration.migrate(currentData)

    override suspend fun cleanUp() = Unit
}

internal object LauncherSettingsSerializer : Serializer<LauncherSettings> {
    override val defaultValue: LauncherSettings = FreshSettings

    override suspend fun readFrom(input: InputStream): LauncherSettings {
        val text = try {
            input.readBytes().decodeToString(throwOnInvalidSequence = true)
        } catch (error: CharacterCodingException) {
            throw CorruptionException("Settings file is not UTF-8", error)
        }
        return try {
            SettingsJson.decode(text)
        } catch (error: Exception) {
            // CorruptionException is what makes DataStore replace the file with defaults. Anything
            // else thrown here would reach the settings flow and crash the launcher on every start.
            throw CorruptionException("Settings file is unreadable", error)
        }
    }

    override suspend fun writeTo(t: LauncherSettings, output: OutputStream) {
        output.write(SettingsJson.encode(t).encodeToByteArray())
    }
}

/** Reads as [LauncherSettingsSerializer] does, and reports how many stored widget entries the read kept. */
internal class WidgetCountingSerializer(
    private val onWidgetsRead: (stored: Int, kept: Int) -> Unit,
) : Serializer<LauncherSettings> by LauncherSettingsSerializer {
    override suspend fun readFrom(input: InputStream): LauncherSettings {
        val bytes = input.readBytes()
        val settings = LauncherSettingsSerializer.readFrom(bytes.inputStream())
        SettingsJson.storedWidgetEntries(bytes.decodeToString())?.let { stored ->
            onWidgetsRead(stored, settings.home.widgets.size)
        }
        return settings
    }
}
