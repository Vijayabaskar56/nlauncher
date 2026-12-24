package com.vijayabaskar.nlauncher.plugins

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import com.vijayabaskar.nlauncher.sdk.Ecosystem
import com.vijayabaskar.nlauncher.sdk.INlPlugin
import com.vijayabaskar.nlauncher.sdk.PluginItem
import com.vijayabaskar.nlauncher.sdk.PluginSearch
import com.vijayabaskar.nlauncher.system.attemptSystemCall
import com.vijayabaskar.nlauncher.system.systemCallOr
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * One sibling app's plugin service, bound at the first search and kept, not bound per keystroke.
 *
 * Whatever the sibling does, it costs its own rows and nothing else. A binder call cannot be
 * cancelled, so it runs on a thread of its own that a new keystroke does not wait for, one call at a
 * time. An app that has already kept Search waiting for [answerWaitMs] is not waited for again until
 * it answers. Every failure is an empty answer; nothing is logged, since a query is private.
 */
internal class PluginConnection(
    private val context: Context,
    private val component: ComponentName,
    private val answerWaitMs: Long = ANSWER_WAIT_MS,
    private val rebindAfterMs: Long = REBIND_AFTER_MS,
) : AutoCloseable {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val oneCall = Dispatchers.IO.limitedParallelism(1)

    /** Guarded by this object's lock. */
    private var binding: Binding? = null
    private var isClosed = false

    /** When the call the sibling is working on began; null while it has none. */
    @Volatile
    private var callingSince: Long? = null

    suspend fun search(query: String, limit: Int): List<PluginItem> {
        if (callingSince.isOverdue()) return emptyList()
        val answer = scope.async {
            val plugin = connectedPlugin() ?: return@async emptyList()
            withContext(oneCall) { call(plugin, query, limit) }
        }
        try {
            return withTimeoutOrNull(answerWaitMs) { answer.await() }.orEmpty()
        } finally {
            // Drops a call still waiting its turn, so only the latest query is asked.
            answer.cancel()
        }
    }

    private suspend fun connectedPlugin(): Plugin? {
        val current = boundOrNull() ?: return null
        current.plugin.value?.let { plugin -> return plugin }
        return if (current.waitingSince.isOverdue()) null else current.plugin.filterNotNull().first()
    }

    private fun call(plugin: Plugin, query: String, limit: Int): List<PluginItem> {
        callingSince = nowMs()
        return try {
            systemCallOr(emptyList()) {
                val version = plugin.version ?: plugin.service.apiVersion().also { version -> plugin.version = version }
                if (version < PluginSearch.SINCE_API_VERSION) return@systemCallOr emptyList()
                PluginSearch.capped(plugin.service.search(query, limit).orEmpty(), limit)
            }
        } finally {
            callingSince = null
        }
    }

    /** The binding in use, made now when there is none or the last has been without its service too long. */
    private fun boundOrNull(): Binding? = synchronized(this) {
        if (isClosed) return null
        binding?.let { current ->
            if (current.plugin.value != null || nowMs() - current.waitingSince < rebindAfterMs) return current
            unbind(current)
        }
        Binding().also { fresh ->
            binding = fresh
            // Refused or not found leaves it waiting, so the next try comes after rebindAfterMs.
            attemptSystemCall { context.bindService(Intent(Ecosystem.ACTION_PLUGIN).setComponent(component), fresh, Context.BIND_AUTO_CREATE) }
        }
    }

    private fun unbind(old: Binding) {
        synchronized(this) { if (binding === old) binding = null }
        // Android wants this even after a refused bind; it throws when there is nothing to undo.
        attemptSystemCall { context.unbindService(old) }
    }

    override fun close() {
        synchronized(this) {
            isClosed = true
            binding?.let(::unbind)
        }
        scope.cancel()
    }

    private fun Long?.isOverdue(): Boolean = this != null && nowMs() - this > answerWaitMs

    /** [version] is asked once, on the first call. */
    private class Plugin(val service: INlPlugin, var version: Int? = null)

    private inner class Binding : ServiceConnection {
        val plugin = MutableStateFlow<Plugin?>(null)

        @Volatile
        var waitingSince = nowMs()

        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            plugin.value = INlPlugin.Stub.asInterface(binder)?.let(::Plugin)
        }

        /** Its process died. Android starts it again and connects this same binding, unless it was force-stopped. */
        override fun onServiceDisconnected(name: ComponentName) {
            waitingSince = nowMs()
            plugin.value = null
        }

        /** The app was updated: this binding never connects again, so the next search makes another. */
        override fun onBindingDied(name: ComponentName) = unbind(this)
    }

    private companion object {
        /** Under the provider's own timeout, so a slow sibling counts as "found nothing" and Search settles. */
        const val ANSWER_WAIT_MS = 1_000L
        const val REBIND_AFTER_MS = 10_000L

        fun nowMs(): Long = System.nanoTime() / 1_000_000
    }
}
