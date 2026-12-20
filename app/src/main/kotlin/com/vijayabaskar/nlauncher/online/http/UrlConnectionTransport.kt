package com.vijayabaskar.nlauncher.online.http

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicBoolean

private const val MAX_REDIRECTS = 5
private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)

/**
 * [HttpTransport] on the platform's [HttpURLConnection]. Follows up to [MAX_REDIRECTS] redirects
 * itself, so it can refuse a step from `https` down to `http` (see [redirectTarget]). Sends no
 * cookies and keeps no platform cache; [OnlineHttpClient] caches.
 */
class UrlConnectionTransport(
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : HttpTransport {
    override suspend fun execute(request: TransportRequest): TransportResponse = withContext(ioDispatcher) {
        var url = request.url
        repeat(MAX_REDIRECTS + 1) {
            val hop = fetchOnce(url, request)
            if (hop.response.statusCode !in REDIRECT_CODES) return@withContext hop.response
            url = redirectTarget(url, hop.location) ?: throw IOException("Redirect refused")
        }
        throw IOException("Too many redirects")
    }

    private class Hop(val response: TransportResponse, val location: String?)

    private suspend fun fetchOnce(url: String, request: TransportRequest): Hop {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.instanceFollowRedirects = false
        connection.useCaches = false
        connection.connectTimeout = request.connectTimeoutMillis
        connection.readTimeout = request.readTimeoutMillis
        request.headers.forEach { (name, value) -> connection.setRequestProperty(name, value) }
        return connection.disconnectOnCancel {
            val status = connection.responseCode
            if (status !in 200..299) {
                val hop = Hop(
                    response = TransportResponse(
                        status,
                        connection.contentType,
                        ByteArray(0),
                        url,
                        truncated = false,
                        headers = connection.lowercaseHeaders(),
                    ),
                    location = connection.getHeaderField("Location"),
                )
                // Its body is never read, so free the connection instead of leaving it open.
                connection.disconnect()
                return@disconnectOnCancel hop
            }
            val body = connection.inputStream.use { input -> readCappedBody(input, connection.contentEncoding, request.maxBytes) }
            val response = TransportResponse(status, connection.contentType, body.bytes, url, body.truncated, connection.lowercaseHeaders())
            Hop(response, location = null)
        }
    }
}

/** The status line has a null name; it is not a header. */
private fun HttpURLConnection.lowercaseHeaders(): Map<String, String> = headerFields
    .filterKeys { name -> name != null }
    .map { (name, values) -> name.lowercase() to values.joinToString(", ") }
    .toMap()

/**
 * Runs the blocking [block] and, if the caller is cancelled meanwhile, disconnects so the blocked
 * read throws at once. Unconfined and undispatched, so the disconnect runs on the cancelling
 * thread while this one is still blocked.
 */
private suspend fun <T> HttpURLConnection.disconnectOnCancel(block: () -> T): T = coroutineScope {
    val finished = AtomicBoolean(false)
    val canceller = launch(Dispatchers.Unconfined, start = CoroutineStart.UNDISPATCHED) {
        try {
            awaitCancellation()
        } finally {
            if (!finished.get()) disconnect()
        }
    }
    try {
        block()
    } finally {
        finished.set(true)
        canceller.cancel()
    }
}
