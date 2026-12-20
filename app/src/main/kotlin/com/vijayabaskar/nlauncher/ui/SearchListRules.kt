package com.vijayabaskar.nlauncher.ui

/** What the Search list draws: the browse view (favourites, recents, every app) or the matches. */
enum class SearchListMode { Browse, Matches }

/** The sections of a blank field's browse view. */
internal val BrowseKinds = setOf(
    ResultSectionKind.Favorites,
    ResultSectionKind.Recent,
    ResultSectionKind.Suggested,
    ResultSectionKind.Applications,
    ResultSectionKind.Hidden,
)

private fun List<ResultSection>.holdsBrowse(): Boolean = any { section -> section.kind in BrowseKinds }

/**
 * The view to draw for [sections]. The sections decide, not the query: the query changes on the
 * keystroke, and its sections arrive a moment later from a background thread. Going by the query
 * drew an empty browse view from match sections, or a no-results line from browse sections, for
 * a frame at every switch between typing and a blank field.
 */
fun searchListMode(query: String, sections: List<ResultSection>): SearchListMode = when {
    sections.holdsBrowse() -> SearchListMode.Browse
    sections.isNotEmpty() -> SearchListMode.Matches
    query.isBlank() -> SearchListMode.Browse
    else -> SearchListMode.Matches
}

/**
 * Whether [sections] were built for [query], so Enter may launch their top row. Between a
 * keystroke and its sections, Enter launches nothing rather than a row from the previous list.
 * When the query the sections were built for is known ([builtFor]), it must be this one: "ca"
 * typed over the list for "c" does not arm Enter either.
 */
fun sectionsAnswerQuery(query: String, sections: List<ResultSection>, builtFor: String? = null): Boolean {
    if (builtFor != null) return builtFor == query
    return (searchListMode(query, sections) == SearchListMode.Browse) == query.isBlank()
}

/** What the Search list shows and the query it was built for, emitted together so they never disagree. */
data class QuerySections(val query: String, val sections: List<ResultSection>)

/**
 * One line of the browse view, top down: the tag chips, a section's label, one of its rows, the row
 * of suggested app icons, or what the chosen tag holds.
 */
sealed interface BrowseEntry {
    /** Stable while the line stays in the list; a row's matches its entrance key, so the first-open stagger plays once. */
    val key: Any

    data class Label(val kind: ResultSectionKind, override val key: Any = "label:$kind") : BrowseEntry

    data class Row(val kind: ResultSectionKind, val result: LauncherResult, override val key: Any = "$kind-${result.id}") : BrowseEntry

    data class Suggested(val apps: List<AppResult>) : BrowseEntry {
        override val key: Any get() = "suggested"
    }

    /** Favourites and the pinned tags as chips, one scrolling line. */
    data object TagChips : BrowseEntry {
        override val key: Any get() = "tag-chips"
    }

    /** The chosen tag's name over its items, where the favourites were. */
    data class TagLabel(val tag: String) : BrowseEntry {
        override val key: Any get() = "label:tag:$tag"
    }

    /** The chosen tag holds nothing the list can show. */
    data class TagEmpty(val tag: String) : BrowseEntry {
        override val key: Any get() = "empty:tag:$tag"
    }

    data class TagRow(val result: LauncherResult, override val key: Any = "Tag-${result.id}") : BrowseEntry
}

/**
 * The browse view's lines, top down, in the order the sections come: each non-empty section's
 * label, then its rows. Suggestions are one row of app icons, drawn only when it holds an app.
 * While a tag is pinned ([tags]), its chips lead; a chosen tag ([shownTag], one of [tags]) shows
 * [tagged] in place of the favourites. Keys are made unique by [UniqueKeys].
 */
fun browseEntries(
    sections: List<ResultSection>,
    tags: List<String> = emptyList(),
    shownTag: String? = null,
    tagged: List<LauncherResult> = emptyList(),
): List<BrowseEntry> {
    val entries = ArrayList<BrowseEntry>()
    val keys = UniqueKeys()
    val chosenTag = shownTag?.takeIf { tag -> tag in tags }
    if (tags.isNotEmpty()) entries.add(BrowseEntry.TagChips)
    if (chosenTag != null) {
        entries.add(BrowseEntry.TagLabel(chosenTag))
        if (tagged.isEmpty()) entries.add(BrowseEntry.TagEmpty(chosenTag))
        for (result in tagged) entries.add(BrowseEntry.TagRow(result, keys.of("Tag-${result.id}")))
    }
    for (section in sections) {
        if (section.kind !in BrowseKinds) continue
        if (section.kind == ResultSectionKind.Favorites && chosenTag != null) continue
        if (section.kind == ResultSectionKind.Suggested) {
            val apps = section.results.filterIsInstance<AppResult>()
            if (apps.isEmpty()) continue
            entries.add(BrowseEntry.Label(section.kind, keys.of("label:${section.kind}")))
            entries.add(BrowseEntry.Suggested(apps))
            continue
        }
        if (section.results.isEmpty()) continue
        entries.add(BrowseEntry.Label(section.kind, keys.of("label:${section.kind}")))
        for (result in section.results) {
            entries.add(BrowseEntry.Row(section.kind, result, keys.of("${section.kind}-${result.id}")))
        }
    }
    return entries
}

