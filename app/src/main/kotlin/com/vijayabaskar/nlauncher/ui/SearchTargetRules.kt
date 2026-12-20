package com.vijayabaskar.nlauncher.ui

/**
 * What Enter opens ([armed]) and what the pill names and the list marks as the top hit ([shown]).
 * They differ only between a keystroke and its results: Enter is disarmed, but the rows still on
 * screen keep their target, so the pill's Enter button, its label and the top-hit plate do not
 * blink out and animate back on every keystroke.
 */
data class SearchTarget(val armed: LauncherResult?, val shown: LauncherResult?)

/**
 * The [SearchTarget] for [query] typed over [sections] built for [builtFor] (null when unknown).
 * Enter is armed only by sections that answer this query ([sectionsAnswerQuery]). A blank query
 * marks nothing, and neither does a browse list, whose first row is no match for what was typed.
 */
fun searchTarget(query: String, sections: List<ResultSection>, builtFor: String?): SearchTarget {
    val onScreen = launchTarget(enterCandidates(sections))
    val armed = onScreen.takeIf { sectionsAnswerQuery(query, sections, builtFor) }
    val listsMatches = query.isNotBlank() && searchListMode(query, sections) == SearchListMode.Matches
    return SearchTarget(armed = armed, shown = onScreen.takeIf { listsMatches })
}
