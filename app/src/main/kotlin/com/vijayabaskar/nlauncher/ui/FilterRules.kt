package com.vijayabaskar.nlauncher.ui

import com.vijayabaskar.nlauncher.search.ResultFilter
import com.vijayabaskar.nlauncher.search.SearchFilters
import com.vijayabaskar.nlauncher.search.filter

/**
 * The filter [result] falls under. Null for the access row: it speaks for several sources, and a
 * source filtered out is never asked, so the row only lists sources that show.
 */
fun resultFilterOf(result: LauncherResult): ResultFilter? = when (result) {
    is AppResult -> ResultFilter.Apps
    is ShortcutResult -> ResultFilter.Shortcuts
    is SettingResult -> ResultFilter.Settings
    is CommandResult -> ResultFilter.Actions
    is ProviderResult -> result.key.kind.filter
    is AccessResult -> null
}

/**
 * [sections] with only the rows [filters] show, row by row, since one section can mix kinds (the
 * matches hold apps, settings and tagged contacts; favourites hold any kind). A section left empty
 * goes. The list is returned as is while every kind shows.
 */
fun filteredSections(sections: List<ResultSection>, filters: SearchFilters): List<ResultSection> {
    if (filters.shown.size == ResultFilter.entries.size) return sections
    return sections.mapNotNull { section ->
        val kept = section.results.filter { result -> resultFilterOf(result)?.let(filters::allows) ?: true }
        when {
            kept.isEmpty() -> null
            kept.size == section.results.size -> section
            else -> section.copy(results = kept)
        }
    }
}
