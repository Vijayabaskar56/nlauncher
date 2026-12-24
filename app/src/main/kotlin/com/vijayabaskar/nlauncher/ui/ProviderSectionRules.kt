package com.vijayabaskar.nlauncher.ui

import com.vijayabaskar.nlauncher.files.isPicture
import com.vijayabaskar.nlauncher.search.ProviderOutput
import com.vijayabaskar.nlauncher.search.ProviderState
import com.vijayabaskar.nlauncher.search.RequiredAccess
import com.vijayabaskar.nlauncher.search.ResultCaps
import com.vijayabaskar.nlauncher.search.SearchParts
import com.vijayabaskar.nlauncher.search.SearchProviderId
import com.vijayabaskar.nlauncher.search.UsageHistory
import com.vijayabaskar.nlauncher.search.extendsQuery
import com.vijayabaskar.nlauncher.search.search

/** The section [result], found by [id], goes in: its provider's, but pictures have one apart from other files. */
private fun sectionKindOf(id: SearchProviderId, result: LauncherResult): ResultSectionKind =
    if (result is FileResult && result.file.kind.isPicture) ResultSectionKind.Photos else sectionKindFor(id)

private fun ResultCaps.of(kind: ResultSectionKind): Int = when (kind) {
    ResultSectionKind.Contacts -> contacts
    ResultSectionKind.Events -> events
    ResultSectionKind.Photos -> photos
    ResultSectionKind.Files -> files
    ResultSectionKind.Notes -> notes
    else -> Int.MAX_VALUE
}

/** The section a provider's results go in. Currency rates feed a conversion, which is an answer. */
internal fun sectionKindFor(id: SearchProviderId): ResultSectionKind = when (id) {
    SearchProviderId.Contacts -> ResultSectionKind.Contacts
    SearchProviderId.Calendar -> ResultSectionKind.Events
    SearchProviderId.Files -> ResultSectionKind.Files
    SearchProviderId.QuickActions -> ResultSectionKind.QuickActions
    SearchProviderId.Wikipedia -> ResultSectionKind.Articles
    SearchProviderId.Websites -> ResultSectionKind.Websites
    SearchProviderId.Currency -> ResultSectionKind.Answer
    SearchProviderId.Notes -> ResultSectionKind.Notes
}

/**
 * The sections the providers add for [query], in list order. Providers waiting for access share
 * one row that asks for all of it, in the section of the first one, and only while
 * [showAccessRow]; one that is ready gets what it found, ranked with the usage history when it
 * handed back candidates. Results the user hid ([hiddenKeys], as `ResultKey.serialized`) are left
 * out. A blank query gets none.
 *
 * [answeredFor] is the query each answer was found for, when known. Candidates are matched against
 * [query] whatever they were found for. A ranked answer to another query is not: an online one
 * shows only while [query] extends the query it was fetched for, and any held-over ranked answer
 * is marked [ResultSection.heldOver], so it never takes Enter.
 *
 * [caps] holds the rows a section shows back to its cap even while the answer in hand was found
 * for a wider one. A section's total counts every match its provider named, less the hidden rows.
 * Rows show the name the user gave them ([names], by `ResultKey.serialized`).
 * Each provider is read apart in [searchParts], so one whose rows break leaves the others.
 */
