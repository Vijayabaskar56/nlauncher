package com.vijayabaskar.nlauncher.online.http

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.nio.charset.Charset
import java.time.Duration
import java.time.Instant

const val CONNECT_TIMEOUT_MILLIS = 3_000
const val READ_TIMEOUT_MILLIS = 5_000

/** Covers every redirect hop and a server that drips bytes just under the read timeout. */
const val TOTAL_TIMEOUT_MILLIS = 10_000L

const val DEFAULT_MAX_BYTES = 512 * 1024

/** Whether the phone has a network that reaches the internet. A `fun interface` so tests pass a lambda. */
fun interface NetworkState {
    fun isOnline(): Boolean
}

/** `NLauncher/<version>`: the app and its version, nothing about the user or the phone. */
fun userAgentFor(versionName: String): String = "NLauncher/$versionName"

/** One GET and how it may be answered from cache. */
class HttpGet(
    val url: String,
    /** How old a cached body may be and still answer without a request. */
    val cacheTtl: Duration,
    val maxBytes: Int = DEFAULT_MAX_BYTES,
    val accept: String? = null,
    /** Also keep the body on disk, so it outlives the process. Off for anything a query names. */
    val useDiskCache: Boolean = false,
    /** Offline or on a failed request, answer with the last cached body however old it is. */
    val staleWhenUnavailable: Boolean = false,
    /**
     * Whether a 2xx body is the document asked for. One that is not (a captive portal's page, a
     * maintenance page) counts as a failure and is never cached over a good one.
     */
    val isValid: (HttpBody) -> Boolean = { true },
)

/**
 * One GET past every cache, for a source that keeps its own store and asks the server whether it
 * changed. A `304 Not Modified` is an answer here, not a failure.
 */
class HttpConditionalGet(
    val url: String,
    /** The `Last-Modified` the stored copy came with, sent back as `If-Modified-Since`. */
    val ifModifiedSince: String? = null,
    /**
     * A project address added to the User-Agent, for a service whose terms ask clients to say who
     * they are. It names the app, never the user.
     */
    val userAgentContact: String? = null,
    val maxBytes: Int = DEFAULT_MAX_BYTES,
    val accept: String? = null,
    val isValid: (HttpBody) -> Boolean = { true },
)

/** What a [HttpConditionalGet] got: a body, or [notModified] with an empty one. */
class ConditionalResponse(
    val statusCode: Int,
    val body: HttpBody,
    /** By lowercase name, such as `expires` and `last-modified`. */
    val headers: Map<String, String>,
) {
    val notModified: Boolean get() = statusCode == HTTP_NOT_MODIFIED
}

const val HTTP_NOT_MODIFIED = 304

/** A body the client returns, fresh or from cache. */
class HttpBody(
    val bytes: ByteArray,
    val contentType: String?,
    val finalUrl: String,
    val fetchedAt: Instant,
    /** True when it is older than the request's TTL, served because no fresh body could be had. */
    val isStale: Boolean,
    /** True when the server sent more than the request's `maxBytes`. */
    val truncated: Boolean,
) {
    fun text(fallback: Charset = Charsets.UTF_8): String = String(bytes, charsetOf(contentType) ?: fallback)
}

/**
 * The one way online sources reach the network. Answers from the memory cache, then the disk cache,
 * then the network; never asks when [network] says offline. Every failure (offline, a timeout, a
 * status outside 2xx, a refused permission) reads as null, or as the last cached body when the
 * request allows stale. Cancelling the caller cancels the request.
 *
 * Logs only a status code or an exception class: an address can hold the query.
 */
