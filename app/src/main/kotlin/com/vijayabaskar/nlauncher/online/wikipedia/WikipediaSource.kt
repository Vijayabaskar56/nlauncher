package com.vijayabaskar.nlauncher.online.wikipedia

import com.vijayabaskar.nlauncher.online.http.HttpGet
import com.vijayabaskar.nlauncher.online.http.OnlineHttpClient
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Duration
import java.util.Locale

/** Articles change slowly; a quarter hour lets retyping a query answer at once. */
private val SEARCH_CACHE_TTL: Duration = Duration.ofMinutes(15)

private const val MAX_RESPONSE_BYTES = 256 * 1024

/**
 * Searches Wikipedia, or the wiki [baseUrl] names, through the MediaWiki REST API, which needs no
 * key. Debouncing keystrokes is the caller's job. Results stay in memory only: a query never
 * reaches the disk.
 */
class WikipediaSource(
    private val http: OnlineHttpClient,
    /** Read on each search, so a change of language or custom wiki applies at once. */
    private val baseUrl: () -> String = { wikipediaBaseUrl(null, Locale.getDefault()) },
    private val parseDispatcher: CoroutineDispatcher = Dispatchers.Default,
) {
    /** The articles [query] finds, best first, at most [limit]; none offline, on a failure or under three characters. */
    suspend fun search(query: String, limit: Int): List<WikipediaArticle> {
        if (limit <= 0) return emptyList()
        val wiki = baseUrl()
        val url = wikipediaSearchUrl(wiki, query, limit) ?: return emptyList()
        val body = http.get(
            HttpGet(url = url, cacheTtl = SEARCH_CACHE_TTL, maxBytes = MAX_RESPONSE_BYTES, accept = "application/json"),
        ) ?: return emptyList()
        if (body.truncated) return emptyList()
        return withContext(parseDispatcher) { parseWikipediaSearch(body.text(), wiki).take(limit) }
    }
}
