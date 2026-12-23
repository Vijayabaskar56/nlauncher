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

/** What the shelf over the app list can show: a section of the browse view, or a pinned tag. */
sealed interface ShelfChoice {
    /** Keeps the choice across a restart of the screen. */
    val token: String

    data class Section(val kind: ResultSectionKind) : ShelfChoice {
        override val token: String get() = "section:$kind"
    }

    data class Tag(val name: String) : ShelfChoice {
        override val token: String get() = "tag:$name"
    }
}

/** Where a row sits in its card, which says which of its corners are round. */
enum class CardPlace { Only, First, Middle, Last }

/**
 * One line of the browse view, top down: the shelf's choices, a line of its icons, a label, or a
 * row of a card.
 */
sealed interface BrowseEntry {
    /** Stable while the line stays in the list. */
    val key: Any

    data class Label(val kind: ResultSectionKind, override val key: Any = "label:$kind") : BrowseEntry

    /** The letter over the card of apps filed under it. */
    data class LetterLabel(val letter: Char) : BrowseEntry {
        override val key: Any get() = "letter:$letter"
    }

    data class Row(
        val kind: ResultSectionKind,
        val result: LauncherResult,
        override val key: Any = "$kind-${result.id}",
        val place: CardPlace = CardPlace.Only,
    ) : BrowseEntry

    /**
     * What the icons under it are, with the other [choices], and a button for each profile besides
     * the owner's own. In another profile ([profile]) there are no choices, only its name.
     */
    data class Shelf(
        val choices: List<ShelfChoice>,
        val chosen: ShelfChoice?,
        val tabs: List<ProfileTab> = emptyList(),
        val profile: ProfileKind? = null,
    ) : BrowseEntry {
        override val key: Any get() = "shelf"
    }

    /** The chosen tag holds nothing the list can show. */
    data class TagEmpty(val tag: String) : BrowseEntry {
        override val key: Any get() = "empty:tag:$tag"
    }

