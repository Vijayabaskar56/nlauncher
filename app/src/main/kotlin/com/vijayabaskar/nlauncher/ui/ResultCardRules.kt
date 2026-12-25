package com.vijayabaskar.nlauncher.ui

import com.vijayabaskar.nlauncher.apps.PLAY_STORE_PACKAGE
import com.vijayabaskar.nlauncher.apps.SearchPlaces
import com.vijayabaskar.nlauncher.commands.OpenLink
import com.vijayabaskar.nlauncher.commands.QuickAction
import com.vijayabaskar.nlauncher.commands.WebSearch
import com.vijayabaskar.nlauncher.files.FileKind
import com.vijayabaskar.nlauncher.files.fileKindOf
import com.vijayabaskar.nlauncher.search.ContactItem
import com.vijayabaskar.nlauncher.search.FileItem
import com.vijayabaskar.nlauncher.search.ResultFilter
import com.vijayabaskar.nlauncher.search.SearchFilters
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.TextStyle
import java.util.Locale

/**
 * The cards of a typed list, from the field upward, always in this order, so nothing changes places
 * while the user types. [cap] is how many results a card draws until its [filter] is picked.
 */
enum class CardKind(val filter: ResultFilter, val cap: Int) {
    Apps(ResultFilter.Apps, 5),
    Shortcuts(ResultFilter.Shortcuts, 3),
    Settings(ResultFilter.Settings, 3),
    Contacts(ResultFilter.Contacts, 3),
    Events(ResultFilter.Events, 2),
    Notes(ResultFilter.Notes, 3),
    Photos(ResultFilter.Files, 4),
    Files(ResultFilter.Files, 2),
    Articles(ResultFilter.Articles, Int.MAX_VALUE),
    Websites(ResultFilter.Websites, Int.MAX_VALUE),
    Link(ResultFilter.Actions, Int.MAX_VALUE),
    Web(ResultFilter.Actions, Int.MAX_VALUE),
}

private const val GRID_LINES = 2
private const val APP_SHORTCUTS = 2
const val PHOTO_COLUMNS = 3

/** What a card's label says. */
sealed interface CardTitle {
    data class Kind(val kind: CardKind) : CardTitle

    /** The one app that matches, over its shortcuts. */
    data class App(val name: String) : CardTitle

    /** Nothing on the phone matches, over the places to search instead; [filtered] when a note over it already says so. */
    data class Elsewhere(val filtered: Boolean) : CardTitle
}

/** One line of the typed list, bottom up. */
sealed interface CardEntry {
    /** Stable while the line stays in the list, so a re-rank moves rows instead of rebuilding them. */
    val key: Any

    data class Answer(val result: LauncherResult, override val key: Any) : CardEntry

    data class Access(val result: AccessResult, override val key: Any) : CardEntry

    /** A row of a card; [elsewhere] when it offers another place to search after no match. */
    data class Row(
        val result: LauncherResult,
        val kind: CardKind,
        val place: CardPlace,
        override val key: Any,
        val elsewhere: Boolean = false,
    ) : CardEntry

    /** A line of app tiles, [columns] wide. */
    data class Tiles(val results: List<LauncherResult>, val columns: Int, val place: CardPlace, override val key: Any) : CardEntry

    /** One or two shortcuts of the one matching app, side by side. */
    data class AppShortcuts(val results: List<ShortcutResult>) : CardEntry {
        override val key: Any get() = "app-shortcuts"
    }

    /** Photos and videos as squares, then the square that shares more of them. */
    data class Photos(val results: List<FileResult>, val shareMore: Boolean) : CardEntry {
        override val key: Any get() = "photos"
    }

    /** A line of [PHOTO_COLUMNS] photos with their names. */
    data class PhotoLine(val results: List<FileResult>, val shareMore: Boolean, override val key: Any) : CardEntry

    /** [more] is how many the card's kind has in all, when a tap on [filter] would show more than the card draws. */
    data class Label(val title: CardTitle, val more: Int?, val filter: ResultFilter?, override val key: Any) : CardEntry

    data class Gap(override val key: Any) : CardEntry

    /** The picked [kinds] hold nothing. */
    data class FilterNote(val kinds: List<ResultFilter>) : CardEntry {
        override val key: Any get() = "filter-note"
    }
}

/** Every result this line draws. */
val CardEntry.results: List<LauncherResult>
    get() = when (this) {
        is CardEntry.Answer -> listOf(result)
        is CardEntry.Access -> listOf(result)
        is CardEntry.Row -> listOf(result)
        is CardEntry.Tiles -> results
        is CardEntry.AppShortcuts -> results
        is CardEntry.Photos -> results
        is CardEntry.PhotoLine -> results
        is CardEntry.Label, is CardEntry.Gap, is CardEntry.FilterNote -> emptyList()
    }

