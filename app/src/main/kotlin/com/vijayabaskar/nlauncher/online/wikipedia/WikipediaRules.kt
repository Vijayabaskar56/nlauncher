package com.vijayabaskar.nlauncher.online.wikipedia

import com.vijayabaskar.nlauncher.online.htmlToPlainText
import com.vijayabaskar.nlauncher.online.resolveWebUrl
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.URI
import java.net.URLEncoder
import java.util.Locale

/** One Wikipedia article a search found. */
data class WikipediaArticle(
    val title: String,
    /** The short description, such as `General-purpose programming language`, when the wiki has one. */
    val description: String?,
    /** A plain-text passage of the article around the match, without markup. */
    val extract: String,
    /** A small lead image, when the article has one. */
    val thumbnailUrl: String?,
    /** The article's page, to open in the browser. */
    val url: String,
)

/** Shorter queries match too much to be worth a request. */
const val MIN_WIKIPEDIA_QUERY_LENGTH = 3

/** The REST search returns at most this many pages. */
const val MAX_WIKIPEDIA_RESULTS = 10

private const val MAX_QUERY_LENGTH = 300
private const val FALLBACK_LANGUAGE = "en"
private val LANGUAGE_CODE = Regex("[a-z]{2,3}")

/** Old ISO codes Java may still report, and the codes Wikipedia uses for them. */
private val WIKIPEDIA_LANGUAGES = mapOf("iw" to "he", "in" to "id", "ji" to "yi", "nb" to "no")

/**
 * The wiki to search: [customBaseUrl] when it is a valid `https` address, otherwise the Wikipedia
 * of [locale]'s language, such as `https://de.wikipedia.org`. Never ends in a slash.
 */
fun wikipediaBaseUrl(customBaseUrl: String?, locale: Locale): String {
    customBaseUrl?.let(::validBaseUrl)?.let { custom -> return custom }
    val language = locale.language.lowercase(Locale.ROOT)
        .let { code -> WIKIPEDIA_LANGUAGES[code] ?: code }
        .takeIf(LANGUAGE_CODE::matches)
        ?: FALLBACK_LANGUAGE
    return "https://$language.wikipedia.org"
}

private fun validBaseUrl(text: String): String? {
    val trimmed = text.trim().trimEnd('/')
    val uri = try {
        URI(trimmed)
    } catch (_: Exception) {
        return null
    }
    val isHttps = uri.scheme.equals("https", ignoreCase = true)
    val hasPlainAuthority = !uri.host.isNullOrEmpty() && uri.userInfo == null && uri.query == null && uri.fragment == null
    return trimmed.takeIf { isHttps && hasPlainAuthority }
}

/**
 * The MediaWiki REST full-text search for [query] on the wiki at [baseUrl], or null when the query
 * is too short or too long to send. The REST API lives at `/w/rest.php` on Wikipedia and on most
 * wikis that keep MediaWiki's default layout.
 */
fun wikipediaSearchUrl(baseUrl: String, query: String, limit: Int): String? {
    val terms = query.trim()
    if (terms.length < MIN_WIKIPEDIA_QUERY_LENGTH || terms.length > MAX_QUERY_LENGTH) return null
    val encoded = URLEncoder.encode(terms, "UTF-8").replace("+", "%20")
    val count = limit.coerceIn(1, MAX_WIKIPEDIA_RESULTS)
    return "$baseUrl/w/rest.php/v1/search/page?q=$encoded&limit=$count"
}

/** The articles in a REST search response from the wiki at [baseUrl], or none when it does not parse. */
fun parseWikipediaSearch(json: String, baseUrl: String): List<WikipediaArticle> {
    val response = try {
        JSON.decodeFromString<SearchResponse>(json)
    } catch (_: Exception) {
        return emptyList()
    }
    return response.pages.mapNotNull { page -> page.toArticle(baseUrl) }
}

private fun SearchPage.toArticle(baseUrl: String): WikipediaArticle? {
    val title = title?.trim()?.takeIf(String::isNotEmpty) ?: return null
    val pageKey = key?.takeIf(String::isNotBlank) ?: title.replace(' ', '_')
    return WikipediaArticle(
        title = title,
        description = description?.trim()?.takeIf(String::isNotEmpty),
        extract = excerpt?.let(::htmlToPlainText).orEmpty(),
        thumbnailUrl = resolveWebUrl("$baseUrl/", thumbnail?.url)?.let(::httpsOnly),
        url = "$baseUrl/wiki/${articlePath(pageKey)}",
    )
}

/** Wikimedia serves every image over https; an `http` thumbnail would only be refused later. */
private fun httpsOnly(url: String): String? = url.takeIf { address -> address.startsWith("https://") }

/** [key] encoded for a path, keeping the `_`, `:` and `/` article paths use. */
private fun articlePath(key: String): String =
    URLEncoder.encode(key, "UTF-8").replace("+", "%20").replace("%3A", ":").replace("%2F", "/")

private val JSON = Json { ignoreUnknownKeys = true }

@Serializable
private class SearchResponse(val pages: List<SearchPage> = emptyList())

@Serializable
private class SearchPage(
    val key: String? = null,
    val title: String? = null,
    val excerpt: String? = null,
    val description: String? = null,
    val thumbnail: Thumbnail? = null,
)

@Serializable
private class Thumbnail(val url: String? = null)
