package com.vijayabaskar.nlauncher.online.website

import com.vijayabaskar.nlauncher.commands.linkIn
import com.vijayabaskar.nlauncher.online.decodeHtmlEntities
import com.vijayabaskar.nlauncher.online.http.charsetOf
import com.vijayabaskar.nlauncher.online.resolveWebUrl
import java.net.URI
import java.nio.charset.Charset
import java.util.Locale

/** What a page says about itself in its head. Every field is null when the page does not say. */
data class PageHead(
    val title: String?,
    val description: String?,
    /** The page's share image (`og:image`, else `twitter:image`). */
    val imageUrl: String?,
    /** The best icon the page names, else the site's `/favicon.ico`. */
    val faviconUrl: String?,
    val siteName: String?,
)

private const val MAX_TITLE_LENGTH = 200
private const val MAX_DESCRIPTION_LENGTH = 300
private const val CHARSET_SNIFF_BYTES = 1024
private const val ICON_TOUCH_SIZE = 180

/** Names a schemeless word could take that only a local network resolves. */
private val LOCAL_SUFFIXES = listOf(".local", ".lan", ".internal", ".home.arpa", ".localhost")
private val IPV4_LITERAL = Regex("""[0-9]+(\.[0-9]+){3}""")

/**
 * The `https` address to preview for [query], or null when it is not a web address worth fetching.
 * Uses the list's own link detection ([linkIn]), and leaves out `http`, `localhost`, IP literals
 * and local-network names, so a keystroke never reaches a device on the user's network.
 */
fun previewUrlFor(query: String): String? = linkIn(query)?.url?.takeIf(::isFetchableWebUrl)

/**
 * Whether [url] is an `https` address on a public name, so fetching it never reaches a device on
 * the user's network. Pictures a page names (its icon) pass through this too, since the page, not
 * the user, chose them.
 */
fun isFetchableWebUrl(url: String): Boolean {
    if (!url.startsWith("https://")) return false
    val host = try {
        URI(url).host
    } catch (_: Exception) {
        null
    }?.lowercase(Locale.ROOT)?.trimEnd('.') ?: return false
    val isLocal = host == "localhost" || IPV4_LITERAL.matches(host) || host.startsWith("[") ||
        LOCAL_SUFFIXES.any { suffix -> host.endsWith(suffix) }
    return !isLocal
}

/**
 * The charset to read a page in: the `Content-Type` header's, else a `<meta>` charset in the first
 * kilobyte, else UTF-8.
 */
fun pageCharset(bytes: ByteArray, contentType: String?): Charset {
    charsetOf(contentType)?.let { charset -> return charset }
    val start = String(bytes, 0, minOf(bytes.size, CHARSET_SNIFF_BYTES), Charsets.ISO_8859_1)
    val named = META_CHARSET.find(start)?.groupValues?.get(1) ?: return Charsets.UTF_8
    return try {
        Charset.forName(named)
    } catch (_: Exception) {
        Charsets.UTF_8
    }
}

/** The head of the page at [pageUrl], from its (possibly cut) [html]. */
fun parsePageHead(html: String, pageUrl: String): PageHead {
    val head = html
        .replace(COMMENT, " ")
        .replace(SCRIPT_OR_STYLE, " ")
        .let { text -> BODY_START.find(text)?.let { body -> text.substring(0, body.range.first) } ?: text }

    val metas = mutableMapOf<String, String>()
    val icons = mutableListOf<IconLink>()
    var base = pageUrl
    for (tag in HEAD_TAG.findAll(head)) {
        val attributes = attributesOf(tag.groupValues[2])
        when (tag.groupValues[1].lowercase(Locale.ROOT)) {
            "meta" -> {
                val key = (attributes["property"] ?: attributes["name"])?.lowercase(Locale.ROOT) ?: continue
                val content = attributes["content"]?.let(::cleanText) ?: continue
                metas.putIfAbsent(key, content)
            }
            "link" -> iconLinkOf(attributes)?.let(icons::add)
            "base" -> attributes["href"]?.let { href -> resolveWebUrl(pageUrl, href) }?.let { resolved -> base = resolved }
        }
    }
    val titleTag = TITLE.find(head)?.groupValues?.get(1)?.let(::cleanText)

    return PageHead(
        title = (metas["og:title"] ?: metas["twitter:title"] ?: titleTag)?.let { title -> cut(title, MAX_TITLE_LENGTH) },
        description = (metas["og:description"] ?: metas["description"] ?: metas["twitter:description"])
            ?.let { description -> cut(description, MAX_DESCRIPTION_LENGTH) },
        imageUrl = listOf("og:image:secure_url", "og:image", "og:image:url", "twitter:image", "twitter:image:src")
            .firstNotNullOfOrNull { key -> resolveWebUrl(base, metas[key]) },
        faviconUrl = bestIcon(icons)?.let { icon -> resolveWebUrl(base, icon.href) } ?: resolveWebUrl(pageUrl, "/favicon.ico"),
        siteName = metas["og:site_name"]?.let { name -> cut(name, MAX_TITLE_LENGTH) },
    )
}

