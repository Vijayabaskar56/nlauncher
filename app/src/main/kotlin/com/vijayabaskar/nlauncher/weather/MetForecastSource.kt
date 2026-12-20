package com.vijayabaskar.nlauncher.weather

import com.vijayabaskar.nlauncher.online.http.HttpConditionalGet
import com.vijayabaskar.nlauncher.online.http.OnlineHttpClient
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.json.Json
import java.io.File
import java.time.Duration
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/** MET's terms ask clients not to ask more often than this, whatever `Expires` says. */
val MIN_REFRESH_INTERVAL: Duration = Duration.ofMinutes(30)

/** A guard against a far-future `Expires`, which would freeze the widget on one forecast. */
val MAX_REFRESH_INTERVAL: Duration = Duration.ofHours(6)

/** After a failed refresh (offline, a timeout), the widget waits this long before asking again on its own. */
val FAILED_REFRESH_RETRY: Duration = Duration.ofMinutes(5)

/** A full compact forecast is about 40 KB; anything far larger is not one. */
private const val MAX_FORECAST_BYTES = 512 * 1024

/** The last forecast fetched, as kept on disk. Only its rounded [cell] says where it is for. */
@Serializable
data class StoredForecast(
    val cell: WeatherCell,
    /** The compact body as MET sent it, parsed again on read so a parser fix reaches old copies. */
    val body: String,
    @Serializable(with = InstantAsEpochMillis::class)
    val fetchedAt: Instant,
    /** No request for [cell] before this: `Expires`, between [MIN_REFRESH_INTERVAL] and [MAX_REFRESH_INTERVAL] away. */
    @Serializable(with = InstantAsEpochMillis::class)
    val refreshAt: Instant,
    /** Sent back as `If-Modified-Since`, so an unchanged forecast costs MET no body. */
    val lastModified: String?,
) {
    /** Parsed once per copy: the widget reads it every minute, and the body is about 40 KB. */
    @Transient
    private val parsed: Lazy<Forecast?> = lazy { parseMetForecast(body) }

    fun forecast(): Forecast? = parsed.value
}

/**
 * One file holding the last forecast. The weather source passes a file under `noBackupFilesDir`,
 * so it never reaches the cloud backup, and the system's cache trimming cannot take the copy the
 * widget shows offline. A file that cannot be read counts as none.
 */
class WeatherStore(private val file: File) {
    private val json = Json { ignoreUnknownKeys = true }

    @Synchronized
    fun read(): StoredForecast? = try {
        if (file.isFile) json.decodeFromString(StoredForecast.serializer(), file.readText()) else null
    } catch (_: Exception) {
        null
    }

    @Synchronized
    fun write(forecast: StoredForecast) {
        try {
            file.parentFile?.mkdirs()
            val partial = File(file.parentFile, file.name + ".partial")
            partial.writeText(json.encodeToString(StoredForecast.serializer(), forecast))
            // A rename replaces the old copy whole, so a reader never sees half a file.
            if (!partial.renameTo(file)) partial.delete()
        } catch (_: Exception) {
            // A full disk costs only the offline copy.
        }
    }
}

/** What a refresh did, with the forecast to show after it. */
data class RefreshOutcome(val kind: Kind, val stored: StoredForecast?) {
    enum class Kind {
        /** The stored forecast is still within its `Expires`; nothing was sent. */
        Current,

        /** MET answered, with a new forecast or a 304 that keeps the stored one. */
        Updated,

        /** Offline, a timeout or a bad answer, or too soon after one. [stored] is whatever was kept before. */
        Failed,
    }
}

/**
 * MET Norway's Locationforecast, kept in one [WeatherStore]. A refresh asks only once the stored
 * forecast's time is up, and then conditionally, so an unchanged forecast is a 304 without a body.
 */
