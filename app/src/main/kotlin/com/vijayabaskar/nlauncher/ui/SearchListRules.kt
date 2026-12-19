package com.vijayabaskar.nlauncher.ui

/** What the Search list draws: the browse view (favourites, recents, every app) or the matches. */
enum class SearchListMode { Browse, Matches }

/** The sections of a blank field's browse view. */
internal val BrowseKinds = setOf(
    ResultSectionKind.Favorites,
    ResultSectionKind.Recent,
    ResultSectionKind.Suggested,
    ResultSectionKind.Applications,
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
 */
fun sectionsAnswerQuery(query: String, sections: List<ResultSection>): Boolean =
    (searchListMode(query, sections) == SearchListMode.Browse) == query.isBlank()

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
 */
fun enterCandidates(sections: List<ResultSection>): List<LauncherResult> =
    sections.asSequence()
        .map { section -> section.results.filter(::canTakeEnter) }
        .firstOrNull { results -> results.isNotEmpty() }
        .orEmpty()

private fun canTakeEnter(result: LauncherResult): Boolean = when (result) {
    is AccessResult -> false
    is QuickActionResult -> result.takesEnter
    else -> true
}
