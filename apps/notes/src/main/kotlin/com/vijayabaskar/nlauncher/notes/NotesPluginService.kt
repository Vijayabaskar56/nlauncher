package com.vijayabaskar.nlauncher.notes

import android.app.Service
import android.content.Intent
import android.os.IBinder
import com.vijayabaskar.nlauncher.sdk.Ecosystem
import com.vijayabaskar.nlauncher.sdk.INlPlugin
import com.vijayabaskar.nlauncher.sdk.PluginItem
import com.vijayabaskar.nlauncher.sdk.PluginSearch
import com.vijayabaskar.nlauncher.sdk.pluginItem
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/** What the launcher binds to search the notes. The manifest lets only our own apps in. */
class NotesPluginService : Service() {
    override fun onBind(intent: Intent): IBinder = NotesPlugin(NoteStore.getInstance(this))
}

internal class NotesPlugin(private val store: NoteStore) : INlPlugin.Stub() {
    override fun apiVersion(): Int = Ecosystem.API_VERSION

    /** Runs on a binder thread, which may wait for the file. */
    override fun search(query: String, limit: Int): List<PluginItem> {
        val matches = searchNotes(runBlocking { store.notes.first() }, query, limit.coerceIn(0, PluginSearch.MAX_ITEMS))
        return PluginSearch.capped(
            matches.map { (note, snippet) -> pluginItem(PluginSearch.KIND_NOTE, note.id, note.title, snippet) },
        )
    }
}
