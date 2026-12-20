package com.vijayabaskar.nlauncher.localsearch

import com.vijayabaskar.nlauncher.search.FoldedText

/** How a query matched one field of a local item (a contact's name, an event's title, a file's name), best first. */
enum class FieldMatch {
    /** The field starts with the whole query: "anna l" in "Anna Lee". */
    Prefix,

    /** Every query word starts a word of the field: "lee" in "Anna Lee". */
    WordStart,

    /** Every query word appears somewhere in the field: "ann" in "Joanna". */
    Contains,
}

/** A query prepared once for matching many fields: folded the same way app labels are. */
class LocalQuery private constructor(
    /** Folded query words, without blanks. */
    val words: List<String>,
    /** The folded words joined by one space. */
    val phrase: String,
    /**
     * The longest word as typed, unfolded. Content providers prefilter with SQL `LIKE`, which only
     * ignores ASCII case, so they are given the word the user typed; the rules then decide.
     */
    val longestRawWord: String,
) {
    companion object {
        fun of(query: String): LocalQuery? {
            val rawWords = query.trim().split(WHITESPACE).filter(String::isNotEmpty)
            if (rawWords.isEmpty()) return null
            val words = FoldedText.of(query).text.split(' ').filter(String::isNotEmpty)
            if (words.isEmpty()) return null
            return LocalQuery(words, words.joinToString(" "), rawWords.maxBy(String::length))
        }

        private val WHITESPACE = Regex("\\s+")
    }
}

/** How [query] matches [text], or null when some query word is missing from it. */
fun matchField(text: String, query: LocalQuery, allowContains: Boolean = true): FieldMatch? {
    val folded = FoldedText.of(text)
    if (folded.text.startsWith(query.phrase)) return FieldMatch.Prefix
    val everyWordStartsAWord = query.words.all { word ->
        folded.wordStarts.any { start -> folded.text.startsWith(word, start) }
    }
    if (everyWordStartsAWord) return FieldMatch.WordStart
    if (!allowContains) return null
    return if (query.words.all(folded.text::contains)) FieldMatch.Contains else null
}

/** The better of two matches, either of which may be missing. */
fun bestOf(first: FieldMatch?, second: FieldMatch?): FieldMatch? = when {
    first == null -> second
    second == null -> first
    else -> minOf(first, second)
}

/** The escape char for [likeContains] patterns; selections add `ESCAPE '\'` after each `LIKE ?`. */
const val LIKE_ESCAPE_CLAUSE = "ESCAPE '\\'"

/** A SQL `LIKE` pattern that finds [text] anywhere, with its own `%`, `_` and `\` taken literally. */
fun likeContains(text: String): String {
    val escaped = buildString(text.length + 2) {
        for (char in text) {
            if (char == '%' || char == '_' || char == '\\') append('\\')
            append(char)
        }
    }
    return "%$escaped%"
}
