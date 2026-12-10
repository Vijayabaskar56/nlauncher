package com.vijayabaskar.nlauncher.search

/** How well a label matches a query, best first. */
enum class MatchRank {
    LabelPrefix,
    WordPrefix,
    Substring,
    Subsequence,
}

private val wordSeparator = Regex("[^\\p{L}\\p{N}]+")

fun matchRank(label: String, query: String): MatchRank? {
    val normalizedLabel = label.lowercase()
    val normalizedQuery = query.trim().lowercase()
    val startsAWord = normalizedLabel.split(wordSeparator).any { word -> word.startsWith(normalizedQuery) }

    return when {
        normalizedLabel.startsWith(normalizedQuery) -> MatchRank.LabelPrefix
        startsAWord -> MatchRank.WordPrefix
        normalizedLabel.contains(normalizedQuery) -> MatchRank.Substring
        isSubsequence(normalizedQuery, normalizedLabel) -> MatchRank.Subsequence
        else -> null
    }
}

/** Keeps the items whose label matches [query], best match first. Ties keep their input order. */
fun <T> searchByLabel(items: List<T>, query: String, labelOf: (T) -> String): List<T> {
    if (query.isBlank()) return items

    return items
        .mapNotNull { item -> matchRank(labelOf(item), query)?.let { rank -> rank to item } }
        .sortedBy { (rank, _) -> rank }
        .map { (_, item) -> item }
}

private fun isSubsequence(needle: String, haystack: String): Boolean {
    var matchedChars = 0
    for (char in haystack) {
        if (matchedChars < needle.length && char == needle[matchedChars]) matchedChars++
    }
    return matchedChars == needle.length
}
