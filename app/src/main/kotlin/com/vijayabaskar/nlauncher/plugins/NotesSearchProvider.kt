package com.vijayabaskar.nlauncher.plugins

import android.content.ComponentName
import android.content.Context
import com.vijayabaskar.nlauncher.notes.NoteStore
import com.vijayabaskar.nlauncher.notes.searchNotes
import com.vijayabaskar.nlauncher.notes.title
import com.vijayabaskar.nlauncher.sdk.PluginSearch
import com.vijayabaskar.nlauncher.search.ProviderOutput
import com.vijayabaskar.nlauncher.search.ResultCaps
import com.vijayabaskar.nlauncher.search.SearchProvider
import com.vijayabaskar.nlauncher.search.SearchProviderId
import com.vijayabaskar.nlauncher.ui.LauncherResult
import com.vijayabaskar.nlauncher.ui.NoteResult
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first

/**
 * The launcher's own notes, and those of any sibling app on this phone that keeps some, each ranked by
 * whoever holds them. [own] gives the launcher's.
 */
internal class NotesSearchProvider(
    private val plugins: () -> List<ComponentName>,
    private val connect: (ComponentName) -> PluginConnection,
    private val own: suspend (query: String) -> List<NoteResult> = { emptyList() },
) : SearchProvider<LauncherResult>, AutoCloseable {
    constructor(context: Context) : this(
        plugins = { SiblingApps.getInstance(context).installed.value.plugins },
        connect = { component -> PluginConnection(context, component) },
        own = { query ->
            searchNotes(NoteStore.getInstance(context).notes.first(), query, PluginSearch.MAX_ITEMS)
                .map { (note, snippet) -> NoteResult(context.packageName, note.id, note.title, snippet) }
        },
    )

    override val id = SearchProviderId.Notes
    private val connections = HashMap<ComponentName, PluginConnection>()

    override suspend fun search(query: String): ProviderOutput<LauncherResult> = search(query, ResultCaps.Mixed)

    override suspend fun search(query: String, caps: ResultCaps): ProviderOutput<LauncherResult> {
        if (query.length > PluginSearch.MAX_QUERY_LENGTH) return ProviderOutput.empty()
        val notes = own(query) + coroutineScope {
            currentConnections().map { (component, connection) ->
                async {
                    connection.search(query, PluginSearch.MAX_ITEMS)
                        .filter { item -> item.kind == PluginSearch.KIND_NOTE }
                        .map { item -> NoteResult(component.packageName, item.id, item.title, item.snippet) }
                }
            }.awaitAll().flatten()
        }
        return ProviderOutput.Ranked(notes.take(caps.notes), total = notes.size)
    }

    /** One connection per installed plugin; one to an app that has gone is closed. */
    private fun currentConnections(): Map<ComponentName, PluginConnection> = synchronized(connections) {
        val installed = plugins()
        (connections.keys - installed.toSet()).forEach { gone -> connections.remove(gone)?.close() }
        installed.associateWith { component -> connections.getOrPut(component) { connect(component) } }
    }

    override fun close() = synchronized(connections) {
        connections.values.forEach(PluginConnection::close)
        connections.clear()
    }
}
