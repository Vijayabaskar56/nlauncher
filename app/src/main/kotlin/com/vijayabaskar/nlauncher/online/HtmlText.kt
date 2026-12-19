package com.vijayabaskar.nlauncher.online

import java.net.URI

/**
 * [html] as plain text: tags removed, character references decoded and runs of whitespace
 * collapsed to one space. For short snippets such as a search excerpt or a page title, not pages.
 */
fun htmlToPlainText(html: String): String =
    decodeHtmlEntities(html.replace(TAG, "")).replace(WHITESPACE, " ").trim()

/** [text] with named (`&amp;`), decimal (`&#39;`) and hex (`&#x27;`) references decoded. Unknown ones stay. */
fun decodeHtmlEntities(text: String): String {
    if ('&' !in text) return text
    return ENTITY.replace(text) { match ->
        val name = match.groupValues[1]
        val codePoint = when {
            name.startsWith("#x", ignoreCase = true) -> name.substring(2).toIntOrNull(HEX_RADIX)
            name.startsWith("#") -> name.substring(1).toIntOrNull()
            else -> NAMED_ENTITIES[name]
        }
        val isValid = codePoint != null && Character.isValidCodePoint(codePoint) && codePoint != 0
        if (isValid) String(Character.toChars(codePoint!!)) else match.value
    }
}

/**
 * [reference] resolved against [base], when the result is an `http` or `https` address. A
 * protocol-relative `//host/path` takes [base]'s scheme. Null for anything else, such as `data:`
 * or `javascript:`, or text that is not a URI.
 */
fun resolveWebUrl(base: String, reference: String?): String? {
    val trimmed = reference?.trim()?.takeIf(String::isNotEmpty) ?: return null
    val resolved = try {
        URI(base).resolve(trimmed.replace(" ", "%20"))
    } catch (_: Exception) {
        return null
    }
    val scheme = resolved.scheme?.lowercase()
    if (scheme != "https" && scheme != "http") return null
    if (resolved.host.isNullOrEmpty()) return null
    return resolved.toString()
}

private const val HEX_RADIX = 16
private val TAG = Regex("<[^>]*>")
private val WHITESPACE = Regex("""\s+""")
private val ENTITY = Regex("""&(#[xX][0-9a-fA-F]{1,6}|#[0-9]{1,7}|[a-zA-Z][a-zA-Z0-9]{1,31});""")

/** The references page titles and descriptions use; HTML has two thousand more. */
private val NAMED_ENTITIES: Map<String, Int> = mapOf(
    "amp" to '&'.code, "lt" to '<'.code, "gt" to '>'.code, "quot" to '"'.code, "apos" to '\''.code,
    "nbsp" to 0xA0, "ndash" to 0x2013, "mdash" to 0x2014, "hellip" to 0x2026, "middot" to 0xB7,
    "lsquo" to 0x2018, "rsquo" to 0x2019, "ldquo" to 0x201C, "rdquo" to 0x201D, "laquo" to 0xAB,
    "raquo" to 0xBB, "copy" to 0xA9, "reg" to 0xAE, "trade" to 0x2122, "bull" to 0x2022,
    "euro" to 0x20AC, "pound" to 0xA3, "yen" to 0xA5, "cent" to 0xA2, "deg" to 0xB0, "times" to 0xD7,
)