/** What decides how the cards are laid out besides the results. */
data class CardLayout(
    /** Tiles to a line of apps; null draws them as rows. */
    val gridColumns: Int? = null,
    val filters: SearchFilters = SearchFilters.fromDefaults(emptySet()),
    /** Whether a label may switch its kind's filter on. */
    val opensKinds: Boolean = true,
    /** Whether the phone shares only some photos, so the photos end with a square to share more. */
    val sharesSomePhotos: Boolean = false,
) {
    /** Whether [filter] was picked, so its card holds everything found. */
    fun isOpen(filter: ResultFilter): Boolean = filters.picks(filter) || filters.shown.singleOrNull() == filter
}

/** What a file is, worked out from its type and name when its source did not say. */
fun kindOf(file: FileItem): FileKind = if (file.kind == FileKind.Other) fileKindOf(file.mimeType, file.name) else file.kind

private fun FileResult.isPicture(): Boolean = hasImage || kindOf(file).let { kind -> kind == FileKind.Image || kind == FileKind.Video }

/** The card [result] goes in; null for an access row, which sits on its own by the field. */
fun cardKindOf(result: LauncherResult): CardKind? = when (result) {
    is AppResult -> CardKind.Apps
    is ShortcutResult -> CardKind.Shortcuts
    is SettingResult -> CardKind.Settings
    is ContactResult -> CardKind.Contacts
    is EventResult -> CardKind.Events
    is NoteResult -> CardKind.Notes
    is FileResult -> if (result.isPicture()) CardKind.Photos else CardKind.Files
    is ArticleResult -> CardKind.Articles
    is WebsiteResult -> CardKind.Websites
    is CommandResult -> if (result.command is OpenLink) CardKind.Link else CardKind.Web
    is QuickActionResult -> CardKind.Web
    is AccessResult -> null
}

private class Card {
    val results = ArrayList<LauncherResult>()

    /** Found beyond [results] by a source that stopped at its cap. */
    var unlisted = 0
}

/**
 * The typed list from the field upward: an answer, the access row, then a card for each kind in
 * [CardKind]'s order, best result nearest the field. A result goes in its own kind's card whatever
 * section it came in, since the matches rank apps, shortcuts, settings and tagged items together.
 * Quick actions are pills by the field, not rows. No row here decides what Enter opens: the first
 * result of a section is also the first of its kind, so the Enter target is always drawn.
 */
