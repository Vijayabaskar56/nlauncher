package com.vijayabaskar.nlauncher.ui

import com.vijayabaskar.nlauncher.settings.AppOverride
import com.vijayabaskar.nlauncher.settings.IconRef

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
