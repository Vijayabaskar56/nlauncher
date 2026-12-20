package com.vijayabaskar.nlauncher.commands

import java.net.URLEncoder
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A site the web search row can search. Its serialized id is stored in settings, [prefix] picks it
 * when typed first, and its URL template holds [TERMS_PLACEHOLDER] where the encoded terms go.
 */
@Serializable
enum class SearchEngine(
    val displayName: String,
    val prefix: String,
    val urlTemplate: String,
) {
    @SerialName("google")
    Google("Google", "g", "https://www.google.com/search?q={terms}"),

    @SerialName("duckduckgo")
    DuckDuckGo("DuckDuckGo", "ddg", "https://duckduckgo.com/?q={terms}"),

    @SerialName("youtube")
    YouTube("YouTube", "yt", "https://www.youtube.com/results?search_query={terms}"),

    @SerialName("wikipedia")
    Wikipedia("Wikipedia", "w", "https://en.wikipedia.org/w/index.php?search={terms}"),

    @SerialName("google-maps")
    GoogleMaps("Google Maps", "maps", "https://www.google.com/maps/search/?api=1&query={terms}"),

    @SerialName("github")
    GitHub("GitHub", "gh", "https://github.com/search?q={terms}"),

    @SerialName("google-play")
    GooglePlay("Google Play", "play", "https://play.google.com/store/search?q={terms}&c=apps"),
}

/** Engines a user may pick as the default: the ones that search the whole web, not one site. */
val defaultSearchEngines: List<SearchEngine> = listOf(SearchEngine.Google, SearchEngine.DuckDuckGo)

private const val TERMS_PLACEHOLDER = "{terms}"

/**
 * A site the user added to search. [urlTemplate] holds the terms placeholder, as
 * [engineTemplateFrom] stores it; a non-blank [prefix] picks it when typed first, ahead of a
 * built-in engine with the same prefix.
 */
data class CustomEngine(
    val name: String,
    val urlTemplate: String,
    val prefix: String = "",
)

/** Every engine a query can pick by its first word. Adding an engine is one enum value above. */
private val ENGINES = SearchEngine.entries.associate { engine -> engine.prefix to (engine.displayName to engine.urlTemplate) }

private const val MAX_TERMS_LENGTH = 512

/**
 * A web search for [query], on the engine its prefix names or [defaultEngine]. The user's
 * [customEngines] are picked by their prefixes too, and win over a built-in one they share.
 * Null for a blank query.
 */
fun webSearch(
    query: String,
    defaultEngine: SearchEngine = SearchEngine.Google,
    customEngines: List<CustomEngine> = emptyList(),
): WebSearch? {
    val words = wordsOf(query)
    if (words.isEmpty()) return null

    val firstWord = words.first().lowercase()
    val prefixed = if (words.size > 1) {
        customEngines.firstOrNull { engine -> engine.prefix.isNotBlank() && engine.prefix.lowercase() == firstWord }
            ?.let { engine -> engine.name to engine.urlTemplate }
            ?: ENGINES[firstWord]
    } else {
        null
    }
    val (engineName, urlTemplate) = prefixed ?: (defaultEngine.displayName to defaultEngine.urlTemplate)
    val termWords = if (prefixed == null) words else words.drop(1)
    val terms = cutToLength(termWords.joinToString(" "), MAX_TERMS_LENGTH)

    // URLEncoder writes a space as `+`, which some sites read literally in a path; `%20` is read the same everywhere.
    val encodedTerms = URLEncoder.encode(terms, "UTF-8").replace("+", "%20")
    return WebSearch(engineName = engineName, terms = terms, url = urlTemplate.replace(TERMS_PLACEHOLDER, encodedTerms))
}

/** The placeholder people know from other browsers; the editor takes it and stores [TERMS_PLACEHOLDER]. */
private const val PERCENT_PLACEHOLDER = "%s"

