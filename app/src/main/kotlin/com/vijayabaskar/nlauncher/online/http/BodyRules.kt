package com.vijayabaskar.nlauncher.online.http

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.URI
import java.nio.charset.Charset
import java.util.zip.GZIPInputStream

/** A body read up to a cap. [truncated] is true when the stream had more than the cap. */
class CappedBody(val bytes: ByteArray, val truncated: Boolean)

/**
 * Reads [input] as [contentEncoding] says (`gzip` is unpacked, anything else is read as is) and
 * stops after [maxBytes] decoded bytes. The cap counts what the caller gets, not what was sent, so
 * a small gzip body cannot unpack into more than [maxBytes].
 */
fun readCappedBody(input: InputStream, contentEncoding: String?, maxBytes: Int): CappedBody {
    val isGzip = contentEncoding?.trim().equals("gzip", ignoreCase = true)
    val decoded = if (isGzip) GZIPInputStream(input) else input
    val output = ByteArrayOutputStream(minOf(maxBytes, INITIAL_BUFFER_BYTES))
    val buffer = ByteArray(READ_CHUNK_BYTES)
    while (output.size() < maxBytes) {
        val wanted = minOf(buffer.size, maxBytes - output.size())
        val read = decoded.read(buffer, 0, wanted)
        if (read < 0) return CappedBody(output.toByteArray(), truncated = false)
        output.write(buffer, 0, read)
    }
    // At the cap: one more byte tells a body of exactly maxBytes from a longer one.
    val hasMore = decoded.read() >= 0
    return CappedBody(output.toByteArray(), truncated = hasMore)
}

private const val READ_CHUNK_BYTES = 8 * 1024
private const val INITIAL_BUFFER_BYTES = 16 * 1024

/**
 * Where a redirect from [currentUrl] to [location] leads, or null when it must not be followed:
 * no location, not a web address, or a step down from `https` to `http`.
 */
fun redirectTarget(currentUrl: String, location: String?): String? {
    if (location.isNullOrBlank()) return null
    val target = try {
        URI(currentUrl).resolve(location.trim())
    } catch (_: Exception) {
        return null
    }
    val scheme = target.scheme?.lowercase() ?: return null
    if (scheme != "https" && scheme != "http") return null
    if (target.host.isNullOrEmpty()) return null
    val isDowngrade = currentUrl.startsWith("https:", ignoreCase = true) && scheme == "http"
    if (isDowngrade) return null
    return target.toString()
}

/** The `charset` a `Content-Type` header names, or null when it names none or one Java lacks. */
fun charsetOf(contentType: String?): Charset? {
    val name = contentType
        ?.split(';')
        ?.drop(1)
        ?.map(String::trim)
        ?.firstOrNull { parameter -> parameter.startsWith("charset=", ignoreCase = true) }
        ?.substringAfter('=')
        ?.trim('"', '\'', ' ')
        ?: return null
    return try {
        Charset.forName(name)
    } catch (_: Exception) {
        null
    }
}

/** The media type of a `Content-Type` header without its parameters, lowercased, such as `text/html`. */
fun mediaTypeOf(contentType: String?): String? =
    contentType?.substringBefore(';')?.trim()?.lowercase()?.takeIf(String::isNotEmpty)