/**
 * Hands out list keys: a key asked for again gets a count added, since a lazy list must never see
 * two equal keys (a result shown twice, or two sections of one kind).
 */
private class UniqueKeys {
    private val seen = HashMap<String, Int>()

    fun of(base: String): String {
        val repeat = seen.merge(base, 1, Int::plus) ?: 1
        return if (repeat == 1) base else "$base#$repeat"
    }
}

/** Where the Applications row at [rowIndex] sits in [entries], or -1 when there is none. */
fun applicationsEntryIndex(entries: List<BrowseEntry>, rowIndex: Int): Int {
    var seen = 0
    entries.forEachIndexed { index, entry ->
        if (entry is BrowseEntry.Row && entry.kind == ResultSectionKind.Applications) {
            if (seen == rowIndex) return index
            seen++
        }
    }
    return -1
}

/** One line of the typed list, bottom up: a row, the label above a section's rows, or a gap above an answer or the access row. */
sealed interface TypedEntry {
    /** Stable while the line stays in the list, so a re-rank moves rows instead of rebuilding them. */
    val key: Any

    data class Row(val result: LauncherResult, override val key: Any) : TypedEntry

    data class Label(val section: ResultSection, override val key: Any = "label:${section.kind}") : TypedEntry

    data class Gap(override val key: Any) : TypedEntry
}

/**
 * The typed list's lines from the field upward: each section's rows, best first, then its label.
 * An answer, and a section that only asks for access, have a gap above them instead of a label,
 * and only when something else shows: the access row speaks for several sources, so no one
 * section's label goes over it. Quick actions are drawn as pills by the field, not as rows. A
 * row's key is its result id, made unique by [UniqueKeys].
 */
fun typedEntries(sections: List<ResultSection>): List<TypedEntry> {
    val drawn = sections.filter { section ->
        section.results.isNotEmpty() && section.kind !in BrowseKinds && section.kind != ResultSectionKind.QuickActions
    }
    val keys = UniqueKeys()
    val entries = ArrayList<TypedEntry>()
    for (section in drawn) {
        // Answers read top down, like a card; every other section is best first from the field.
        val bottomUp = if (section.kind == ResultSectionKind.Answer) section.results.asReversed() else section.results
        for (result in bottomUp) {
            entries.add(TypedEntry.Row(result, keys.of("row:${result.id}")))
        }
        val onlyAsksForAccess = section.results.all { result -> result is AccessResult }
        if (section.kind != ResultSectionKind.Answer && !onlyAsksForAccess) {
            entries.add(TypedEntry.Label(section, keys.of("label:${section.kind}")))
        } else if (drawn.size > 1) {
            entries.add(TypedEntry.Gap(keys.of("gap:${section.kind}")))
        }
    }
    return entries
}

/**
 * Whether a list whose content height changed should move back to its anchor (the top of the
 * browse view, the bottom of the matches). Only while it still sits at [previousAnchor]: a list
 * the user scrolled stays where they left it when rows load or icons resize it.
 */
fun shouldKeepScrollAnchor(position: Int, previousAnchor: Int): Boolean = position == previousAnchor

/**
 * The rows Enter and the top-hit highlight choose from: those of the first section with something
 * to open. A row that asks for access is never opened by Enter, nor a quick action that does not
 * take it, so a section holding only those hands Enter on to the next one, such as the web search.
 * Nor is a row held over from an earlier query ([ResultSection.heldOver]).
 *
 * An online card (an article, a site's preview) never takes Enter while the list holds a web row:
 * a typed address opens the link, and other text searches the web, so "github.com" opens the site
 * and "http/3" is searched for rather than opening an article about it.
 */
fun enterCandidates(sections: List<ResultSection>): List<LauncherResult> {
    val hasWebRow = sections.any { section -> section.kind == ResultSectionKind.Web && !section.heldOver && section.results.isNotEmpty() }
    return sections.asSequence()
        .filterNot(ResultSection::heldOver)
        .filterNot { section -> hasWebRow && section.kind in OnlineCardKinds }
        .map { section -> section.results.filter(::canTakeEnter) }
        .firstOrNull { results -> results.isNotEmpty() }
        .orEmpty()
}

private val OnlineCardKinds = setOf(ResultSectionKind.Articles, ResultSectionKind.Websites)

private fun canTakeEnter(result: LauncherResult): Boolean = when (result) {
    is AccessResult -> false
    is QuickActionResult -> result.takesEnter
    else -> true
}
