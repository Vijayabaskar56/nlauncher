package com.vijayabaskar.nlauncher.online.places

import com.vijayabaskar.nlauncher.online.http.HttpConditionalGet
import com.vijayabaskar.nlauncher.online.http.OnlineHttpClient
import com.vijayabaskar.nlauncher.weather.PROJECT_URL
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val MAX_ANSWER_BYTES = 256 * 1024

/**
 * Looks places up on Overpass, as its public instance asks: the project's address in the
 * User-Agent, one request at a time and at most one a second ([RequestSpacing]), and the same
 * search in the same cell answered from memory ([PlacesCache]). Nothing goes to disk, so a typed
 * name stays off it.
 */
class PlacesSource(
    private val http: OnlineHttpClient,
    private val spacing: RequestSpacing = RequestSpacing(),
    private val cache: PlacesCache = PlacesCache(),
) {
    /**
     * The places near [origin] whose name holds [query], nearest first; an empty list for a query
     * too short to send, or null when the search could not be made.
     */
    suspend fun search(query: String, origin: PlaceOrigin, language: String): List<NearbyPlace>? {
        val terms = placeSearchTerms(query) ?: return emptyList()
        val key = "${origin.latitude},${origin.longitude}|$language|$terms"
        cache.get(key)?.let { return it }
        return spacing.run {
            // A search for the same key may have finished while this one waited its turn.
            cache.get(key) ?: fetch(terms, origin, language)?.also { places -> cache.put(key, places) }
        }
    }

    private suspend fun fetch(terms: String, origin: PlaceOrigin, language: String): List<NearbyPlace>? {
        val response = http.getConditional(
            HttpConditionalGet(
                url = overpassUrl(terms, origin),
                userAgentContact = PROJECT_URL,
                maxBytes = MAX_ANSWER_BYTES,
                accept = "application/json",
                isValid = { body -> !body.truncated && body.text().trimStart().startsWith("{") },
            ),
        ) ?: return null
        return parseOverpassPlaces(response.body.text(), origin, language)
    }
}

/**
 * Runs one block at a time, each starting at least [minIntervalMs] after the one before it
 * started. A caller cancelled while it waits gives up its turn and sends nothing.
 */
class RequestSpacing(
    private val minIntervalMs: Long = DEFAULT_INTERVAL_MS,
    private val nowMs: () -> Long = System::currentTimeMillis,
) {
    private val mutex = Mutex()
    private var lastStartMs: Long? = null

    suspend fun <T> run(block: suspend () -> T): T = mutex.withLock {
        lastStartMs?.let { last -> delay(last + minIntervalMs - nowMs()) }
        lastStartMs = nowMs()
        block()
    }

    private companion object {
        const val DEFAULT_INTERVAL_MS = 1_000L
    }
}

/** The last few answers by search and cell, each kept for [ttlMs]; least recently used go first. */
class PlacesCache(
    private val ttlMs: Long = DEFAULT_TTL_MS,
    private val maxEntries: Int = DEFAULT_MAX_ENTRIES,
    private val nowMs: () -> Long = System::currentTimeMillis,
) {
    private class Entry(val places: List<NearbyPlace>, val storedAtMs: Long)

    private val entries = LinkedHashMap<String, Entry>(maxEntries, LOAD_FACTOR, true)

    @Synchronized
    fun get(key: String): List<NearbyPlace>? {
        val entry = entries[key] ?: return null
        if (nowMs() - entry.storedAtMs >= ttlMs) {
            entries.remove(key)
            return null
        }
        return entry.places
    }

    @Synchronized
    fun put(key: String, places: List<NearbyPlace>) {
        entries[key] = Entry(places, nowMs())
        while (entries.size > maxEntries) entries.remove(entries.keys.first())
    }

    private companion object {
        const val DEFAULT_TTL_MS = 30 * 60_000L
        const val DEFAULT_MAX_ENTRIES = 32
        const val LOAD_FACTOR = 0.75f
    }
}
