package com.vijayabaskar.nlauncher.search

import kotlinx.serialization.Serializable
import kotlin.math.pow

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
    /** The latest pick for each query in [queryPicks], by the same key. Older files have none. */
    val lastPicks: Map<String, LastPick> = emptyMap(),
)

@Serializable
data class ItemUsage(
    val launches: Int = 0,
    val lastLaunchedAtMs: Long = 0,
    /**
     * Launches with each one fading by half every [FRECENCY_HALF_LIFE_MS], as of [lastLaunchedAtMs].
     * Zero in files from before it existed; [frecencyAt] then estimates it from [launches].
     */
    val frecency: Double = 0.0,
)

@Serializable
data class LastPick(val id: String, val atMs: Long)

/** A launch counts half as much after a week, so this week's habits outrank last month's. */
internal const val FRECENCY_HALF_LIFE_MS = 7 * 24 * 60 * 60 * 1000L

/** Longer queries are pasted text, not something the user will type again. */
internal const val MAX_REMEMBERED_QUERY_LENGTH = 64

/** Remembered queries beyond this drop the one picked longest ago. */
internal const val MAX_REMEMBERED_QUERIES = 300

/** Items remembered for one query beyond this drop the least picked. */
internal const val MAX_PICKS_PER_QUERY = 5

/** Items beyond this drop the least used. Well above a phone's apps, shortcuts and settings together. */
internal const val MAX_REMEMBERED_ITEMS = 1_000

/** An entry from an older file counts its launches as fresh, up to this many, so it is not zeroed but cannot dominate. */
private const val LEGACY_FRECENCY_CAP = 10.0

/** How a query is keyed in [UsageHistory.queryPicks]. */
internal fun queryKey(query: String): String = query.trim().lowercase()

/** This item's frecency at [nowMs]. A clock that went backwards counts as no time passing. */
internal fun ItemUsage.frecencyAt(nowMs: Long): Double {
    val stored = if (frecency > 0.0) frecency else minOf(launches.toDouble(), LEGACY_FRECENCY_CAP)
    val ageMs = (nowMs - lastLaunchedAtMs).coerceAtLeast(0)
    return stored * 0.5.pow(ageMs.toDouble() / FRECENCY_HALF_LIFE_MS)
}

/**
 * The history after the user opened [id], having typed [query]. A blank or absurdly long query
 * records no pick. Every part stays bounded, so the file cannot grow for ever.
 */
fun UsageHistory.recordingLaunch(id: String, query: String, nowMs: Long): UsageHistory {
    val previous = items[id] ?: ItemUsage()
    val launched = ItemUsage(
        launches = previous.launches + 1,
        lastLaunchedAtMs = nowMs,
        frecency = previous.frecencyAt(nowMs) + 1.0,
    )
    val updatedItems = (items + (id to launched)).withoutLeastUsed(keeping = id, nowMs = nowMs)

    val typed = queryKey(query)
    if (typed.isEmpty() || typed.length > MAX_REMEMBERED_QUERY_LENGTH) return copy(items = updatedItems)

    val picks = queryPicks[typed].orEmpty()
    val updatedPicks = (picks + (id to (picks[id] ?: 0) + 1)).withoutLeastPicked(keeping = id)
    return copy(items = updatedItems, queryPicks = queryPicks + (typed to updatedPicks), lastPicks = lastPicks + (typed to LastPick(id, nowMs)))
        .withoutStalestQueries(keeping = typed)
}

/** Ids of the items the user opens most, by frecency at [nowMs], best first, at most [limit] of them. */
fun UsageHistory.mostUsed(nowMs: Long, limit: Int): List<String> =
    items.entries
        .sortedWith(
            compareByDescending<Map.Entry<String, ItemUsage>> { (_, usage) -> usage.frecencyAt(nowMs) }
                .thenByDescending { (_, usage) -> usage.lastLaunchedAtMs }
                .thenBy { (id, _) -> id },
        )
        .take(limit)
        .map { (id, _) -> id }

/**
 * Ids of the items opened most recently, newest first, at most [limit] of them. Items that were
 * never launched (older entries can carry a zero time) are left out. Equal times fall back to
 * frecency at [nowMs], then id, so the order is stable.
 */
fun UsageHistory.recent(nowMs: Long, limit: Int): List<String> =
    items.entries
        .filter { (_, usage) -> usage.lastLaunchedAtMs > 0L }
        .sortedWith(
            compareByDescending<Map.Entry<String, ItemUsage>> { (_, usage) -> usage.lastLaunchedAtMs }
                .thenByDescending { (_, usage) -> usage.frecencyAt(nowMs) }
                .thenBy { (id, _) -> id },
        )
        .take(limit.coerceAtLeast(0))
        .map { (id, _) -> id }

/** The history with everything about items outside [ids] dropped, such as apps that were uninstalled. */
fun UsageHistory.retaining(ids: Set<String>): UsageHistory {
    val keptPicks = queryPicks
        .mapValues { (_, picks) -> picks.filterKeys { id -> id in ids } }
        .filterValues { picks -> picks.isNotEmpty() }
    return UsageHistory(
        items = items.filterKeys { id -> id in ids },
        queryPicks = keptPicks,
        lastPicks = lastPicks.filter { (query, pick) -> query in keptPicks && pick.id in ids },
    )
}

private fun Map<String, ItemUsage>.withoutLeastUsed(keeping: String, nowMs: Long): Map<String, ItemUsage> {
    if (size <= MAX_REMEMBERED_ITEMS) return this
    val dropped = entries
        .filter { (id, _) -> id != keeping }
        .sortedWith(
            compareBy<Map.Entry<String, ItemUsage>> { (_, usage) -> usage.frecencyAt(nowMs) }
                .thenBy { (_, usage) -> usage.lastLaunchedAtMs }
                .thenBy { (id, _) -> id },
        )
        .take(size - MAX_REMEMBERED_ITEMS)
        .map { (id, _) -> id }
        .toSet()
    return filterKeys { id -> id !in dropped }
}

private fun Map<String, Int>.withoutLeastPicked(keeping: String): Map<String, Int> {
    if (size <= MAX_PICKS_PER_QUERY) return this
    val dropped = entries
        .filter { (id, _) -> id != keeping }
        .sortedWith(compareBy<Map.Entry<String, Int>> { (_, count) -> count }.thenBy { (id, _) -> id })
        .take(size - MAX_PICKS_PER_QUERY)
        .map { (id, _) -> id }
        .toSet()
    return filterKeys { id -> id !in dropped }
}

/** Drops the queries picked longest ago. Queries from older files have no pick time, so they go first. */
private fun UsageHistory.withoutStalestQueries(keeping: String): UsageHistory {
    if (queryPicks.size <= MAX_REMEMBERED_QUERIES) return this
    val dropped = queryPicks.keys
        .filter { query -> query != keeping }
        .sortedWith(compareBy<String> { query -> lastPicks[query]?.atMs ?: Long.MIN_VALUE }.thenBy { query -> query })
        .take(queryPicks.size - MAX_REMEMBERED_QUERIES)
        .toSet()
    return copy(
        queryPicks = queryPicks.filterKeys { query -> query !in dropped },
        lastPicks = lastPicks.filterKeys { query -> query !in dropped },
    )
}