class OnlineHttpClient(
    private val transport: HttpTransport,
    private val network: NetworkState,
    private val userAgent: String,
    private val memoryCache: MemoryCache = MemoryCache(DEFAULT_MEMORY_CACHE_BYTES),
    private val diskCache: DiskCache? = null,
    private val now: () -> Instant = Instant::now,
    private val log: (String) -> Unit = { message -> Log.w(TAG, message) },
    /** Disk reads and writes, and each request's [HttpGet.isValid], run here, never on the caller's thread. */
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    suspend fun get(request: HttpGet): HttpBody? = withContext(ioDispatcher) { getOffMain(request) }

    private suspend fun getOffMain(request: HttpGet): HttpBody? {
        // The cap is part of the key: a body cut at 64 KB must not answer a request for the whole document.
        val key = "${request.maxBytes} ${request.url}"
        val time = now()
        memoryCache.get(key)?.takeIf { cached -> cached.isFresh(time, request.cacheTtl) }?.let { cached ->
            return cached.toBody(isStale = false)
        }
        val onDisk = if (request.useDiskCache) diskCache?.get(key) else null
        if (onDisk != null && onDisk.isFresh(time, request.cacheTtl)) {
            memoryCache.put(key, onDisk)
            return onDisk.toBody(isStale = false)
        }

        val fetched = if (isOnline()) fetch(request.url, request.maxBytes, request.accept) else null
        val fetchedAt = now()
        val accepted = fetched?.let { response ->
            CachedResponse(response.body, response.contentType, response.finalUrl, fetchedAt, response.truncated)
        }?.takeIf { cached ->
            request.isValid(cached.toBody(isStale = false)).also { valid -> if (!valid) log("Request failed: invalid body") }
        }
        if (accepted == null) {
            if (!request.staleWhenUnavailable) return null
            val stale = memoryCache.get(key) ?: onDisk ?: return null
            return stale.toBody(isStale = !stale.isFresh(time, request.cacheTtl))
        }

        memoryCache.put(key, accepted)
        if (request.useDiskCache) diskCache?.put(key, accepted)
        return accepted.toBody(isStale = false)
    }

    /**
     * [request] sent past both caches, or null offline or on a failure. Nothing it fetches is
     * cached here: the caller keeps the body, and its own copy decides what to show offline.
     */
    suspend fun getConditional(request: HttpConditionalGet): ConditionalResponse? = withContext(ioDispatcher) {
        if (!isOnline()) return@withContext null
        val headers = buildMap {
            request.ifModifiedSince?.let { since -> put("If-Modified-Since", since) }
            request.userAgentContact?.let { contact -> put("User-Agent", "$userAgent (+$contact)") }
        }
        val response = fetch(request.url, request.maxBytes, request.accept, headers, acceptNotModified = request.ifModifiedSince != null)
            ?: return@withContext null
        val body = HttpBody(response.body, response.contentType, response.finalUrl, now(), isStale = false, truncated = response.truncated)
        if (response.statusCode == HTTP_NOT_MODIFIED) return@withContext ConditionalResponse(response.statusCode, body, response.headers)
        if (!request.isValid(body)) {
            log("Request failed: invalid body")
            return@withContext null
        }
        ConditionalResponse(response.statusCode, body, response.headers)
    }

    private fun isOnline(): Boolean = try {
        network.isOnline()
    } catch (error: Exception) {
        // Without ACCESS_NETWORK_STATE the check throws; try the request and let it fail fast.
        log("Network check failed: ${error.javaClass.name}")
        true
    }

    private suspend fun fetch(
        url: String,
        maxBytes: Int,
        accept: String?,
        extraHeaders: Map<String, String> = emptyMap(),
        acceptNotModified: Boolean = false,
    ): TransportResponse? {
        val headers = buildMap {
            put("User-Agent", userAgent)
            put("Accept-Encoding", "gzip")
            accept?.let { type -> put("Accept", type) }
            putAll(extraHeaders)
        }
        val transportRequest = TransportRequest(
            url = url,
            headers = headers,
            connectTimeoutMillis = CONNECT_TIMEOUT_MILLIS,
            readTimeoutMillis = READ_TIMEOUT_MILLIS,
            maxBytes = maxBytes,
        )
        val response = withTimeoutOrNull(TOTAL_TIMEOUT_MILLIS) {
            try {
                transport.execute(transportRequest)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                // A disconnect on cancel surfaces as an IOException: let the cancellation win.
                currentCoroutineContext().ensureActive()
                log("Request failed: ${error.javaClass.name}")
                null
            }
        }
        if (response == null) return null
        val answered = response.statusCode in 200..299 || (acceptNotModified && response.statusCode == HTTP_NOT_MODIFIED)
        if (!answered) {
            log("Request failed: HTTP ${response.statusCode}")
            return null
        }
        return response
    }

    private fun CachedResponse.toBody(isStale: Boolean) =
        HttpBody(body, contentType, finalUrl, fetchedAt, isStale, truncated)

    private companion object {
        const val TAG = "NLauncherOnline"
        const val DEFAULT_MEMORY_CACHE_BYTES = 1024 * 1024
    }
}