fun typedCards(sections: List<ResultSection>, layout: CardLayout = CardLayout()): List<CardEntry> {
    val drawn = sections.filter { section -> section.kind !in BrowseKinds && section.kind != ResultSectionKind.QuickActions }
    val access = drawn.flatMap(ResultSection::results).filterIsInstance<AccessResult>().firstOrNull()
    // Answers read top down, like a card.
    val answers = drawn.filter { section -> section.kind == ResultSectionKind.Answer }.flatMap(ResultSection::results).filterNot { it is AccessResult }.asReversed()
    val cards = cardsOf(drawn.filterNot { section -> section.kind == ResultSectionKind.Answer })

    val keys = UniqueKeys()
    val entries = ArrayList<CardEntry>()

    // A label is its own space under the next card.
    fun startCard() {
        if (entries.isNotEmpty() && entries.last() !is CardEntry.Label) entries += CardEntry.Gap(keys.of("gap"))
    }

    fun addLabel(title: CardTitle, name: String, more: Int? = null, filter: ResultFilter? = null) {
        entries += CardEntry.Label(title, more, filter, keys.of("label:$name"))
    }

    fun addRows(kind: CardKind, results: List<LauncherResult>, elsewhere: Boolean = false) {
        startCard()
        results.forEachIndexed { index, result ->
            entries += CardEntry.Row(result, kind, placeFromField(index, results.size), keys.of("row:${result.id}"), elsewhere)
        }
    }

    for (answer in answers) entries += CardEntry.Answer(answer, keys.of("row:${answer.id}"))
    if (access != null) {
        startCard()
        entries += CardEntry.Access(access, keys.of("row:${access.id}"))
    }

    val onlyApp = (cards[CardKind.Apps]?.results?.singleOrNull() as? AppResult)?.app
    for (kind in CardKind.entries) {
        val card = cards[kind] ?: continue
        val isOpen = layout.isOpen(kind.filter)
        var found: List<LauncherResult> = card.results
        if (kind == CardKind.Shortcuts && onlyApp != null) {
            val own = found.filterIsInstance<ShortcutResult>().filter { shortcut -> shortcut.app?.id == onlyApp.id }.take(APP_SHORTCUTS)
            if (own.isNotEmpty()) {
                startCard()
                entries += CardEntry.AppShortcuts(own)
                addLabel(CardTitle.App(onlyApp.label), "app")
                found = found - own.toSet()
            }
        }
        if (found.isEmpty()) continue
        val cap = when {
            isOpen -> Int.MAX_VALUE
            kind == CardKind.Apps && layout.gridColumns != null -> layout.gridColumns.coerceAtLeast(1) * GRID_LINES
            kind == CardKind.Photos && layout.sharesSomePhotos -> kind.cap - 1
            else -> kind.cap
        }
        val shown = found.take(cap)
        when {
            kind == CardKind.Apps && layout.gridColumns != null -> {
                startCard()
                val lines = shown.chunked(layout.gridColumns.coerceAtLeast(1))
                lines.forEachIndexed { index, line ->
                    entries += CardEntry.Tiles(line, layout.gridColumns.coerceAtLeast(1), placeFromField(index, lines.size), "tiles:$index")
                }
            }
            kind == CardKind.Photos && isOpen -> {
                startCard()
                val photos = shown.filterIsInstance<FileResult>()
                val lines = photos.chunked(PHOTO_COLUMNS)
                val shareInLast = layout.sharesSomePhotos && lines.last().size < PHOTO_COLUMNS
                lines.forEachIndexed { index, line ->
                    entries += CardEntry.PhotoLine(line, shareMore = shareInLast && index == lines.lastIndex, key = "photos:$index")
                }
                if (layout.sharesSomePhotos && !shareInLast) entries += CardEntry.PhotoLine(emptyList(), shareMore = true, key = "photos:${lines.size}")
            }
            kind == CardKind.Photos && (shown.size > 1 || layout.sharesSomePhotos) -> {
                startCard()
                entries += CardEntry.Photos(shown.filterIsInstance<FileResult>(), layout.sharesSomePhotos)
            }
            else -> addRows(kind, shown, elsewhere = kind == CardKind.Web && offersElsewhere(found, layout.filters))
        }
        val total = found.size + card.unlisted
        val more = total.takeIf { total > shown.size && layout.opensKinds && !isOpen }
        when (kind) {
            CardKind.Apps -> Unit
            CardKind.Web -> if (offersElsewhere(found, layout.filters)) addLabel(CardTitle.Elsewhere(filtered = layout.filters.isNarrowed && access == null), "elsewhere")
            else -> addLabel(CardTitle.Kind(kind), kind.name, more, kind.filter.takeIf { more != null })
        }
    }
    val foundNothing = answers.isEmpty() && access == null && cards.all { (kind, card) -> kind == CardKind.Web && offersElsewhere(card.results, layout.filters) }
    if (foundNothing && layout.filters.isNarrowed) {
        entries += CardEntry.FilterNote(ResultFilter.entries.filter(layout.filters::allows))
    }
    return entries
}

private fun cardsOf(sections: List<ResultSection>): Map<CardKind, Card> {
    val cards = LinkedHashMap<CardKind, Card>()
    val seen = HashSet<Pair<CardKind, String>>()
    for (section in sections) {
        val kinds = section.results.mapNotNullTo(LinkedHashSet(), ::cardKindOf)
        for (result in section.results) {
            val kind = cardKindOf(result) ?: continue
            // One result is one row: two lit rows would both claim Enter.
            if (seen.add(kind to result.id)) cards.getOrPut(kind, ::Card).results += result
        }
        // Only a source's own section knows of more than it handed over, and only for the one kind it holds.
        val own = kinds.singleOrNull() ?: continue
        if (section.kind != ResultSectionKind.Results) {
            cards.getValue(own).unlisted += (section.total - section.results.size).coerceAtLeast(0)
        }
    }
    return cards
}

/**
 * Whether [web] is the places [withSearchElsewhere] offers after no match: it holds more than web
 * searches, or [filters] leave web searches out, so nothing else could have put one there.
 */
private fun offersElsewhere(web: List<LauncherResult>, filters: SearchFilters): Boolean =
    web.any { result -> result is QuickActionResult } || !filters.allows(ResultFilter.Actions)

/** Where the [index]th line from the field sits in a card of [count]: the first one is the card's bottom. */
private fun placeFromField(index: Int, count: Int): CardPlace = when {
    count == 1 -> CardPlace.Only
    index == 0 -> CardPlace.Last
    index == count - 1 -> CardPlace.First
    else -> CardPlace.Middle
}

/** Each app's shortcuts among what Search can find, so hidden shortcuts and profiles stay out. */
fun shortcutsByApp(found: Sequence<LauncherResult>): Map<String, List<ShortcutResult>> =
    found.filterIsInstance<ShortcutResult>()
        .mapNotNull { shortcut -> shortcut.app?.let { app -> app.id to shortcut } }
        .groupBy({ it.first }, { it.second })

