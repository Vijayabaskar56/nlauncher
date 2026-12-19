package com.vijayabaskar.nlauncher.online.wikipedia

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
    /** The first sentences of the article's intro as plain text; empty when the wiki gives none. */
    val extract: String,
    /** The lead image, about [THUMBNAIL_WIDTH] px wide, when the article has one. */
    val thumbnailUrl: String?,
    /** The article's page, to open in the browser. */
    val url: String,
)

/** Shorter queries match too much to be worth a request. */
const val MIN_WIKIPEDIA_QUERY_LENGTH = 3

/** More than a list shows; the search API itself allows far more. */
const val MAX_WIKIPEDIA_RESULTS = 10

const val THUMBNAIL_WIDTH = 240
private const val EXTRACT_SENTENCES = 2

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
    customBaseUrl?.let(::customWikiBaseUrl)?.let { custom -> return custom }
    val language = locale.language.lowercase(Locale.ROOT)
        .let { code -> WIKIPEDIA_LANGUAGES[code] ?: code }
        .takeIf(LANGUAGE_CODE::matches)
        ?: FALLBACK_LANGUAGE
    return "https://$language.wikipedia.org"
}

/**
 * What the user typed as their wiki, ready to store: blank for Wikipedia, a bare host given
 * `https://`, or null when it cannot be a plain `https` address.
 */
fun typedWikiBaseUrl(text: String): String? {
    val typed = text.trim()
    if (typed.isEmpty()) return ""
    return customWikiBaseUrl(if ("://" in typed) typed else "https://$typed")
}

/** [text] as a wiki's base address, without a trailing slash, or null unless it is a plain `https` address. */
fun customWikiBaseUrl(text: String): String? {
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
 * One MediaWiki API request for [query] on the wiki at [baseUrl] that returns each article's
 * title, description, intro, lead image and address, or null when the query is too short or too
 * long to send. The API lives at `/w/api.php` on Wikipedia and on wikis that keep MediaWiki's
 * default layout. Intros and images come from the TextExtracts and PageImages extensions, which
 * every Wikipedia has; on a wiki without them those fields are empty.
 */
fun wikipediaSearchUrl(baseUrl: String, query: String, limit: Int): String? {
    val terms = query.trim()
    if (terms.length < MIN_WIKIPEDIA_QUERY_LENGTH || terms.length > MAX_QUERY_LENGTH) return null
    val encoded = URLEncoder.encode(terms, "UTF-8").replace("+", "%20")
    val count = limit.coerceIn(1, MAX_WIKIPEDIA_RESULTS)
    return "$baseUrl/w/api.php?action=query&format=json&formatversion=2" +
        "&generator=search&gsrnamespace=0&gsrlimit=$count&gsrsearch=$encoded" +
        "&prop=extracts%7Cpageimages%7Cdescription%7Cinfo&inprop=url" +
        "&exintro=1&explaintext=1&exsentences=$EXTRACT_SENTENCES&exlimit=max" +
        "&piprop=thumbnail&pithumbsize=$THUMBNAIL_WIDTH&pilimit=max"
}

/** The articles in a search response from the wiki at [baseUrl], best first, or none when it does not parse. */
fun parseWikipediaSearch(json: String, baseUrl: String): List<WikipediaArticle> {
    val response = try {
        JSON.decodeFromString<QueryResponse>(json)
    } catch (_: Exception) {
        return emptyList()
    }
    // The API lists pages in no set order; `index` is the search's rank.
    return response.query?.pages.orEmpty()
        .sortedBy { page -> page.index ?: Int.MAX_VALUE }
        .mapNotNull { page -> page.toArticle(baseUrl) }
}

private fun QueryPage.toArticle(baseUrl: String): WikipediaArticle? {
    val title = title?.trim()?.takeIf(String::isNotEmpty) ?: return null
    return WikipediaArticle(
        title = title,
        description = description?.trim()?.takeIf(String::isNotEmpty),
        extract = extract?.replace(WHITESPACE, " ")?.trim().orEmpty(),
        thumbnailUrl = resolveWebUrl("$baseUrl/", thumbnail?.source)?.let(::httpsOnly),
        url = fullurl?.let(::httpsOnly) ?: "$baseUrl/wiki/${articlePath(title.replace(' ', '_'))}",
    )
}

/** Wikimedia serves everything over https; an `http` address would only be refused later. */
private fun httpsOnly(url: String): String? = url.takeIf { address -> address.startsWith("https://") }

/** [key] encoded for a path, keeping the `_`, `:` and `/` article paths use. */
private fun articlePath(key: String): String =
    URLEncoder.encode(key, "UTF-8").replace("+", "%20").replace("%3A", ":").replace("%2F", "/")

private val WHITESPACE = Regex("""\s+""")

private val JSON = Json { ignoreUnknownKeys = true }

@Serializable
private class QueryResponse(val query: QueryPages? = null)

@Serializable
private class QueryPages(val pages: List<QueryPage> = emptyList())

@Serializable
private class QueryPage(
    val index: Int? = null,
    val title: String? = null,
    val extract: String? = null,
    val description: String? = null,
    val thumbnail: Thumbnail? = null,
    val fullurl: String? = null,
)

@Serializable
private class Thumbnail(val source: String? = null)
