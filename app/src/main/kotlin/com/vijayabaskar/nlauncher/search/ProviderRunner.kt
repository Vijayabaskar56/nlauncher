package com.vijayabaskar.nlauncher.search

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/** One query and the providers that may answer it: those switched on and with their access. */
data class ProviderRequest<T>(val query: String, val providers: List<SearchProvider<T>>)

/**
 * What the providers found for the latest request, by provider, sent again each time one answers,
 * so a fast provider's section shows without waiting for a slow one.
 *
 * A new request cancels every search still running for the previous one. Until a provider answers
 * the new query, its answer to the previous one stays, so a section does not blink out and back on
 * every keystroke; a provider that fails, times out or is no longer asked loses its section. A
 * blank query clears everything.
 */
fun <T> providerAnswers(requests: Flow<ProviderRequest<T>>): Flow<Map<SearchProviderId, ProviderOutput<T>>> = channelFlow {
    var shown: Map<SearchProviderId, ProviderOutput<T>> = emptyMap()
    val lock = Mutex()
    // collectLatest cancels the previous request's block and waits for it before the next starts.
    requests.collectLatest { request ->
        if (request.query.isBlank()) {
            lock.withLock {
                shown = emptyMap()
                send(shown)
            }
            return@collectLatest
        }
        val asked = request.providers.mapTo(HashSet()) { provider -> provider.id }
        lock.withLock {
            shown = shown.filterKeys { id -> id in asked }
            send(shown)
        }
        coroutineScope {
            request.providers.forEach { provider ->
                launch {
                    delay(provider.debounceMs)
                    val output = withTimeoutOrNull(provider.timeoutMs) { searchOrNull(provider, request.query) }
                    lock.withLock {
                        shown = if (output == null) shown - provider.id else shown + (provider.id to output)
                        send(shown)
                    }
                }
            }
        }
    }
}

/** The provider's answer, or null when it threw: one broken provider never takes the list down. */
private suspend fun <T> searchOrNull(provider: SearchProvider<T>, query: String): ProviderOutput<T>? = try {
    provider.search(query)
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: Exception) {
    null
}
