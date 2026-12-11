package com.vijayabaskar.nlauncher.search

import kotlinx.serialization.Serializable

/**
 * What the user has opened from the launcher, stored as one document. Every field has a default,
 * so a file written by an older build still loads.
 */
@Serializable
data class UsageHistory(
    /** Keyed by the id of the app, shortcut or setting. */
    val items: Map<String, ItemUsage> = emptyMap(),
    /** What was opened after typing a query: the query, trimmed and lowercased, then item id, then times. */
    val queryPicks: Map<String, Map<String, Int>> = emptyMap(),
)

@Serializable
data class ItemUsage(
    val launches: Int = 0,
    val lastLaunchedAtMs: Long = 0,
)

/** The history after the user opened [id], having typed [query]. A blank query records no pick. */
fun UsageHistory.recordingLaunch(id: String, query: String, nowMs: Long): UsageHistory {
    val previous = items[id] ?: ItemUsage()
    val updatedItems = items + (id to ItemUsage(launches = previous.launches + 1, lastLaunchedAtMs = nowMs))

    val typed = query.trim().lowercase()
    if (typed.isEmpty()) return copy(items = updatedItems)

    val picks = queryPicks[typed].orEmpty()
    val updatedPicks = picks + (id to (picks[id] ?: 0) + 1)
    return copy(items = updatedItems, queryPicks = queryPicks + (typed to updatedPicks))
}

/** Ids of the items the user opens most, best first, at most [limit] of them. */
fun UsageHistory.mostUsed(nowMs: Long, limit: Int): List<String> =
    items.entries
        .sortedWith(compareByDescending<Map.Entry<String, ItemUsage>> { (_, usage) -> usage.launches }
            .thenByDescending { (_, usage) -> usage.lastLaunchedAtMs })
        .take(limit)
        .map { (id, _) -> id }
