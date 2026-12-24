package com.vijayabaskar.nlauncher.ui

import com.vijayabaskar.nlauncher.search.FoldedText
import com.vijayabaskar.nlauncher.search.UsageHistory
import com.vijayabaskar.nlauncher.settings.AppListOrder
import com.vijayabaskar.nlauncher.settings.AppOverride
import com.vijayabaskar.nlauncher.settings.HomeLayout
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.settings.IconRef
import kotlin.math.roundToInt

private val filterWordSeparator = Regex("[\\s_]+")

/** Fewer apps than this fit on one screen, so the Applications section has nothing to jump through. */
internal const val ALPHABET_RAIL_MIN_APPS = 10

/** The rail's last stop collects labels that start with a digit, a symbol or a non-Latin letter. */
const val ALPHABET_RAIL_SYMBOLS = "#"

/** The result that Go and the Open action launch: the top one, null when there are none. */
fun <T> launchTarget(results: List<T>): T? = results.firstOrNull()

/**
 * The row drawn highlighted as the one Go launches. A blank query lists every app alphabetically,
 * where the first is no match the user asked for, so nothing is highlighted until they type.
 */
fun <T> highlightedResult(query: String, results: List<T>): T? =
    if (query.isBlank()) null else launchTarget(results)

/** The apps that lead the list while nothing is typed. */
data class HomeGroups<T>(
    val favorites: List<T>,
    val recent: List<T> = emptyList(),
    val suggested: List<T>,
)

/**
 * Picks [HomeGroups] out of [items]. Favourites keep the order the user starred them in. Recent
 * follows [recentIds] newest first, skipping favourites, and stops at [recentLimit]. Suggested
 * follows [mostUsedIds], skips favourites and recent apps so no app leads the list twice, and stops
 * at [suggestedLimit]. An id with no item, such as an uninstalled app's, is skipped.
 */
fun <T> homeGroups(
    items: List<T>,
    idOf: (T) -> String,
    favoriteIds: List<String>,
    mostUsedIds: List<String>,
    suggestedLimit: Int,
    recentIds: List<String> = emptyList(),
    recentLimit: Int = 0,
): HomeGroups<T> {
    val itemsById = items.associateBy(idOf)
    val favoriteIdSet = favoriteIds.toSet()
    val favorites = favoriteIds.mapNotNull { id -> itemsById[id] }
    val recent = recentIds
        .asSequence()
        .filterNot { id -> id in favoriteIdSet }
        .distinct()
        .mapNotNull { id -> itemsById[id] }
        .take(recentLimit.coerceAtLeast(0))
        .toList()
    val listedAbove = favoriteIdSet + recent.map(idOf)
    val suggested = mostUsedIds
        .asSequence()
        .filterNot { id -> id in listedAbove }
        .mapNotNull { id -> itemsById[id] }
        .take(suggestedLimit)
        .toList()
    return HomeGroups(favorites = favorites, recent = recent, suggested = suggested)
}

/** The blank-query Applications list in the chosen [order]. Typed results are not affected. */
fun <T> orderApplications(
    items: List<T>,
    idOf: (T) -> String,
    labelOf: (T) -> String,
    mostUsedIds: List<String>,
    order: AppListOrder,
): List<T> = when (order) {
    AppListOrder.Alphabetical -> items.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER, labelOf))
    AppListOrder.ReverseAlphabetical -> items.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER, labelOf).reversed())
    AppListOrder.MostUsed -> {
        val itemsById = items.associateBy(idOf)
        val used = mostUsedIds.distinct().mapNotNull { id -> itemsById[id] }
        val usedIds = used.mapTo(HashSet(), idOf)
        val alphabetical = items.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER, labelOf))
        used + alphabetical.filterNot { item -> idOf(item) in usedIds }
    }
}

/** The history ranking and suggestions may use: nothing while [learnFromUsage] is off. */
fun effectiveUsage(history: UsageHistory, learnFromUsage: Boolean): UsageHistory =
    if (learnFromUsage) history else UsageHistory()

/** One letter on the alphabet rail and the row in Applications it jumps to. */
data class AlphabetJump(val letter: String, val rowIndex: Int)

/**
 * The rail letter a label files under: its folded first letter, A–Z or the leading letter of
 * another script (CJK, Arabic, Greek, Cyrillic...) so each script gets its own buckets instead of
 * one giant "#"; digits, symbols and punctuation file under [ALPHABET_RAIL_SYMBOLS].
 */
