package com.vijayabaskar.nlauncher.usage

import android.content.Context
import android.util.Log
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import com.vijayabaskar.nlauncher.search.UsageHistory
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.serialization.json.Json

private const val USAGE_FILE_NAME = "usage_history.json"
private const val LOG_TAG = "UsageRepository"

interface UsageRepository {
    /** What the user has opened. Emits an empty history when nothing is stored or the file cannot be read. */
    val history: Flow<UsageHistory>

    /** Applies [transform] to the stored history atomically. */
    suspend fun update(transform: (UsageHistory) -> UsageHistory)
}

/**
 * Stores [UsageHistory] in its own JSON file, apart from settings: it changes on every launch,
 * and losing it costs only the learned order. Get the process-wide instance with [getInstance]:
 * DataStore refuses a second instance on the same file.
 */
class DataStoreUsageRepository internal constructor(
    private val dataStore: DataStore<UsageHistory>,
) : UsageRepository {

    override val history: Flow<UsageHistory> = dataStore.data.catch { error ->
        if (error !is IOException) throw error
        Log.w(LOG_TAG, "Usage history could not be read; starting empty", error)
        emit(UsageHistory())
    }.distinctUntilChanged()

    override suspend fun update(transform: (UsageHistory) -> UsageHistory) {
        try {
            dataStore.updateData(transform)
        } catch (error: IOException) {
            // A full or read-only disk loses this one launch; crashing the launcher would lose more.
            Log.w(LOG_TAG, "Usage history could not be written", error)
        }
    }

    companion object {
        @Volatile
        private var instance: DataStoreUsageRepository? = null

        fun getInstance(context: Context): DataStoreUsageRepository =
            instance ?: synchronized(this) {
                // DataStore keeps produceFile for the life of the process, so it must not hold an Activity.
                val appContext = context.applicationContext
                instance ?: DataStoreUsageRepository(
                    createUsageDataStore(
                        scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
                        produceFile = { appContext.dataStoreFile(USAGE_FILE_NAME) },
                    ),
                ).also { created -> instance = created }
            }
    }
}

/** Creates a DataStore for the usage history. Call it once per file per process; [DataStoreUsageRepository.getInstance] does. */
internal fun createUsageDataStore(scope: CoroutineScope, produceFile: () -> File): DataStore<UsageHistory> =
    DataStoreFactory.create(
        serializer = UsageHistorySerializer,
        corruptionHandler = ReplaceFileCorruptionHandler { UsageHistory() },
        scope = scope,
        produceFile = produceFile,
    )

internal object UsageHistorySerializer : Serializer<UsageHistory> {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    override val defaultValue: UsageHistory = UsageHistory()

    override suspend fun readFrom(input: InputStream): UsageHistory {
        val text = input.readBytes().decodeToString()
        if (text.isBlank()) return UsageHistory()
        return try {
            json.decodeFromString(UsageHistory.serializer(), text)
        } catch (error: Exception) {
            // CorruptionException is what makes DataStore start the file again. Anything else thrown
            // here would reach the history flow and crash the launcher on every start.
            throw CorruptionException("Usage history is unreadable", error)
        }
    }

    override suspend fun writeTo(t: UsageHistory, output: OutputStream) {
        output.write(json.encodeToString(UsageHistory.serializer(), t).encodeToByteArray())
    }
}
