package com.vijayabaskar.nlauncher.online.http

/** One GET as the transport sends it. Headers are already complete; the transport adds none. */
class TransportRequest(
    val url: String,
    val headers: Map<String, String>,
    val connectTimeoutMillis: Int,
    val readTimeoutMillis: Int,
    /** The transport stops reading the decoded body after this many bytes. */
    val maxBytes: Int,
)

class TransportResponse(
    val statusCode: Int,
    /** The `Content-Type` header as sent, such as `text/html; charset=utf-8`, or null. */
    val contentType: String?,
    /** The decoded body, at most the request's `maxBytes`. Empty for a status outside 2xx. */
    val body: ByteArray,
    /** The address the body came from, after redirects. */
    val finalUrl: String,
    /** True when the body was longer than `maxBytes` and was cut there. */
    val truncated: Boolean,
    /** Response headers by lowercase name, several values joined with `, `. */
    val headers: Map<String, String> = emptyMap(),
)

/**
 * Sends one GET. Throws on a connection, timeout or protocol failure. Cancelling the caller must
 * stop a blocked read, so an implementation closes its connection when cancelled.
 */
fun interface HttpTransport {
    suspend fun execute(request: TransportRequest): TransportResponse
}