/**
 * The template to store for what the user typed in the engine editor: `%s` (or the stored
 * placeholder) marks where the terms go, exactly once. Null unless it is an `http` or `https`
 * address with a valid host, so an engine can never run a script or open another app.
 */
fun engineTemplateFrom(input: String): String? {
    val template = input.trim().replace(PERCENT_PLACEHOLDER, TERMS_PLACEHOLDER)
    if (template.windowed(TERMS_PLACEHOLDER.length).count { window -> window == TERMS_PLACEHOLDER } != 1) return null
    val scheme = template.substringBefore("://", missingDelimiterValue = "").lowercase()
    if (scheme !in WEB_SCHEMES) return null
    return template.takeIf { linkIn(template.replace(TERMS_PLACEHOLDER, "x")) != null }
}

/** A stored template as the editor shows it, with `%s` where the terms go. */
fun engineTemplateForEditing(template: String): String = template.replace(TERMS_PLACEHOLDER, PERCENT_PLACEHOLDER)

/** The prefix to store for what the user typed: one word, lowercased, or blank for none. Null when it is more than one word. */
fun enginePrefixFrom(input: String): String? {
    val prefix = input.trim().lowercase()
    return prefix.takeIf { prefix.none(Char::isWhitespace) }
}

/** The words of [text], split on any Unicode whitespace, so a non-breaking space separates words too. */
private fun wordsOf(text: String): List<String> {
    val words = mutableListOf<String>()
    val word = StringBuilder()
    for (character in text) {
        if (character.isWhitespace()) {
            if (word.isNotEmpty()) words += word.toString()
            word.clear()
        } else {
            word.append(character)
        }
    }
    if (word.isNotEmpty()) words += word.toString()
    return words
}

/** At most [maxLength] characters of [text], never splitting a surrogate pair or ending in a space. */
private fun cutToLength(text: String, maxLength: Int): String {
    if (text.length <= maxLength) return text
    val cut = text.take(maxLength)
    val whole = if (cut.last().isHighSurrogate()) cut.dropLast(1) else cut
    return whole.trimEnd()
}

private const val MAX_LINK_LENGTH = 2_048
private const val MAX_HOST_LENGTH = 253
private const val MAX_LABEL_LENGTH = 63
private const val MAX_PORT = 65_535
private const val MAX_IPV4_PART = 255
private const val IPV4_PART_COUNT = 4
private const val LOCALHOST = "localhost"
private val WEB_SCHEMES = listOf("http", "https")

/** Top-level domains that make a schemeless word with a dot a web address. Not the full IANA list. */
private val KNOWN_TOP_LEVEL_DOMAINS: Set<String> = (
    // Common generic domains. `zip`, `mov` and `mobi` are left out on purpose: they read as file names far more often.
    "com org net edu gov mil int io dev app ai co me info biz xyz tech online site blog shop store cloud page " +
        "news live pro name wiki design art studio agency digital email link space website today world " +
        "life network systems software solutions group company services media club fun games social chat " +
        "academy" +
        // Two-letter country codes.
        " ac ad ae af ag al am ao aq ar as at au aw ax az ba bb bd be bf bg bh bi bj bm bn bo br bs bt bw by bz " +
        "ca cc cd cf cg ch ci ck cl cm cn cr cu cv cw cx cy cz de dj dk dm do dz ec ee eg er es et eu fi fj fk " +
        "fm fo fr ga gd ge gf gg gh gi gl gm gn gp gq gr gs gt gu gw gy hk hm hn hr ht hu id ie il im in iq ir " +
        "is it je jm jo jp ke kg kh ki km kn kp kr kw ky kz la lb lc li lk lr ls lt lu lv ly ma mc md mg mh mk " +
        "ml mm mn mo mp mq mr ms mt mu mv mw mx my mz na nc ne nf ng ni nl no np nr nu nz om pa pe pf pg ph pk " +
        "pl pm pn pr ps pt pw py qa re ro rs ru rw sa sb sc sd se sg sh si sk sl sm sn so sr ss st sv sx sy sz " +
        "tc td tf tg th tj tk tl tm tn to tr tt tv tw tz ua ug uk us uy uz va vc ve vg vi vn vu wf ws ye yt za " +
        "zm zw"
    ).split(' ').filter { domain -> domain.isNotEmpty() }.toSet()

