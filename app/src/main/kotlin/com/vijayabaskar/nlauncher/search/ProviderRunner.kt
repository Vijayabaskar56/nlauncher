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
data class ProviderRequest<T>(
    val query: String,
    val providers: List<SearchProvider<T>>,
    val caps: ResultCaps = ResultCaps.Mixed,
    /** What else the answers depend on, such as which files may be read: a change asks the same query again. */
    val readable: Any? = null,
)

/** What each provider found ([outputs]) and the query each of those answers ([answeredFor]). */
data class ProviderAnswers<T>(
    val outputs: Map<SearchProviderId, ProviderOutput<T>> = emptyMap(),
    val answeredFor: Map<SearchProviderId, String> = emptyMap(),
)

/**
 * What the providers found for the latest request, by provider, sent again each time one answers,
 * so a fast provider's section shows without waiting for a slow one.
 *
 * A new request cancels every search still running for the previous one. Until a local provider
 * answers the new query, its answer to the previous one stays, so a section does not blink out and
 * back on every keystroke. An online provider's answer stays only while the new query extends the
 * one it was fetched for ([extendsQuery]): it is not re-matched, so after the query diverges it
 * would show rows that answer something else. A provider that fails, times out or is no longer
 * asked loses its section. A blank query clears everything.
 */
fun <T> providerAnswers(requests: Flow<ProviderRequest<T>>): Flow<ProviderAnswers<T>> = channelFlow {
    var shown: Map<SearchProviderId, ProviderOutput<T>> = emptyMap()
    var answeredFor: Map<SearchProviderId, String> = emptyMap()
    val lock = Mutex()
    // collectLatest cancels the previous request's block and waits for it before the next starts.
    requests.collectLatest { request ->
        if (request.query.isBlank()) {
            lock.withLock {
                shown = emptyMap()
                answeredFor = emptyMap()
                send(ProviderAnswers(shown, answeredFor))
            }
            return@collectLatest
        }
        val asked = request.providers.mapTo(HashSet()) { provider -> provider.id }
        lock.withLock {
            shown = shown.filterKeys { id ->
                id in asked && (!id.online || extendsQuery(request.query, answeredFor[id].orEmpty()))
            }
            answeredFor = answeredFor.filterKeys(shown::containsKey)
            send(ProviderAnswers(shown, answeredFor))
        }
        coroutineScope {
            request.providers.forEach { provider ->
                launch {
                    delay(provider.debounceMs)
                    val output = withTimeoutOrNull(provider.timeoutMs) { searchOrNull(provider, request) }
                    lock.withLock {
                        shown = if (output == null) shown - provider.id else shown + (provider.id to output)
                        answeredFor = if (output == null) answeredFor - provider.id else answeredFor + (provider.id to request.query)
                        send(ProviderAnswers(shown, answeredFor))
                    }
                }
            }
        }
    }
}

/**
 * Whether [query] is [answered] typed further, so an answer fetched for [answered] still fits it,
 * ignoring case and the spaces around it. A query cut back or changed does not extend it.
 */
fun extendsQuery(query: String, answered: String): Boolean {
    val typed = query.trim()
    val before = answered.trim()
    return before.isNotEmpty() && typed.startsWith(before, ignoreCase = true)
}

/** The provider's answer, or null when it threw: one broken provider never takes the list down. */
private suspend fun <T> searchOrNull(provider: SearchProvider<T>, request: ProviderRequest<T>): ProviderOutput<T>? = try {
    provider.search(request.query, request.caps)
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: Exception) {
    null
} catch (_: StackOverflowError) {
    null
}
