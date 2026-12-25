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
    /**
     * True when [aliases] are words the user never chose or saw, such as a setting's keywords.
     * They find the item only from the start of a word, and rank below any name the query is in,
     * so typing part of an app's name is never answered with a settings page first.
     */
    val aliasesAreHints: Boolean = false,
    /**
     * The user's tags on the item. They match like [aliases] the user chose, just under the same
     * class of label match, whatever [aliasesAreHints] says, and are never highlighted.
     */
    val tags: List<String> = emptyList(),
    /**
     * True for an item that should give way to the user's own things, such as a settings page.
     * It ranks below every candidate that does not yield and whose name, or a word of it, starts
     * with the query, whatever use or picks lift it, and its own name matches only from the start of a word (or a typo of
     * one), never by letters scattered across its words.
     */
    val yieldsToNames: Boolean = false,
    /**
     * The label spelled in Latin letters when it is written in another script ("Yandeks" for
     * "Яндекс"); see [latinSpellingsOf]. It is the item's own name, so a match on it counts like
     * one on an alias the user chose and holds a yielding candidate down like the label does, but
     * ranks just under the same class of match on a label as written, and is never highlighted.
     */
    val latinSpellings: List<String> = emptyList(),
    /** The item's own name while [label] is one the user gave it. It matches as [latinSpellings] do. */
    val originalLabel: String? = null,
) {
    /**
     * Folded once and kept, so a candidate reused across keystrokes pays for folding only on the
     * first. Several search threads may race to fill it; any of them gives the same value.
     */
    internal val foldedLabel: FoldedText by lazy(LazyThreadSafetyMode.PUBLICATION) { FoldedText.of(label) }

    internal val foldedAliases: List<FoldedText> by lazy(LazyThreadSafetyMode.PUBLICATION) { aliases.map(FoldedText::of) }

    internal val foldedTags: List<FoldedText> by lazy(LazyThreadSafetyMode.PUBLICATION) { tags.map(FoldedText::of) }

    /** [latinSpellings] and [originalLabel]. */
    internal val foldedOtherNames: List<FoldedText> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        (latinSpellings + listOfNotNull(originalLabel)).map(FoldedText::of)
    }
}

class SearchMatch<T>(
    val item: T,
    /** The parts of the candidate's label, as given, that the query matched. Empty for an alias match. */
    val labelHighlights: List<IntRange>,
)

/**
 * The candidates [query] finds, best first. What the user opened before counts: [usage] lifts the
 * items they open often and recently, and the one they picked when they last typed this query.
 * A blank query keeps every candidate in the order given.
 *
 * A candidate's score is how well its text matched ([matchScore]) plus a lift for frecency, which
 * is capped below the gap between a whole-label prefix and a loose match, plus a lift for a
 * remembered pick, which is large enough to put that pick first. A candidate that yields
 * ([SearchCandidate.yieldsToNames]) is held just below the weakest candidate that does not yield
 * and has a name, or a word of it, starting with the query, so a settings page never comes before
 * an app named with what was typed. An app that only contains the query ("lock" in "Clock") does
 * not hold a setting named with it ("Lock screen") down.
 */
fun <T> search(
    candidates: List<SearchCandidate<T>>,
    query: String,
    usage: UsageHistory,
    nowMs: Long,
): List<SearchMatch<T>> {
    if (query.isBlank()) return candidates.map { candidate -> SearchMatch(candidate.item, emptyList()) }

    val words = FoldedText.of(query).text.split(' ').filter(String::isNotEmpty)
    if (words.isEmpty()) return emptyList()
    val phrase = words.joinToString(" ")
    val pickBoosts = usage.pickBoosts(query)

    val ranked = ArrayList<RankedCandidate<T>>()
    var yieldingCeiling = Double.POSITIVE_INFINITY
    candidates.forEachIndexed { inputIndex, candidate ->
        val textMatch = candidate.matchWords(words, phrase) ?: return@forEachIndexed
        val score = textMatch.score + usage.frecencyBoost(candidate.id, nowMs) + (pickBoosts[candidate.id] ?: 0.0)
        if (!candidate.yieldsToNames && textMatch.nameStartsWithQuery) yieldingCeiling = minOf(yieldingCeiling, score)
        ranked.add(RankedCandidate(candidate, textMatch.highlights, score, inputIndex))
    }
    for (entry in ranked) {
        if (entry.candidate.yieldsToNames) entry.rankScore = minOf(entry.score, yieldingCeiling - YIELD_GAP)
    }
    ranked.sortWith(rankedOrder)
    return ranked.map { entry -> SearchMatch(entry.candidate.item, entry.highlights) }
}