/**
 * [sections] with the shortcuts of the only app that matches, up to the two its card holds, the
 * matched ones first. They go last among the matches, so Enter opens what it did without them.
 */
fun withAppShortcuts(
    sections: List<ResultSection>,
    filters: SearchFilters,
    shortcutsOf: Map<String, List<ShortcutResult>>,
): List<ResultSection> {
    if (!filters.allows(ResultFilter.Shortcuts)) return sections
    val index = sections.indexOfFirst { section -> section.kind == ResultSectionKind.Results }
    val matches = sections.getOrNull(index) ?: return sections
    val app = matches.results.filterIsInstance<AppResult>().singleOrNull()?.app ?: return sections
    val matched = matches.results.filterIsInstance<ShortcutResult>()
    val room = APP_SHORTCUTS - matched.count { shortcut -> shortcut.app?.id == app.id }
    if (room <= 0) return sections
    val matchedIds = matched.mapTo(HashSet(), ShortcutResult::id)
    val added = shortcutsOf[app.id].orEmpty().filterNot { shortcut -> shortcut.id in matchedIds }.take(room)
    if (added.isEmpty()) return sections
    return sections.toMutableList().also { list -> list[index] = matches.copy(results = matches.results + added) }
}

/**
 * [sections], or with nothing in them but a web search, the places to search for the query instead:
 * [webSearch] first, which Enter opens, then [elsewhere]. Not while a source is still looking
 * ([isSettled]), nor when the user picked actions, which a web search is one of.
 */
fun withSearchElsewhere(
    sections: List<ResultSection>,
    filters: SearchFilters,
    isSettled: Boolean,
    webSearch: CommandResult?,
    elsewhere: List<QuickActionResult>,
): List<ResultSection> {
    if (!isSettled || webSearch == null || filters.picks(ResultFilter.Actions)) return sections
    val hasMatch = sections.any { section ->
        section.kind in BrowseKinds || section.results.any { result ->
            when (result) {
                is AccessResult -> false
                is CommandResult -> result.command !is WebSearch
                is QuickActionResult -> result.takesEnter
                is AppResult, is ShortcutResult, is SettingResult, is ContactResult,
                is EventResult, is FileResult, is ArticleResult, is WebsiteResult, is NoteResult -> true
            }
        }
    }
    if (hasMatch) return sections
    return sections.filterNot { section -> section.kind == ResultSectionKind.Web } +
        ResultSection(ResultSectionKind.Web, listOf(webSearch) + elsewhere)
}

/** The web search among [sections], as the query's commands worked it out. */
fun webSearchIn(sections: List<ResultSection>): CommandResult? = sections.asSequence()
    .flatMap { section -> section.results.asSequence() }
    .filterIsInstance<CommandResult>()
    .firstOrNull { result -> result.command is WebSearch }

/** A search for [query] in each of [places], the maps nearer the field. */
fun searchPlaceActions(places: SearchPlaces, query: String, playStoreName: String): List<QuickActionResult> {
    val terms = query.trim()
    return listOfNotNull(
        QuickAction.ShowOnMap(terms).takeIf { places.hasMaps },
        QuickAction.SearchInApp(PLAY_STORE_PACKAGE, playStoreName, terms).takeIf { places.hasPlayStore },
    ).map { action -> QuickActionResult(action, display = terms) }
}

/** The parts of [highlights] that open a word of [title], which a row draws heavier; the rest would speckle it. */
fun wordStartHighlights(title: String, highlights: List<IntRange>): List<IntRange> = highlights.mapNotNull { range ->
    val start = range.first.coerceAtLeast(0)
    val end = range.last.coerceAtMost(title.lastIndex)
    if (start > end) return@mapNotNull null
    (start..end).takeIf { start == 0 || !title[start - 1].isLetterOrDigit() }
}

/** A calendar leaf: a short weekday over the day of the month. */
data class DateLeaf(val weekday: String, val day: String)

/** The day an event begins, in UTC when it lasts all day, as calendars store those. */
fun dateLeaf(beginMs: Long, allDay: Boolean, zone: ZoneId, locale: Locale): DateLeaf {
    val date = Instant.ofEpochMilli(beginMs).atZone(if (allDay) ZoneOffset.UTC else zone).toLocalDate()
    return DateLeaf(date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale), date.dayOfMonth.toString())
}

/** The number a contact's row shows, or their email, and how many more numbers they have. */
data class ContactLine(val text: String?, val more: Int)

fun contactLine(contact: ContactItem): ContactLine {
    val numbers = contact.numbers.map { number -> number.number }.ifEmpty { contact.phones }
    return ContactLine(numbers.firstOrNull() ?: contact.emails.firstOrNull(), (numbers.size - 1).coerceAtLeast(0))
}
