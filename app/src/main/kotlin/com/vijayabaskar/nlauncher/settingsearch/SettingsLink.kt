package com.vijayabaskar.nlauncher.settingsearch

import com.vijayabaskar.nlauncher.search.ResultKey
import com.vijayabaskar.nlauncher.search.ResultKind

private const val LINK_START = "nlauncher://settings/"

/** Every launcher slug starts with it; the link already says whose settings they are. */
private const val LAUNCHER_SLUG_PREFIX = "launcher-"

/**
 * The links that open a part of this launcher's settings, such as `nlauncher://settings/home-columns`.
 * They name the pages search offers, so a link and a search result lead to the same place.
 */
object SettingsLink {
    /** The entry of the launcher's own settings called [slug], or null when there is none. */
    fun entryFor(slug: String): CatalogEntry? =
        SettingsCatalogEntries.firstOrNull { entry -> entry.slug == slug && entry.target is SettingTarget.Launcher }

    fun linkTo(entry: CatalogEntry): String = LINK_START + entry.slug.removePrefix(LAUNCHER_SLUG_PREFIX)

    /**
     * The part of settings [link] opens, or null when it names none. Any app can send one, so it only
     * ever picks a page from the catalogue.
     */
    fun sectionOf(link: String?): LauncherSettingsSection? {
        if (link == null || !link.startsWith(LINK_START, ignoreCase = true)) return null
        val slug = link.substring(LINK_START.length).substringBefore('?').substringBefore('#').trimEnd('/')
        return (entryFor(LAUNCHER_SLUG_PREFIX + slug)?.target as? SettingTarget.Launcher)?.section
    }
}

/** The key the favourites and the usage history know this page by. */
val CatalogEntry.resultKey: String get() = ResultKey(ResultKind.Setting, id).serialized
