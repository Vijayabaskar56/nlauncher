package com.vijayabaskar.nlauncher.ui.tags

import com.vijayabaskar.nlauncher.search.ResultKey
import com.vijayabaskar.nlauncher.search.ResultKind
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import com.vijayabaskar.nlauncher.settings.SavedResult
import com.vijayabaskar.nlauncher.settings.TagEntry
import com.vijayabaskar.nlauncher.ui.cleanTags
import java.util.Locale

// Tags, favourites and hiding, keyed by `ResultKey.serialized`. A tag is one tag whatever its case,
// as search treats it; the spelling stored first is the one shown.

/**
 * Every tag in the user's order: the stored list, then tags found only on items, alphabetically.
 * A tag only on items comes from before the list existed, such as one migrated from an older
 * build, and stays pinned so its chip does not vanish. A tag made now enters the list unpinned.
 */
fun LauncherSettings.effectiveTags(): List<TagEntry> {
    val known = tagList.mapTo(HashSet()) { entry -> entry.name.lowercase(Locale.ROOT) }
    val onItemsOnly = resultTags.values.asSequence()
        .flatten()
        .filter { tag -> known.add(tag.lowercase(Locale.ROOT)) }
        .sortedWith(String.CASE_INSENSITIVE_ORDER)
        .map { tag -> TagEntry(tag) }
        .toList()
    return tagList + onItemsOnly
}

/** The keys tagged [tag], in the order they were first tagged. */
fun LauncherSettings.taggedKeys(tag: String): List<String> =
    resultTags.filterValues { tags -> tags.any { value -> value.equals(tag, ignoreCase = true) } }.keys.toList()

/**
 * [name] added at the end of the list, unpinned and with nothing tagged; its page has the pin.
 * Unchanged when it is blank or exists in any case.
 */
fun LauncherSettings.withNewTag(name: String): LauncherSettings {
    val cleaned = cleanTags(listOf(name)).firstOrNull() ?: return this
    if (spellingOf(cleaned) != null) return this
    return copy(tagList = tagList + TagEntry(cleaned, pinned = false))
}

/** The other tag that renaming [from] to [to] would merge it into; null when the name is free or its own. */
fun List<TagEntry>.mergeTarget(from: String, to: String): TagEntry? = firstOrNull { entry ->
    entry.name.equals(to.trim(), ignoreCase = true) && !entry.name.equals(from, ignoreCase = true)
}

/**
 * [from] renamed [to] on every item and in the list, where it keeps its place. A name another tag
 * already has merges the two under that tag's spelling; see [mergeTarget].
 */
fun LauncherSettings.withTagRenamed(from: String, to: String): LauncherSettings {
    val cleaned = cleanTags(listOf(to)).firstOrNull() ?: return this
    if (cleaned == from) return this
    val other = effectiveTags().mergeTarget(from, cleaned)
    val newName = other?.name ?: cleaned
    val list = if (other != null) {
        tagList.filterNot { entry -> entry.name.equals(from, ignoreCase = true) }
    } else {
        tagList.map { entry -> if (entry.name.equals(from, ignoreCase = true)) entry.copy(name = newName) else entry }
    }
    val items = resultTags.mapValues { (_, tags) ->
        cleanTags(tags.map { tag -> if (tag.equals(from, ignoreCase = true)) newName else tag })
    }
    return copy(tagList = list, resultTags = items)
}

/** [name] gone from the list and from every item; an item left with no tag is untagged. */
fun LauncherSettings.withoutTag(name: String): LauncherSettings = copy(
    tagList = tagList.filterNot { entry -> entry.name.equals(name, ignoreCase = true) },
    resultTags = resultTags
        .mapValues { (_, tags) -> tags.filterNot { tag -> tag.equals(name, ignoreCase = true) } }
        .filterValues { tags -> tags.isNotEmpty() },
)

/** [name] moved [offset] places through [effectiveTags], which is then stored whole so the order holds. */
fun LauncherSettings.withTagMoved(name: String, offset: Int): LauncherSettings {
    val tags = effectiveTags()
    val from = tags.indexOfFirst { entry -> entry.name.equals(name, ignoreCase = true) }
    if (from < 0) return this
    val to = (from + offset).coerceIn(0, tags.lastIndex)
    if (to == from && tags == tagList) return this
    val reordered = tags.toMutableList().apply { add(to, removeAt(from)) }
    return copy(tagList = reordered)
}

/** Whether [name] shows as a chip on the empty Search screen. */
fun LauncherSettings.withTagPinned(name: String, pinned: Boolean): LauncherSettings {
    val spelling = spellingOf(name) ?: return this
    val list = if (tagList.any { entry -> entry.name == spelling }) {
        tagList.map { entry -> if (entry.name == spelling) entry.copy(pinned = pinned) else entry }
    } else {
        tagList + TagEntry(spelling, pinned)
    }
    return copy(tagList = list)
}

/** [tag] added to each of [items], keeping their other tags. A [SavedResult] given for a key is stored with it. */
fun LauncherSettings.withItemsTagged(tag: String, items: Map<String, SavedResult?>): LauncherSettings {
    val name = spellingOf(tag) ?: cleanTags(listOf(tag)).firstOrNull() ?: return this
    val tags = LinkedHashMap(resultTags)
    for (key in items.keys) tags[key] = cleanTags(tags[key].orEmpty() + name)
    return withNewTagsListed(listOf(name)).copy(resultTags = tags, savedResults = savedResults + items.savedOnly())
}