class MetForecastSource(
    private val http: OnlineHttpClient,
    private val store: WeatherStore,
    private val now: () -> Instant = Instant::now,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val lock = Mutex()
    private var loaded = false
    private var current: StoredForecast? = null
    private var lastFailure: Instant? = null

    /** The stored forecast, read from disk the first time. */
    suspend fun load(): StoredForecast? = lock.withLock { loadLocked() }

    /**
     * Brings the forecast for [cell] up to date if its time is up, and returns what to show. With
     * [force], a recent failure does not hold the request back; `Expires` still does.
     */
    suspend fun refresh(cell: WeatherCell, force: Boolean = false): RefreshOutcome = lock.withLock {
        val stored = loadLocked()
        val time = now()
        val sameCell = stored?.cell == cell
        if (stored != null && sameCell && time.isBefore(stored.refreshAt)) return@withLock RefreshOutcome(RefreshOutcome.Kind.Current, stored)
        val failedRecently = lastFailure?.let { failure -> time.isBefore(failure + FAILED_REFRESH_RETRY) } ?: false
        if (failedRecently && !force) return@withLock RefreshOutcome(RefreshOutcome.Kind.Failed, stored)

        val response = http.getConditional(
            HttpConditionalGet(
                url = metForecastUrl(cell),
                ifModifiedSince = stored?.lastModified?.takeIf { sameCell },
                userAgentContact = PROJECT_URL,
                maxBytes = MAX_FORECAST_BYTES,
                accept = "application/json",
                isValid = { body -> !body.truncated && parseMetForecast(body.text()) != null },
            ),
        )
        if (response == null || (response.notModified && !sameCell)) {
            lastFailure = time
            return@withLock RefreshOutcome(RefreshOutcome.Kind.Failed, stored)
        }
        lastFailure = null
        val fetchedAt = response.body.fetchedAt
        val refreshAt = nextRefreshAt(fetchedAt, parseHttpDate(response.headers["expires"]), parseHttpDate(response.headers["date"]))
        val updated = if (response.notModified && stored != null) {
            stored.copy(fetchedAt = fetchedAt, refreshAt = refreshAt, lastModified = response.headers["last-modified"] ?: stored.lastModified)
        } else {
            StoredForecast(cell, response.body.text(), fetchedAt, refreshAt, response.headers["last-modified"])
        }
        current = updated
        withContext(ioDispatcher) {
            // Parsed here, on IO, so the widget's first read of it does not parse on the main thread.
            updated.forecast()
            store.write(updated)
        }
        RefreshOutcome(RefreshOutcome.Kind.Updated, updated)
    }

    private suspend fun loadLocked(): StoredForecast? {
        if (!loaded) {
            current = withContext(ioDispatcher) { store.read()?.also { stored -> stored.forecast() } }
            loaded = true
        }
        return current
    }
}

/**
 * When to ask again after a forecast fetched at [fetchedAt]. The wait is `Expires` minus the
 * server's `Date`, so a phone clock that is off does not matter, held between
 * [MIN_REFRESH_INTERVAL] and [MAX_REFRESH_INTERVAL]. Without both headers, the minimum.
 */
fun nextRefreshAt(fetchedAt: Instant, expires: Instant?, serverDate: Instant?): Instant {
    val wait = if (expires != null && serverDate != null) Duration.between(serverDate, expires) else MIN_REFRESH_INTERVAL
    val held = wait.coerceIn(MIN_REFRESH_INTERVAL, MAX_REFRESH_INTERVAL)
    return fetchedAt + held
}

/** An HTTP date (`Sun, 20 Dec 2026 10:45:00 GMT`), or null for anything else, such as the `0` some servers send. */
fun parseHttpDate(text: String?): Instant? {
    if (text.isNullOrBlank()) return null
    return try {
        ZonedDateTime.parse(text.trim(), DateTimeFormatter.RFC_1123_DATE_TIME).toInstant()
    } catch (_: Exception) {
        null
    }
}

private fun Duration.coerceIn(min: Duration, max: Duration): Duration = when {
    this < min -> min
    this > max -> max
    else -> this
}
