package com.vijayabaskar.nlauncher.ui

import com.vijayabaskar.nlauncher.settings.AppOverride
import com.vijayabaskar.nlauncher.settings.HomeLayout
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.settings.IconRef
import kotlin.math.roundToInt

private val filterWordSeparator = Regex("[\\s_]+")

/** The result that Go and the Open action launch: the top one, null when there are none. */
fun <T> launchTarget(results: List<T>): T? = results.firstOrNull()

/**
 * The row drawn highlighted as the one Go launches. A blank query lists every app alphabetically,
 * where the first is no match the user asked for, so nothing is highlighted until they type.
 */
fun <T> highlightedResult(query: String, results: List<T>): T? =
    if (query.isBlank()) null else launchTarget(results)

/** The apps that lead the list while nothing is typed. */
data class HomeGroups<T>(val favorites: List<T>, val suggested: List<T>)

/**
 * Picks [HomeGroups] out of [items]. Favourites keep the order the user starred them in. Suggested
 * follows [mostUsedIds], skips favourites so no app leads the list twice, and stops at
 * [suggestedLimit]. An id with no item, such as an uninstalled app's, is skipped.
 */
fun <T> homeGroups(
    items: List<T>,
    idOf: (T) -> String,
    favoriteIds: List<String>,
    mostUsedIds: List<String>,
    suggestedLimit: Int,
): HomeGroups<T> {
    val itemsById = items.associateBy(idOf)
    val favoriteIdSet = favoriteIds.toSet()
    val suggested = mostUsedIds
        .asSequence()
        .filterNot { id -> id in favoriteIdSet }
        .mapNotNull { id -> itemsById[id] }
        .take(suggestedLimit)
        .toList()
    return HomeGroups(favorites = favoriteIds.mapNotNull { id -> itemsById[id] }, suggested = suggested)
}

/**
 * The override to store after the customise sheet is saved. A blank name, or the app's own name,
 * keeps the app's label. Null when nothing differs from the app, so no empty override is stored.
 */
fun normalizedOverride(appLabel: String, typedName: String, icon: IconRef?): AppOverride? {
    val name = typedName.trim()
    val label = name.takeUnless { it.isEmpty() || it == appLabel }
    if (label == null && icon == null) return null
    return AppOverride(label = label, icon = icon)
}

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
