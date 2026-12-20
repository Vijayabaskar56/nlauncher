package com.vijayabaskar.nlauncher.online.website

import com.vijayabaskar.nlauncher.online.http.HttpGet
import com.vijayabaskar.nlauncher.online.http.OnlineHttpClient
import com.vijayabaskar.nlauncher.online.http.mediaTypeOf
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Duration

/** The head sits at the top of a page; 64 KB holds it on all but the most bloated pages. */
const val MAX_PAGE_BYTES = 64 * 1024

private val PREVIEW_CACHE_TTL: Duration = Duration.ofMinutes(30)
private val HTML_TYPES = setOf("text/html", "application/xhtml+xml")

/** A typed web address's own description of itself. */
data class WebsitePreview(
    /** The address the page came from, after redirects. Open this one. */
    val url: String,
    val title: String?,
    val description: String?,
    val imageUrl: String?,
    val faviconUrl: String?,
    val siteName: String?,
)

/**
 * Fetches the first [MAX_PAGE_BYTES] of the page a query names (see [previewUrlFor]) and reads its
 * head. Debouncing keystrokes is the caller's job. Pages stay in memory only, never on disk.
 */
class WebsiteSource(
    private val http: OnlineHttpClient,
    private val parseDispatcher: CoroutineDispatcher = Dispatchers.Default,
) {
    /** The preview of the site [query] is, or null when it is no address, is offline, fails, or says nothing of itself. */
    suspend fun search(query: String): WebsitePreview? {
        val url = previewUrlFor(query) ?: return null
        val body = http.get(
            HttpGet(
                url = url,
                cacheTtl = PREVIEW_CACHE_TTL,
                maxBytes = MAX_PAGE_BYTES,
                accept = "text/html,application/xhtml+xml",
            ),
        ) ?: return null
        val mediaType = mediaTypeOf(body.contentType)
        if (mediaType != null && mediaType !in HTML_TYPES) return null
        return withContext(parseDispatcher) {
            val html = String(body.bytes, pageCharset(body.bytes, body.contentType))
            val head = parsePageHead(html, body.finalUrl)
            if (head.title == null && head.description == null) return@withContext null
            WebsitePreview(
                url = body.finalUrl,
                title = head.title,
                description = head.description,
                imageUrl = head.imageUrl,
                faviconUrl = head.faviconUrl,
                siteName = head.siteName,
            )
        }
    }
}