    /** One line of icon tiles: the shelf's, or in the grid layout up to the column count of [kind]'s rows. */
    data class GridRow(val kind: ResultSectionKind, val results: List<LauncherResult>, override val key: Any) : BrowseEntry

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

/** The profile to show after a tap on [tapped]'s button: that one, or back to the first from it. */
fun toggledProfile(tabs: List<ProfileTab>, shown: ProfileKind?, tapped: ProfileKind): ProfileKind? =
    if (shown == tapped) tabs.firstOrNull()?.kind else tapped

/** How many icons a line of the shelf holds while the apps below are a list. */
const val SHELF_COLUMNS = 5

private val ShelfKinds = listOf(ResultSectionKind.Favorites, ResultSectionKind.Recent, ResultSectionKind.Suggested)

/** What the shelf can show of [sections] and [tags]: only what has something in it, and every pinned tag. */
fun shelfChoices(sections: List<ResultSection>, tags: List<String>): List<ShelfChoice> =
    ShelfKinds.filter { kind -> sections.shelfResults(kind).isNotEmpty() }.map(ShelfChoice::Section) + tags.map(ShelfChoice::Tag)

/** The one of [choices] to show: the one with [token] while it is still there, else the first. */
fun shownShelf(choices: List<ShelfChoice>, token: String?): ShelfChoice? =
    choices.firstOrNull { choice -> choice.token == token } ?: choices.firstOrNull()

private fun List<ResultSection>.shelfResults(kind: ResultSectionKind): List<LauncherResult> {
    val results = filter { section -> section.kind == kind }.flatMap(ResultSection::results)
    return if (kind == ResultSectionKind.Suggested) results.filterIsInstance<AppResult>() else results
}

/**
 * [results] as runs that share a letter, or null when a letter comes up twice, as in a list ordered by
 * use: headings over such a list would name nothing.
 */
private fun letterRuns(results: List<LauncherResult>): List<Pair<Char, List<LauncherResult>>>? {
    val runs = ArrayList<Pair<Char, MutableList<LauncherResult>>>()
    for (result in results) {
        val letter = alphabetRailLetter(result.title).first()
        if (runs.lastOrNull()?.first == letter) runs.last().second.add(result) else runs.add(letter to mutableListOf(result))
    }
    return runs.takeIf { runs.distinctBy { (letter, _) -> letter }.size == runs.size }
}

/**
 * The browse view's lines, top down: the shelf (one of favourites, recents, suggestions or a pinned tag,
 * as icons), hidden items while they show, then every app, as a card for each letter.
 *
 * The shelf leads with the first of its choices until [shelf] names another that is still there. While a
 * profile other than the owner's is chosen it only names that profile, so nobody's personal favourites
 * sit over their work or private apps. Keys are made unique by [UniqueKeys].
 */
fun browseEntries(
    sections: List<ResultSection>,
    tags: List<String> = emptyList(),
    shelf: ShelfChoice? = null,
    /** What the chosen tag holds. */
    tagged: List<LauncherResult> = emptyList(),
    /** Draws rows as icon tiles, this many to a line; null draws the list. */
    gridColumns: Int? = null,
    /** The profiles to choose from; see [profileTabs]. Empty draws every profile's apps together. */
    profileTabs: List<ProfileTab> = emptyList(),
    /** The chosen profile, as [selectedProfileTab] picks it. */
    profileTab: ProfileKind? = null,
): List<BrowseEntry> {
    val entries = ArrayList<BrowseEntry>()
    val keys = UniqueKeys()
    val hasApplications = sections.any { section -> section.kind == ResultSectionKind.Applications }
    val profile = selectedProfileTab(profileTabs, profileTab).takeIf { hasApplications }
    val isOwn = profile == null || profile == ProfileKind.Personal

    fun addTiles(kind: ResultSectionKind, results: List<LauncherResult>, columns: Int) {
        for (line in results.chunked(columns.coerceAtLeast(1))) {
            entries.add(BrowseEntry.GridRow(kind, line, keys.of("grid:$kind-${line.first().id}")))
        }
    }

    fun addCard(kind: ResultSectionKind, results: List<LauncherResult>) {
        results.forEachIndexed { index, result ->
            val place = when {
                results.size == 1 -> CardPlace.Only
                index == 0 -> CardPlace.First
                index == results.lastIndex -> CardPlace.Last
                else -> CardPlace.Middle
            }
            entries.add(BrowseEntry.Row(kind, result, keys.of("$kind-${result.id}"), place))
        }
    }

    fun addSection(kind: ResultSectionKind, results: List<LauncherResult>) {
        entries.add(BrowseEntry.Label(kind, keys.of("label:$kind")))
        if (gridColumns != null) addTiles(kind, results, gridColumns) else addCard(kind, results)
    }

    val choices = if (isOwn) shelfChoices(sections, tags) else emptyList()
    val chosen = choices.firstOrNull { choice -> choice == shelf } ?: choices.firstOrNull()
    if (choices.isNotEmpty() || profile != null) {
        entries.add(BrowseEntry.Shelf(choices, chosen, if (profile != null) profileTabs else emptyList(), profile))
    }
    when (chosen) {
        is ShelfChoice.Section -> addTiles(chosen.kind, sections.shelfResults(chosen.kind), gridColumns ?: SHELF_COLUMNS)
        is ShelfChoice.Tag ->
            if (tagged.isEmpty()) entries.add(BrowseEntry.TagEmpty(chosen.name))
            else addTiles(ResultSectionKind.Favorites, tagged, gridColumns ?: SHELF_COLUMNS)
        null -> Unit
    }
    for (section in sections) {
        if (section.kind == ResultSectionKind.Hidden && section.results.isNotEmpty()) addSection(section.kind, section.results)
        if (section.kind != ResultSectionKind.Applications) continue
        if (profile != null && profileTabs.first { tab -> tab.kind == profile }.locked) entries.add(BrowseEntry.ProfileLocked(profile))
        val apps = if (profile == null) section.results else section.results.filter { result -> (result as? AppResult)?.app?.profile == profile }
        if (apps.isEmpty()) continue
        val runs = if (gridColumns == null) letterRuns(apps) else null
        when {
            runs != null -> for ((letter, results) in runs) {
                entries.add(BrowseEntry.LetterLabel(letter))
                addCard(section.kind, results)
            }
            isOwn -> addSection(section.kind, apps)
            // The shelf already names this profile's apps.
            gridColumns != null -> addTiles(section.kind, apps, gridColumns)
            else -> addCard(section.kind, apps)
        }
    }
    return entries
}

/** One letter on the edge dial and the line it brings to the top: its label, or the line with its first app. */
data class DialStop(val letter: Char, val entry: Int)

/**
 * The edge dial's letters for [entries], in the order the list has them, so a finger moving down the
 * dial always moves down the list. Empty with fewer than two letters, and for a list ordered by use,
 * where a letter names no one place.
 */
fun dialStops(entries: List<BrowseEntry>): List<DialStop> {
    val entryByLetter = LinkedHashMap<Char, Int>()
    val titles = ArrayList<String>()
    entries.forEachIndexed { index, entry ->
        if (entry is BrowseEntry.LetterLabel) entryByLetter.putIfAbsent(entry.letter, index)
        val results = when (entry) {
            is BrowseEntry.Row -> listOf(entry.result)
            is BrowseEntry.GridRow -> entry.results
            else -> emptyList()
        }
        for (result in results) {
            val letter = dialLetter(entry, result) ?: continue
            entryByLetter.putIfAbsent(letter, index)
            titles.add(result.title)
        }
    }
    if (entryByLetter.size < 2 || !titles.isAlphabetical()) return emptyList()
    return entryByLetter.map { (letter, entry) -> DialStop(letter, entry) }
}

/** The letter the edge dial finds [result] under in [entry]: only the app list has one, not the shelf or hidden items. */
fun dialLetter(entry: BrowseEntry, result: LauncherResult): Char? {
    val kind = when (entry) {
        is BrowseEntry.Row -> entry.kind
        is BrowseEntry.GridRow -> entry.kind
        else -> null
    }
    return if (kind == ResultSectionKind.Applications) alphabetRailLetter(result.title).first() else null
}

/** Whether these run A to Z or Z to A, by the comparison [orderApplications] sorts with. */
private fun List<String>.isAlphabetical(): Boolean {
    val steps = zipWithNext { a, b -> String.CASE_INSENSITIVE_ORDER.compare(a, b) }
    return steps.all { step -> step <= 0 } || steps.all { step -> step >= 0 }
}

/**
 * Hands out list keys: a key asked for again gets a count added, since a lazy list must never see
 * two equal keys (a result shown twice, or two sections of one kind).
 */
internal class UniqueKeys {
    private val seen = HashMap<String, Int>()

    fun of(base: String): String {
        val repeat = seen.merge(base, 1, Int::plus) ?: 1
        return if (repeat == 1) base else "$base#$repeat"
    }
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