/** How much each class of text match is worth. The gaps leave room for the usage lifts below. */
private fun matchScore(matchClass: MatchClass): Double = when (matchClass) {
    MatchClass.LabelPrefix -> 100.0
    MatchClass.WordPrefix -> 90.0
    MatchClass.Acronym -> 80.0
    MatchClass.Substring -> 60.0
    MatchClass.Subsequence -> 40.0
    MatchClass.Typo -> 20.0
}

/** How far under the weakest name it gives way to a yielding candidate is held. */
private const val YIELD_GAP = 0.001

/** An alias or tag match ranks below the same class of label match but above the next class down. */
private const val ALIAS_PENALTY = 5.0

/**
 * What a match on a hint is worth: under a substring match on a name (60) and above letters in
 * order (40). Null for the looser classes, which on words nobody sees would only add noise.
 */
private fun hintScore(matchClass: MatchClass): Double? = when (matchClass) {
    MatchClass.LabelPrefix -> 55.0
    MatchClass.WordPrefix -> 50.0
    else -> null
}

/**
 * The most frecency can add. It may lift a match one class (a used "Google Maps" over an unused
 * "Maps Go" for "ma"), but a subsequence (40 + 25) or typo can never pass a label prefix (100)
 * or even an alias prefix (95) on use alone.
 */
private const val FRECENCY_MAX_BOOST = 25.0

/** The frecency at which an item gets half of [FRECENCY_MAX_BOOST]: about five launches this week. */
private const val FRECENCY_HALF_SATURATION = 5.0

/**
 * The lift for the item picked last time this exact query was typed. It is above the widest gap
 * between classes plus frecency (100 + 25 - 20), so a remembered pick comes first.
 */
private const val PICK_MAX_BOOST = 110.0

/** How much a pick for a related query counts, at most, against one for the exact query. */
private const val RELATED_QUERY_WEIGHT = 0.6

/** A remembered query this short is a prefix of nearly every query, so it lends its picks to none but itself. */
private const val MIN_RELATED_QUERY_LENGTH = 2

/** How much of a pick's strength comes from being the latest pick, against its share of all picks. */
private const val LATEST_PICK_WEIGHT = 0.5

/** [nameStartsWithQuery]: every word starts the label or one of its words. */
private class WordsMatch(val score: Double, val highlights: List<IntRange>, val nameStartsWithQuery: Boolean)

private class RankedCandidate<T>(
    val candidate: SearchCandidate<T>,
    val highlights: List<IntRange>,
    val score: Double,
    val inputIndex: Int,
) {
    /** [score], or for a candidate that yields, no more than just under the names it gives way to. */
    var rankScore: Double = score
}

private val rankedOrder: Comparator<RankedCandidate<*>> =
    compareByDescending<RankedCandidate<*>> { entry -> entry.rankScore }
        .thenByDescending { entry -> entry.score }
        .thenBy { entry -> entry.candidate.kindOrder }
        .thenBy { entry -> entry.candidate.foldedLabel.text }
        .thenBy { entry -> entry.candidate.label }
        .thenBy { entry -> entry.inputIndex }

/**
 * Matches every query word against the label or an alias, each word on its own. The candidate is
 * as good as its worst word. A label that starts with the whole phrase is a label prefix outright,
 * so "google ma" ranks "Google Maps" above "Maps Google".
 */
