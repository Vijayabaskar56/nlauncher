package com.vijayabaskar.nlauncher.ui.tags

import com.vijayabaskar.nlauncher.search.ProviderState
import com.vijayabaskar.nlauncher.search.ResultKey
import com.vijayabaskar.nlauncher.search.SearchProviderId
import com.vijayabaskar.nlauncher.search.markedKindSearchable
import com.vijayabaskar.nlauncher.search.providerOf
import com.vijayabaskar.nlauncher.ui.ProviderResult
import kotlinx.coroutines.CancellationException

/**
 * A provider that reads the items the user marked by their keys, so a tagged or starred contact
 * shows its current name and number rather than anything stored. Called only while the provider
 * is ready, off the main thread, when the marks or the provider's state change.
 */
internal interface MarkedItemLookup {
    /** The rows for [keys], all of this provider's kind, that still exist. A key left out is gone or unreadable. */
    suspend fun lookUp(keys: List<ResultKey>): List<ProviderResult>
}

/**
 * Every key in [serializedKeys] whose provider is ready and found it, mapped to its live row. A
 * provider that throws costs only its own rows.
 */
internal suspend fun lookUpMarked(
    serializedKeys: Collection<String>,
    states: Map<SearchProviderId, ProviderState>,
    lookups: Map<SearchProviderId, MarkedItemLookup>,
): Map<String, ProviderResult> {
    val byProvider = serializedKeys
        .mapNotNull(ResultKey::parse)
        .filter { key -> markedKindSearchable(key.kind, states) }
        .groupBy { key -> providerOf(key.kind) }
    val found = HashMap<String, ProviderResult>()
    for ((provider, keys) in byProvider) {
        val lookup = provider?.let(lookups::get) ?: continue
        val rows = try {
            lookup.lookUp(keys)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            emptyList()
        }
        rows.forEach { row -> found[row.key.serialized] = row }
    }
    return found
}