/** The web address [query] is, or null when it is not one. */
fun linkIn(query: String): OpenLink? {
    val address = query.trim { character -> character.isWhitespace() }
    val isOneToken = address.none { character -> character.isWhitespace() || character.isISOControl() }
    if (address.isEmpty() || address.length > MAX_LINK_LENGTH || !isOneToken) return null

    val schemeEnd = address.indexOf("://")
    val typedScheme = if (schemeEnd > 0) address.substring(0, schemeEnd).lowercase() else null
    if (typedScheme != null && typedScheme in WEB_SCHEMES) {
        val rest = address.substring(schemeEnd + "://".length)
        val host = hostOf(rest) ?: return null
        if (!isValidHost(host)) return null
        return OpenLink(url = "$typedScheme://$rest", display = rest)
    }

    val host = hostOf(address) ?: return null
    val isLocal = host.equals(LOCALHOST, ignoreCase = true) || isIpv4(host)
    if (isLocal) return OpenLink(url = "http://$address", display = address)
    val hasKnownDomain = host.contains('.') && host.substringAfterLast('.').lowercase() in KNOWN_TOP_LEVEL_DOMAINS
    if (!hasKnownDomain || !isValidHost(host)) return null
    return OpenLink(url = "https://$address", display = address)
}

/**
 * The host at the start of [address], which has no scheme, or null when the authority is not a bare
 * host with an optional port. User info (`a@`) is refused so a link cannot show one site and open another.
 */
private fun hostOf(address: String): String? {
    val authorityEnd = address.indexOfFirst { character -> character == '/' || character == '?' || character == '#' }
    val authority = if (authorityEnd == -1) address else address.substring(0, authorityEnd)
    if (authority.isEmpty() || authority.any { character -> character == '@' || character == '\\' }) return null

    val portStart = authority.indexOf(':')
    if (portStart == -1) return authority
    val port = authority.substring(portStart + 1)
    val isValidPort = port.length in 1..5 && port.all { character -> character in '0'..'9' } && port.toInt() in 1..MAX_PORT
    return if (isValidPort) authority.substring(0, portStart) else null
}

/** True when [host] is an IPv4 address or a name made of valid labels whose last label is not a number. */
private fun isValidHost(host: String): Boolean {
    if (host.isEmpty() || host.length > MAX_HOST_LENGTH) return false
    val labels = host.split('.')
    if (labels.all { label -> label.isNotEmpty() && label.all { character -> character in '0'..'9' } }) return isIpv4(host)
    val endsInNumber = labels.last().all { character -> character in '0'..'9' }
    return !endsInNumber && labels.all(::isValidLabel)
}

/** Letters, digits and hyphens, not starting or ending with a hyphen. Non-ASCII letters allow international names. */
private fun isValidLabel(label: String): Boolean {
    if (label.isEmpty() || label.length > MAX_LABEL_LENGTH) return false
    if (label.first() == '-' || label.last() == '-') return false
    return label.all { character ->
        val isAsciiLetterOrDigit = character in 'a'..'z' || character in 'A'..'Z' || character in '0'..'9'
        val isInternationalLetter = character.code > 0x7F && character.isLetterOrDigit()
        isAsciiLetterOrDigit || isInternationalLetter || character == '-'
    }
}

/** Four dot-separated numbers from 0 to 255, with no leading zeros. */
private fun isIpv4(host: String): Boolean {
    val parts = host.split('.')
    if (parts.size != IPV4_PART_COUNT) return false
    return parts.all { part ->
        val isNumber = part.length in 1..3 && part.all { character -> character in '0'..'9' }
        val hasLeadingZero = part.length > 1 && part.first() == '0'
        isNumber && !hasLeadingZero && part.toInt() <= MAX_IPV4_PART
    }
}