private class IconLink(val href: String, val size: Int)

private fun iconLinkOf(attributes: Map<String, String>): IconLink? {
    val relations = attributes["rel"]?.lowercase(Locale.ROOT)?.split(WHITESPACE).orEmpty()
    val isTouchIcon = "apple-touch-icon" in relations || "apple-touch-icon-precomposed" in relations
    if ("icon" !in relations && !isTouchIcon) return null
    val href = attributes["href"]?.trim()?.takeIf(String::isNotEmpty) ?: return null
    // Android draws no SVG without an extra decoder, and a mask icon is a one-colour SVG.
    val isSvg = attributes["type"].equals("image/svg+xml", ignoreCase = true) ||
        href.substringBefore('?').endsWith(".svg", ignoreCase = true)
    if (isSvg || "mask-icon" in relations) return null
    val size = attributes["sizes"]?.lowercase(Locale.ROOT)?.split(WHITESPACE)
        ?.mapNotNull { pair -> pair.substringBefore('x').toIntOrNull() }
        ?.maxOrNull()
        ?: if (isTouchIcon) ICON_TOUCH_SIZE else 0
    return IconLink(href, size)
}

/** The largest icon named, so it stays sharp at list size. */
private fun bestIcon(icons: List<IconLink>): IconLink? = icons.maxByOrNull { icon -> icon.size }

private fun attributesOf(text: String): Map<String, String> = buildMap {
    for (match in ATTRIBUTE.findAll(text)) {
        val name = match.groupValues[1].lowercase(Locale.ROOT)
        val value = match.groups[2]?.value ?: match.groups[3]?.value ?: match.groups[4]?.value ?: ""
        putIfAbsent(name, decodeHtmlEntities(value))
    }
}

private fun cleanText(text: String): String? =
    decodeHtmlEntities(text).replace(WHITESPACE, " ").trim().takeIf(String::isNotEmpty)

/** At most [maxLength] characters, never splitting a surrogate pair, ending in `…` when cut. */
private fun cut(text: String, maxLength: Int): String {
    if (text.length <= maxLength) return text
    val cutText = text.take(maxLength - 1)
    val whole = if (cutText.last().isHighSurrogate()) cutText.dropLast(1) else cutText
    return whole.trimEnd() + "…"
}

private val OPTIONS = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
private val COMMENT = Regex("<!--.*?-->", OPTIONS)
private val SCRIPT_OR_STYLE = Regex("""<(script|style|noscript)\b[^>]*>.*?</\1\s*>""", OPTIONS)
private val BODY_START = Regex("""<body\b""", RegexOption.IGNORE_CASE)
private val HEAD_TAG = Regex("""<(meta|link|base)\b([^>]*)>""", RegexOption.IGNORE_CASE)
private val TITLE = Regex("""<title\b[^>]*>(.*?)</title\s*>""", OPTIONS)
/** Never starts inside a name: trying every letter of a very long one took minutes. */
private val ATTRIBUTE = Regex("""(?<![-a-zA-Z0-9_:.])([a-zA-Z_:][-a-zA-Z0-9_:.]*)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s"'>]+))""")
private val META_CHARSET = Regex("""<meta\b[^>]*charset\s*=\s*["']?([a-zA-Z0-9_.:-]+)""", RegexOption.IGNORE_CASE)
private val WHITESPACE = Regex("""\s+""")
