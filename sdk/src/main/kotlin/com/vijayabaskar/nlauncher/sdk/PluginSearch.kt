package com.vijayabaskar.nlauncher.sdk

/**
 * The limits of [INlPlugin.search]. Binder shares about 1 MB between all of a process's calls, so an
 * answer stays far below it whatever the app stores: at most [MAX_ITEMS] items of short text.
 */
object PluginSearch {
    /** The [Ecosystem.API_VERSION] that added [INlPlugin.search]; call it on nothing older. */
    const val SINCE_API_VERSION = 2

    /** The [PluginItem.kind] of a note. */
    const val KIND_NOTE = "note"

    const val MAX_ITEMS = 20

    /** Nothing useful is longer; the launcher does not ask for a longer query. */
    const val MAX_QUERY_LENGTH = 200
    const val MAX_ID_LENGTH = 100
    const val MAX_TITLE_LENGTH = 120
    const val MAX_SNIPPET_LENGTH = 160

    /**
     * [items] cut to the limits. The app applies it before it answers, and the launcher again to what
     * arrives. An item whose id is missing or too long is left out, since a cut id opens nothing.
     */
    fun capped(items: List<PluginItem>, limit: Int = MAX_ITEMS): List<PluginItem> = items.asSequence()
        .filter { item -> item.kind != null && item.title != null && item.id.orEmpty().length in 1..MAX_ID_LENGTH }
        .take(limit.coerceIn(0, MAX_ITEMS))
        .map { item -> pluginItem(item.kind, item.id, item.title.take(MAX_TITLE_LENGTH), item.snippet?.take(MAX_SNIPPET_LENGTH)) }
        .toList()
}

/** The generated [PluginItem] has no constructor that takes values. */
fun pluginItem(kind: String, id: String, title: String, snippet: String? = null): PluginItem = PluginItem().also { item ->
    item.kind = kind
    item.id = id
    item.title = title
    item.snippet = snippet
}
