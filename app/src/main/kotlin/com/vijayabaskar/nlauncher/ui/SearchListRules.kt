package com.vijayabaskar.nlauncher.ui

import com.vijayabaskar.nlauncher.apps.LauncherProfile
import com.vijayabaskar.nlauncher.apps.ProfileKind
import com.vijayabaskar.nlauncher.apps.ProfileRules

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

    /** The chosen tag holds nothing the list can show. */
    data class TagEmpty(val tag: String) : BrowseEntry {
        override val key: Any get() = "empty:tag:$tag"
    }

    data class TagRow(val result: LauncherResult, override val key: Any = "Tag-${result.id}") : BrowseEntry

    /** One line of icon tiles in the grid layout: up to the column count of [kind]'s rows. */
    data class GridRow(val kind: ResultSectionKind, val results: List<LauncherResult>, override val key: Any) : BrowseEntry

    /** Personal / Work / Private over the app list, in place of its label. */
    data class ProfileTabs(val tabs: List<ProfileTab>, val selected: ProfileKind) : BrowseEntry {
        override val key: Any get() = "profile-tabs"
    }

    /** The chosen profile is locked (a private space) or paused (work), with a button to open it. */
    data class ProfileLocked(val kind: ProfileKind) : BrowseEntry {
        override val key: Any get() = "profile-locked:$kind"
    }
}

/** One profile tab: its kind, and whether that profile is locked or paused now. */
data class ProfileTab(val kind: ProfileKind, val locked: Boolean)

/**
 * The tabs over the app list: one per kind of profile Search lists, in profile order, and none
 * while there is only one. A kind left out of Search, and a locked private space that hides
 * itself while locked, get no tab. Null [profiles] (not read yet) shows none.
 */
fun profileTabs(profiles: List<LauncherProfile>?, hiddenFromSearch: Set<String>): List<ProfileTab> {
    if (profiles == null) return emptyList()
    val tabs = ProfileRules.settingsRows(profiles)
        .filter { profile -> ProfileRules.isSearchable(profile.kind, hiddenFromSearch) }
        .groupBy(LauncherProfile::kind)
        .map { (kind, ofKind) -> ProfileTab(kind, locked = ofKind.all(LauncherProfile::isLocked)) }
    return if (tabs.size < 2) emptyList() else tabs
}

/** The tab to show: [chosen] while it has a tab, else the first; null without tabs. */
fun selectedProfileTab(tabs: List<ProfileTab>, chosen: ProfileKind?): ProfileKind? =
    tabs.firstOrNull { tab -> tab.kind == chosen }?.kind ?: tabs.firstOrNull()?.kind

/**
 * The browse view's lines, top down, in the order the sections come: each non-empty section's
 * label, then its rows. Suggestions are one row of app icons, drawn only when it holds an app.
 * While a tag is pinned ([tags]), its chips lead and the selected one names what is right under it,
 * so neither the favourites there nor a tag's items get a label; a chosen tag ([shownTag], one of [tags])
 * shows [tagged] in place of the favourites. Keys are made unique by [UniqueKeys].
 */
fun browseEntries(
    sections: List<ResultSection>,
    tags: List<String> = emptyList(),
    shownTag: String? = null,
    tagged: List<LauncherResult> = emptyList(),
    /** Draws rows as icon tiles, this many to a line; null draws the list. */
    gridColumns: Int? = null,
    /** Tabs over the app list; see [profileTabs]. Empty draws every profile's apps under one label. */
    profileTabs: List<ProfileTab> = emptyList(),
    /** The chosen tab, as [selectedProfileTab] picks it. */
    profileTab: ProfileKind? = null,
): List<BrowseEntry> {
    val entries = ArrayList<BrowseEntry>()
    val keys = UniqueKeys()
    val chosenTag = shownTag?.takeIf { tag -> tag in tags }
    val chosenProfile = selectedProfileTab(profileTabs, profileTab)

    fun addRows(kind: ResultSectionKind, results: List<LauncherResult>) {
        if (gridColumns == null) {
            for (result in results) entries.add(BrowseEntry.Row(kind, result, keys.of("$kind-${result.id}")))
            return
        }
        for (line in results.chunked(gridColumns.coerceAtLeast(1))) {
            entries.add(BrowseEntry.GridRow(kind, line, keys.of("grid:$kind-${line.first().id}")))
        }
    }

    if (tags.isNotEmpty()) entries.add(BrowseEntry.TagChips)
    if (chosenTag != null) {
        if (tagged.isEmpty()) entries.add(BrowseEntry.TagEmpty(chosenTag))
        if (gridColumns == null) {
            for (result in tagged) entries.add(BrowseEntry.TagRow(result, keys.of("Tag-${result.id}")))
        } else {
            addRows(ResultSectionKind.Favorites, tagged)
        }
    }
    for (section in sections) {
        if (section.kind !in BrowseKinds) continue
        if (section.kind == ResultSectionKind.Favorites && chosenTag != null) continue
        if (section.kind == ResultSectionKind.Suggested) {
            val apps = section.results.filterIsInstance<AppResult>()
            if (apps.isEmpty()) continue
            entries.add(BrowseEntry.Label(section.kind, keys.of("label:${section.kind}")))
            // In the grid the suggestions are tiles on its columns, so they line up with the lines below.
            if (gridColumns == null) entries.add(BrowseEntry.Suggested(apps)) else addRows(section.kind, apps)
            continue
        }
        if (section.kind == ResultSectionKind.Applications && chosenProfile != null) {
            entries.add(BrowseEntry.ProfileTabs(profileTabs, chosenProfile))
            if (profileTabs.first { tab -> tab.kind == chosenProfile }.locked) entries.add(BrowseEntry.ProfileLocked(chosenProfile))
            addRows(section.kind, section.results.filter { result -> (result as? AppResult)?.app?.profile == chosenProfile })
            continue
        }
        if (section.results.isEmpty()) continue
        // The selected chip names them while it is right above; under the hidden items they would
        // read as hidden too.
        val namedByChip = section.kind == ResultSectionKind.Favorites && entries.lastOrNull() == BrowseEntry.TagChips
        if (!namedByChip) entries.add(BrowseEntry.Label(section.kind, keys.of("label:${section.kind}")))
        addRows(section.kind, section.results)
    }
    return entries
}

/** The Applications rows [entries] draw, in order, single or in grid lines; the rail is built from them. */
fun shownApplications(entries: List<BrowseEntry>): List<LauncherResult> = entries.flatMap { entry ->
    when {
        entry is BrowseEntry.Row && entry.kind == ResultSectionKind.Applications -> listOf(entry.result)
        entry is BrowseEntry.GridRow && entry.kind == ResultSectionKind.Applications -> entry.results
        else -> emptyList()
    }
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

/**
 * Where the [rowIndex]th app of [shownApplications] sits in [entries]: its row, or the grid line
 * holding it. -1 when there is none.
 */
fun applicationsEntryIndex(entries: List<BrowseEntry>, rowIndex: Int): Int {
    var seen = 0
    entries.forEachIndexed { index, entry ->
        val count = when {
            entry is BrowseEntry.Row && entry.kind == ResultSectionKind.Applications -> 1
            entry is BrowseEntry.GridRow && entry.kind == ResultSectionKind.Applications -> entry.results.size
            else -> 0
        }
        if (rowIndex < seen + count) return index
        seen += count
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
 * An online card (an article, a site's preview, a place) never takes Enter while the list holds a web row:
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