internal fun providerSections(
    query: String,
    states: Map<SearchProviderId, ProviderState>,
    answers: Map<SearchProviderId, ProviderOutput<LauncherResult>>,
    usage: UsageHistory,
    hiddenKeys: Set<String>,
    nowMs: Long,
    showAccessRow: Boolean = true,
    answeredFor: Map<SearchProviderId, String>? = null,
    caps: ResultCaps = ResultCaps.Mixed,
    searchParts: SearchParts = SearchParts.Loud,
    names: Map<String, String> = emptyMap(),
): List<ResultSection> {
    if (query.isBlank()) return emptyList()
    val byKind = LinkedHashMap<ResultSectionKind, MutableList<LauncherResult>>()
    val totals = HashMap<ResultSectionKind, Int>()
    val heldOverKinds = HashSet<ResultSectionKind>()
    val missingAccess = LinkedHashSet<RequiredAccess>()
    var accessRowKind: ResultSectionKind? = null
    for ((id, state) in states) {
        if (state is ProviderState.NeedsAccess) {
            missingAccess += state.access
            if (accessRowKind == null) accessRowKind = sectionKindFor(id)
        }
        val output = answers[id]
        if (state != ProviderState.Ready || output == null) continue
        val answered = answeredFor?.get(id)
        val heldOver = output !is ProviderOutput.Candidates && answered != null && answered.trim() != query.trim()
        if (heldOver && id.online && !extendsQuery(query, answered.orEmpty())) continue
        searchParts.run(id.name, {}) {
            for (part in output.parts(query, usage, nowMs)) {
                val kind = sectionKindOf(id, part.items.firstOrNull() ?: continue)
                if (heldOver) heldOverKinds += kind
                val shown = part.items.filterNot { row -> row.resultKey?.serialized in hiddenKeys }
                if (shown.isEmpty()) continue
                byKind.getOrPut(kind) { ArrayList() }.addAll(shown.take(caps.of(kind)).map { row -> row.named(names) })
                totals.merge(kind, part.total - (part.items.size - shown.size), Int::plus)
            }
        }
    }
    val rowKind = accessRowKind
    if (showAccessRow && rowKind != null) byKind.getOrPut(rowKind) { ArrayList() }.add(AccessResult(missingAccess.toList()))
    return byKind.entries
        .sortedBy { (kind, _) -> kind.ordinal }
        .map { (kind, rows) ->
            ResultSection(kind, rows, heldOver = kind in heldOverKinds, total = totals[kind] ?: rows.size)
                .keeping(rows.distinctBy(LauncherResult::id))
        }
}

/** What the provider found, as the lists that each fill one section. */
private fun ProviderOutput<LauncherResult>.parts(query: String, usage: UsageHistory, nowMs: Long): List<ProviderOutput.Ranked<LauncherResult>> = when (this) {
    is ProviderOutput.Ranked -> listOf(this)
    is ProviderOutput.Split -> parts
    is ProviderOutput.Candidates -> listOf(
        ProviderOutput.Ranked(
            search(candidates, query, usage, nowMs).map { match ->
                (match.item as? ProviderResult)?.highlighted(match.labelHighlights) ?: match.item
            },
        ),
    )
}

/**
 * Whether [sections] hold an app whose name starts with [query], ignoring case: then the user is
 * after that app, and Search leaves out the row asking for access to contacts, events and files.
 */
internal fun hasStrongAppMatch(sections: List<ResultSection>, query: String): Boolean {
    val typed = query.trim()
    if (typed.isEmpty()) return false
    return sections.any { section ->
        section.results.any { result -> result is AppResult && result.title.startsWith(typed, ignoreCase = true) }
    }
}

/**
 * [base], the apps, shortcuts, settings and commands, with [extra] from the providers slotted in by
 * section order. A calculator answer in [base] keeps its place over a provider's; while [base] is
 * still the browse view of a blank field, providers add nothing.
 */
internal fun mergeProviderSections(base: List<ResultSection>, extra: List<ResultSection>): List<ResultSection> {
    if (extra.isEmpty()) return base
    if (base.any { section -> section.kind in BrowseKinds }) return base
    val baseKinds = base.mapTo(HashSet()) { section -> section.kind }
    // A tagged contact or file is found among the matches by its tag; its provider's row would repeat it.
    val baseIds = base.flatMapTo(HashSet()) { section -> section.results.map(LauncherResult::id) }
    val added = extra
        .filterNot { section -> section.kind == ResultSectionKind.Answer && ResultSectionKind.Answer in baseKinds }
        .map { section -> section.keeping(section.results.filterNot { row -> row.id in baseIds }) }
        .filter { section -> section.results.isNotEmpty() }
    // Stable, so two sections of one kind keep base first.
    return (base + added).sortedBy { section -> section.kind.ordinal }
}
