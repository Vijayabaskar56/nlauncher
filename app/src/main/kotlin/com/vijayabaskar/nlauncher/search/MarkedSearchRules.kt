package com.vijayabaskar.nlauncher.search

// How tagged contacts, events and files take part in typed search. Their rows come from their
// provider, so they follow its switch and access, and an app the query names keeps the Enter slot.

/** The provider that finds results of [kind]; null for the kinds the launcher lists itself. */
fun providerOf(kind: ResultKind): SearchProviderId? = when (kind) {
    ResultKind.Contact -> SearchProviderId.Contacts
    ResultKind.Event -> SearchProviderId.Calendar
    ResultKind.File -> SearchProviderId.Files
    ResultKind.Article -> SearchProviderId.Wikipedia
    ResultKind.Website -> SearchProviderId.Websites
    ResultKind.Place -> SearchProviderId.Places
    ResultKind.App, ResultKind.Shortcut, ResultKind.Setting, ResultKind.QuickAction -> null
}

/**
 * Whether a marked result of [kind] may be found by typing: only while its provider is ready. One
 * switched off, waiting for access or not run by this build finds nothing, its marked items included.
 */
fun markedKindSearchable(kind: ResultKind, states: Map<SearchProviderId, ProviderState>): Boolean =
    providerOf(kind)?.let { provider -> states[provider] == ProviderState.Ready } == true

/**
 * [matches] with every saved item that ranked above the first app whose name the query matched
 * moved to just below that app, in the order they had. The top row takes Enter, and a pick or
 * frecency lift on a tagged contact must never take it from an app the user is typing the name of.
 * An app found only by its tag has no name highlights and moves nothing.
 */
fun <T> savedBelowFirstNamedApp(
    matches: List<SearchMatch<T>>,
    isApp: (T) -> Boolean,
    isSaved: (T) -> Boolean,
): List<SearchMatch<T>> {
    val firstNamedApp = matches.indexOfFirst { match -> isApp(match.item) && match.labelHighlights.isNotEmpty() }
    if (firstNamedApp <= 0) return matches
    val above = matches.subList(0, firstNamedApp)
    if (above.none { match -> isSaved(match.item) }) return matches
    val (savedAbove, keptAbove) = above.partition { match -> isSaved(match.item) }
    return keptAbove + matches[firstNamedApp] + savedAbove + matches.subList(firstNamedApp + 1, matches.size)
}
