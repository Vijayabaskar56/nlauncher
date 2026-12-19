package com.vijayabaskar.nlauncher.settings

import com.vijayabaskar.nlauncher.search.ResultKey
import com.vijayabaskar.nlauncher.search.ResultKind
import java.util.Locale

/**
 * Moves tags and favourites from the app-keyed fields older builds wrote ([LauncherSettings.appTags],
 * [LauncherSettings.favoriteApps]) into the result-keyed ones. The old fields are emptied as they
 * are moved, so running it again is a no-op and a favourite removed later cannot come back from
 * them. The reader still reads the old fields, so an older backup or settings file migrates on read.
 *
 * Hidden apps stay in [LauncherSettings.hiddenApps]: Home reads it, and only other kinds of result
 * are hidden by key.
 *
 * It also clears [LauncherSettings.holdsOldSnapshots]. The reader has already dropped what older
 * builds saved beyond a marked result's name; clearing the flag makes the store write the file
 * again, so a number or address does not wait on disk for the next edit.
 */
object TagMigration {
    fun migrate(settings: LauncherSettings): LauncherSettings {
        if (settings.appTags.isEmpty() && settings.favoriteApps.isEmpty()) {
            return if (settings.holdsOldSnapshots) settings.copy(holdsOldSnapshots = false) else settings
        }

        val tags = LinkedHashMap(settings.resultTags)
        for ((appId, appTags) in settings.appTags) {
            val key = appKey(appId) ?: continue
            val merged = mergeTags(tags[key].orEmpty(), appTags)
            if (merged.isNotEmpty()) tags[key] = merged
        }
        val favorites = (settings.favoriteResults + settings.favoriteApps.mapNotNull(::appKey)).distinct()
        return settings.copy(
            appTags = emptyMap(),
            favoriteApps = emptyList(),
            resultTags = tags,
            favoriteResults = favorites,
            holdsOldSnapshots = false,
        )
    }

    private fun appKey(appId: String): String? =
        appId.takeIf(String::isNotBlank)?.let { id -> ResultKey(ResultKind.App, id).serialized }

    /** [stored] then [added], trimmed, with no blanks and no tag twice in another case; the first spelling wins. */
    private fun mergeTags(stored: List<String>, added: List<String>): List<String> =
        (stored + added)
            .map(String::trim)
            .filter(String::isNotEmpty)
            .distinctBy { tag -> tag.lowercase(Locale.ROOT) }
}