private fun SearchCandidate<*>.matchWords(words: List<String>, phrase: String): WordsMatch? {
    val label = foldedLabel
    if (words.size > 1 && label.text.startsWith(phrase)) {
        return WordsMatch(matchScore(MatchClass.LabelPrefix), listOf(label.sourceRange(0, phrase.length)), nameStartsWithQuery = true)
    }

    var worstScore = Double.MAX_VALUE
    var nameStartsWithQuery = true
    val foldedHighlights = ArrayList<Int>()
    for (word in words) {
        val labelMatch = label.match(word, scattered = !yieldsToNames)
        var bestScore = labelMatch?.let { match -> matchScore(match.matchClass) } ?: Double.NEGATIVE_INFINITY
        var nameStartsWithWord = labelMatch != null && labelMatch.matchClass <= MatchClass.WordPrefix
        if (labelMatch?.matchClass != MatchClass.LabelPrefix) {
            for (name in foldedOtherNames) {
                val nameMatch = name.match(word, scattered = !yieldsToNames) ?: continue
                if (nameMatch.matchClass <= MatchClass.WordPrefix) nameStartsWithWord = true
                bestScore = maxOf(bestScore, matchScore(nameMatch.matchClass) - ALIAS_PENALTY)
            }
            for (alias in foldedAliases) {
                val aliasMatch = alias.match(word) ?: continue
                val aliasScore = if (aliasesAreHints) hintScore(aliasMatch.matchClass) ?: continue else matchScore(aliasMatch.matchClass) - ALIAS_PENALTY
                bestScore = maxOf(bestScore, aliasScore)
            }
            for (tag in foldedTags) {
                val tagMatch = tag.match(word) ?: continue
                bestScore = maxOf(bestScore, matchScore(tagMatch.matchClass) - ALIAS_PENALTY)
            }
        }
        if (!nameStartsWithWord) nameStartsWithQuery = false
        if (bestScore == Double.NEGATIVE_INFINITY) return null
        // The label is highlighted wherever it matched, even when an alias matched better, so a tagged row still shows why it is there.
        labelMatch?.foldedRanges?.forEach(foldedHighlights::add)
        worstScore = minOf(worstScore, bestScore)
    }
    return WordsMatch(worstScore, label.highlightsFor(foldedHighlights), nameStartsWithQuery)
}

/** Maps folded ranges (start, end pairs) back to the label as given, sorted, with touching ranges merged. */
private fun FoldedText.highlightsFor(foldedRanges: List<Int>): List<IntRange> {
    if (foldedRanges.isEmpty()) return emptyList()
    val sourceRanges = (foldedRanges.indices step 2)
        .map { index -> sourceRange(foldedRanges[index], foldedRanges[index + 1]) }
        .sortedBy { range -> range.first }

    val merged = ArrayList<IntRange>(sourceRanges.size)
    for (range in sourceRanges) {
        val previous = merged.lastOrNull()
        if (previous != null && range.first <= previous.last + 1) {
            merged[merged.size - 1] = previous.first..maxOf(previous.last, range.last)
        } else {
            merged.add(range)
        }
    }
    return merged
}

/** Frecency turned into a lift that grows with use but never passes [FRECENCY_MAX_BOOST]. */
private fun UsageHistory.frecencyBoost(id: String, nowMs: Long): Double {
    val frecency = items[id]?.frecencyAt(nowMs) ?: return 0.0
    return FRECENCY_MAX_BOOST * frecency / (frecency + FRECENCY_HALF_SATURATION)
}

/**
 * The lift each remembered pick gives for [query], by item id. A pick for this exact query counts
 * fully; one for a query that extends it or that it extends ("wh" and "wha") counts less, and less
 * again the more the two differ in length. Within a query, an item's strength blends its share of
 * the picks with whether it was the latest, so a new choice can overtake an old habit.
 */
private fun UsageHistory.pickBoosts(query: String): Map<String, Double> {
    val typed = queryKey(query)
    if (typed.isEmpty() || queryPicks.isEmpty()) return emptyMap()

    val boosts = HashMap<String, Double>()
    for ((remembered, picks) in queryPicks) {
        val relation = queryRelation(typed, remembered)
        if (relation == 0.0) continue
        val totalPicks = picks.values.sum().toDouble()
        if (totalPicks <= 0.0) continue
        val latestId = lastPicks[remembered]?.id
        for ((id, count) in picks) {
            val share = count / totalPicks
            val strength = when (latestId) {
                null -> share
                id -> (1 - LATEST_PICK_WEIGHT) * share + LATEST_PICK_WEIGHT
                else -> (1 - LATEST_PICK_WEIGHT) * share
            }
            val boost = PICK_MAX_BOOST * relation * strength
            if (boost > (boosts[id] ?: 0.0)) boosts[id] = boost
        }
    }
    return boosts
}

private fun queryRelation(typed: String, remembered: String): Double {
    if (typed == remembered) return 1.0
    val shorter = minOf(typed.length, remembered.length)
    val longer = maxOf(typed.length, remembered.length)
    // Typing less than a remembered query is always related, even at the first letter. Typing more
    // than a very short remembered one is not, or its picks would spread to everything after it.
    val typedLess = remembered.startsWith(typed)
    val typedMore = typed.startsWith(remembered) && remembered.length >= MIN_RELATED_QUERY_LENGTH
    if (!typedLess && !typedMore) return 0.0
    return RELATED_QUERY_WEIGHT * shorter / longer
}