fun alphabetRailLetter(label: String): String {
    val first = FoldedText.of(label).text.firstOrNull { char -> !char.isWhitespace() } ?: return ALPHABET_RAIL_SYMBOLS
    val letter = first.uppercaseChar()
    return if (letter.isLetter()) letter.toString() else ALPHABET_RAIL_SYMBOLS
}

/**
 * The alphabet rail for an ordered Applications list: each letter present in [labels], A–Z then
 * [ALPHABET_RAIL_SYMBOLS], with the index of its first row. Empty when the list is too short to
 * have anything to jump through.
 */
fun alphabetJumps(labels: List<String>): List<AlphabetJump> {
    if (labels.size < ALPHABET_RAIL_MIN_APPS) return emptyList()
    val firstRowByLetter = LinkedHashMap<String, Int>()
    labels.forEachIndexed { index, label ->
        firstRowByLetter.getOrPut(alphabetRailLetter(label)) { index }
    }
    val latin = ('A'..'Z').map(Char::toString).filter { letter -> letter in firstRowByLetter }
    val latinSet = latin.toSet()
    // Other scripts stay in the order they first appear in the sorted list.
    val other = firstRowByLetter.keys.filter { key -> key != ALPHABET_RAIL_SYMBOLS && key !in latinSet }
    val symbols = listOf(ALPHABET_RAIL_SYMBOLS).filter { symbol -> symbol in firstRowByLetter }
    return (latin + other + symbols).map { letter -> AlphabetJump(letter, firstRowByLetter.getValue(letter)) }
}

/**
 * The override to store after the customise sheet is saved. A blank name, or the app's own name,
 * keeps the app's label. Null when nothing differs from the app, so no empty override is stored.
 */
fun normalizedOverride(appLabel: String, typedName: String, icon: IconRef?, shortcutsInSearch: Boolean = true): AppOverride? =
    AppOverride(label = chosenName(appLabel, typedName), icon = icon, shortcutsInSearch = shortcutsInSearch)
        .takeUnless { override -> override == AppOverride() }

/**
 * The drawables to show in the icon picker for [filter], without duplicates so each grid cell
 * has a unique key. Every word of the filter must appear in the drawable name, ignoring case;
 * spaces and underscores both separate words, so "google maps" finds `google_maps`.
 */
fun filterPackIcons(icons: List<IconRef>, filter: String): List<IconRef> {
    val words = filter.lowercase().split(filterWordSeparator).filter { it.isNotEmpty() }
    return icons
        .asSequence()
        .distinct()
        .filter { icon ->
            val name = icon.drawableName.lowercase()
            words.all { word -> name.contains(word) }
        }
        .toList()
}

/** True when [appId] is a tile or a folder member on Home, the dock included. */
fun appIsOnHome(home: HomeSettings, appId: String): Boolean =
    home.tiles.orEmpty().any { tile -> tile.appId == appId || tile.folder?.appIds?.contains(appId) == true }

/**
 * The app ids Home warms icons for, in priority order: the dock, the current page, the next page,
 * then every other page. Tiles are read row by row, and a folder contributes its members.
 */
fun homeWarmOrder(home: HomeSettings, currentPage: Int): List<String> {
    val tiles = home.tiles.orEmpty()
    if (tiles.isEmpty()) return emptyList()
    val pages = mutableListOf<Int>()
    if (home.pageCount > 0) {
        val current = currentPage.coerceIn(0, home.pageCount - 1)
        pages += current
        if (current + 1 < home.pageCount) pages += current + 1
        for (page in 0 until home.pageCount) if (page != current && page != current + 1) pages += page
    }
    tiles.map { tile -> tile.page }.distinct().filter { page -> page >= 0 && page !in pages }.sorted().forEach { page -> pages += page }

    val ordered = mutableListOf<String>()
    fun addTile(tile: HomeTile) {
        tile.appId?.let { id -> ordered += id }
        tile.folder?.appIds?.let { ids -> ordered += ids }
    }
    tiles.filter { tile -> tile.page == HomeTile.DOCK_PAGE }
        .sortedWith(compareBy({ tile -> tile.x }, { tile -> tile.y }))
        .forEach(::addTile)
    pages.forEach { page ->
        tiles.filter { tile -> tile.page == page }
            .sortedWith(compareBy({ tile -> tile.y }, { tile -> tile.x }))
            .forEach(::addTile)
    }
    return ordered.distinct()
}

private const val MIN_GRID_ICON_DP = 32

/** The grid icon's requested size in dp before the cell limit: the base icon at the user's scale. */
fun gridIconSizeDp(home: HomeSettings): Int =
    (HomeLayout.BASE_ICON_DP * home.layout.iconScalePercent / 100f).roundToInt().coerceAtLeast(MIN_GRID_ICON_DP)
