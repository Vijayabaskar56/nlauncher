package com.vijayabaskar.nlauncher.search

/** One thing a query can find: an app, an app shortcut or a setting. */
class SearchCandidate<T>(
    val item: T,
    /** Stable across restarts. It is the key of this item's entry in [UsageHistory]. */
    val id: String,
    val label: String,
    /** Other words that find the item, such as the user's tags. They match but are never highlighted. */
    val aliases: List<String> = emptyList(),
    /** Breaks a tie between kinds: of two equally good matches, the lower one comes first. */
    val kindOrder: Int = 0,
)

class SearchMatch<T>(
    val item: T,
    /** The parts of the candidate's label, as given, that the query matched. Empty for an alias match. */
    val labelHighlights: List<IntRange>,
)

/**
 * The candidates [query] finds, best first. What the user opened before counts: [usage] lifts the
 * items they open often, and the one they picked last time they typed this query.
 * A blank query keeps every candidate in the order given.
 */
fun <T> search(
    candidates: List<SearchCandidate<T>>,
    query: String,
    usage: UsageHistory,
    nowMs: Long,
): List<SearchMatch<T>> {
    if (query.isBlank()) return candidates.map { candidate -> SearchMatch(candidate.item, emptyList()) }

    return candidates
        .mapNotNull { candidate -> bestRank(candidate, query)?.let { rank -> rank to candidate } }
        .sortedWith(compareBy({ (rank, _) -> rank }, { (_, candidate) -> candidate.kindOrder }))
        .map { (_, candidate) -> SearchMatch(candidate.item, emptyList()) }
}

private fun bestRank(candidate: SearchCandidate<*>, query: String): MatchRank? =
    (listOf(candidate.label) + candidate.aliases).mapNotNull { text -> matchRank(text, query) }.minOrNull()
