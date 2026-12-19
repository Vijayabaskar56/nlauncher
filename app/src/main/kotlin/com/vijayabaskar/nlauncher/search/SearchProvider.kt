package com.vijayabaskar.nlauncher.search

import kotlinx.serialization.Serializable

/**
 * Access a provider needs from the user before it can read anything. The Android permissions
 * behind each live in `system/Permissions.kt`, so this file stays plain Kotlin.
 */
enum class RequiredAccess { Contacts, Calendar, Media, Location }

/**
 * Every source of results besides apps, shortcuts and settings. Its name is stored in settings, so
 * an entry is never renamed. [defaultEnabled] is what the user gets before they touch its switch;
 * an [online] provider also waits for the online-results switch, which is off until turned on.
 */
@Serializable
enum class SearchProviderId(
    val defaultEnabled: Boolean,
    val online: Boolean,
    val access: RequiredAccess? = null,
) {
    Contacts(defaultEnabled = true, online = false, access = RequiredAccess.Contacts),
    Calendar(defaultEnabled = true, online = false, access = RequiredAccess.Calendar),
    Files(defaultEnabled = true, online = false, access = RequiredAccess.Media),
    QuickActions(defaultEnabled = true, online = false),
    Wikipedia(defaultEnabled = true, online = true),
    Websites(defaultEnabled = true, online = true),
    Currency(defaultEnabled = true, online = true),
    Places(defaultEnabled = true, online = true, access = RequiredAccess.Location),
}

/** What a provider found for one query. */
sealed interface ProviderOutput<out T> {
    /** Matched and ranked by [search] with the usage history, like apps; best for local items with a name. */
    data class Candidates<T>(val candidates: List<SearchCandidate<T>>) : ProviderOutput<T>

    /** Shown in the order given, best first; for a source that ranks for itself, such as an online one. */
    data class Ranked<T>(val items: List<T>) : ProviderOutput<T>

    companion object {
        fun <T> empty(): ProviderOutput<T> = Ranked(emptyList())
    }
}

/**
 * One source of search results. [search] runs off the main thread and is cancelled when the
 * query changes, so it must stop at the next suspension point and hold no lock across one. A
 * blocking read (a content resolver, a socket) belongs in `withContext(Dispatchers.IO)`.
 * Register a provider in `ui/SearchProviders.kt`; [providerAnswers] runs every registered one.
 * It is only called with a non-blank query, while the provider is switched on and has its access.
 * A throw counts as no results for that query; it never takes the rest of the list down.
 */
interface SearchProvider<out T> {
    val id: SearchProviderId

    /**
     * How long typing must pause before [search] runs. Local providers answer at once; an online
     * one waits so a word typed quickly costs one request, not one per letter.
     */
    val debounceMs: Long get() = if (id.online) ONLINE_DEBOUNCE_MS else 0L

    /** The longest [search] may take before its section is left out for this query. */
    val timeoutMs: Long get() = if (id.online) ONLINE_TIMEOUT_MS else LOCAL_TIMEOUT_MS

    suspend fun search(query: String): ProviderOutput<T>

    companion object {
        const val ONLINE_DEBOUNCE_MS = 300L
        const val ONLINE_TIMEOUT_MS = 4_000L
        const val LOCAL_TIMEOUT_MS = 1_500L
    }
}

/** Whether a provider runs for a query, and if not, what stands in its way. */
sealed interface ProviderState {
    data object Ready : ProviderState

    /** The user switched it off. */
    data object Off : ProviderState

    /** It is online and the online-results switch is off. */
    data object NeedsOnline : ProviderState

    /** It is switched on but the user has not granted [access]. Search shows a row that asks. */
    data class NeedsAccess(val access: RequiredAccess) : ProviderState
}

/** Where [id] stands, given the user's switches and the access granted so far. */
fun providerState(
    id: SearchProviderId,
    enabled: Boolean,
    onlineResults: Boolean,
    granted: Set<RequiredAccess>,
): ProviderState {
    val access = id.access
    return when {
        !enabled -> ProviderState.Off
        id.online && !onlineResults -> ProviderState.NeedsOnline
        access != null && access !in granted -> ProviderState.NeedsAccess(access)
        else -> ProviderState.Ready
    }
}