/** [key] no longer tagged [tag]; untagged when that was its last. */
fun LauncherSettings.withoutItemInTag(tag: String, key: String): LauncherSettings {
    val remaining = resultTags[key].orEmpty().filterNot { value -> value.equals(tag, ignoreCase = true) }
    return copy(resultTags = if (remaining.isEmpty()) resultTags - key else resultTags + (key to remaining))
}

/**
 * [key] tagged [tag] again after [withoutItemInTag], back under [after], or first when that is null.
 * An item with another tag never lost its place. [saved] is what was stored for the item, which goes
 * with its last mark; [tag] is the entry as it was, since one only on items goes with its last item.
 */
fun LauncherSettings.withItemTaggedAfter(tag: TagEntry, key: String, after: String?, saved: SavedResult?): LauncherSettings {
    val listed = if (spellingOf(tag.name) == null) copy(tagList = tagList + tag) else this
    val tagged = listed.withItemsTagged(tag.name, mapOf(key to saved))
    if (key in resultTags || (after != null && after !in resultTags)) return tagged
    val order = resultTags.keys.toList().withPlacedAfter(key, after)
    return tagged.copy(resultTags = order.associateWith(tagged.resultTags::getValue))
}

/** [key]'s tags replaced with [tags], cleaned; an empty list untags it. */
fun LauncherSettings.withItemTags(key: String, tags: List<String>, saved: SavedResult?): LauncherSettings {
    val cleaned = cleanTags(tags)
    if (cleaned.isEmpty()) return copy(resultTags = resultTags - key)
    return withNewTagsListed(cleaned).copy(resultTags = resultTags + (key to cleaned), savedResults = savedResults.with(key, saved))
}

fun LauncherSettings.tagsOf(key: String): List<String> = resultTags[key].orEmpty()

/** The apps' tags, keyed by `InstalledApp.id`, for screens that list apps only. */
fun LauncherSettings.appTagsById(): Map<String, List<String>> =
    resultTags.mapNotNull { (serialized, tags) ->
        ResultKey.parse(serialized)?.takeIf { key -> key.kind == ResultKind.App }?.let { key -> key.value to tags }
    }.toMap()

fun LauncherSettings.isFavorite(key: String): Boolean = key in favoriteResults

/** [key] starred at the end of the favourites, or unstarred. A starred key keeps its place. */
fun LauncherSettings.withFavorite(key: String, isFavorite: Boolean, saved: SavedResult?): LauncherSettings = when {
    !isFavorite -> copy(favoriteResults = favoriteResults - key)
    key in favoriteResults -> copy(savedResults = savedResults.with(key, saved))
    else -> copy(favoriteResults = favoriteResults + key, savedResults = savedResults.with(key, saved))
}

/**
 * [key] right after [after] in the favourites, or first when that is null: a dragged row, or a
 * removed one put back. With [after] gone, a favourite keeps its place and a removed one goes last.
 * A removed one needs its [saved] back too: what is stored for an item goes with its last mark.
 */
fun LauncherSettings.withFavoritePlacedAfter(key: String, after: String?, saved: SavedResult? = null): LauncherSettings {
    if (after != null && after !in favoriteResults) return withFavorite(key, isFavorite = true, saved = saved)
    return copy(favoriteResults = (favoriteResults - key).withPlacedAfter(key, after), savedResults = savedResults.with(key, saved))
}

/** An app is hidden by its id, which Home reads too; every other kind by its key. */
fun LauncherSettings.isHidden(key: ResultKey): Boolean =
    if (key.kind == ResultKind.App) key.value in hiddenApps else key.serialized in hiddenResults

fun LauncherSettings.withHidden(key: ResultKey, isHidden: Boolean, saved: SavedResult?): LauncherSettings = when {
    key.kind == ResultKind.App -> copy(hiddenApps = if (isHidden) hiddenApps + key.value else hiddenApps - key.value)
    isHidden -> copy(hiddenResults = hiddenResults + key.serialized, savedResults = savedResults.with(key.serialized, saved))
    else -> copy(hiddenResults = hiddenResults - key.serialized)
}

/** Each of [names] no tag has yet, added to the end of the list unpinned, as [withNewTag] adds one. */
private fun LauncherSettings.withNewTagsListed(names: List<String>): LauncherSettings {
    val known = effectiveTags().mapTo(HashSet()) { entry -> entry.name.lowercase(Locale.ROOT) }
    val added = names.filter { name -> known.add(name.lowercase(Locale.ROOT)) }.map { name -> TagEntry(name, pinned = false) }
    return if (added.isEmpty()) this else copy(tagList = tagList + added)
}

/** The spelling [name] already has, in the list or on an item; null when no tag has it. */
private fun LauncherSettings.spellingOf(name: String): String? {
    val trimmed = name.trim()
    return effectiveTags().firstOrNull { entry -> entry.name.equals(trimmed, ignoreCase = true) }?.name
}

/** This list with [key] added right after [after], or first when that is null. */
private fun List<String>.withPlacedAfter(key: String, after: String?): List<String> {
    val at = if (after == null) 0 else indexOf(after) + 1
    return take(at) + key + drop(at)
}

private fun Map<String, SavedResult>.with(key: String, saved: SavedResult?): Map<String, SavedResult> =
    if (saved == null) this else this + (key to saved)

private fun Map<String, SavedResult?>.savedOnly(): Map<String, SavedResult> =
    entries.mapNotNull { (key, saved) -> saved?.let { key to it } }.toMap()
