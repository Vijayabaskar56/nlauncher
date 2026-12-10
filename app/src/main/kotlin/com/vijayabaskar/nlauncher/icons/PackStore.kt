package com.vijayabaskar.nlauncher.icons

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * Loads each pack once and shares the result between callers. Loads run in [scope], so a caller
 * that is cancelled stops waiting without cancelling the load for everyone else.
 */
internal class PackStore<T : Any>(
    private val scope: CoroutineScope,
    private val load: (packageName: String) -> T?,
) {
    private val lock = Any()
    private val loads = HashMap<String, Deferred<T?>>()

    /** The loaded pack, or null when it is missing, failed to load or changed while loading. */
    suspend fun get(packageName: String): T? {
        val pending = synchronized(lock) {
            loads.getOrPut(packageName) { scope.async { loadOrNull(packageName) } }
        }
        return try {
            pending.await()
        } catch (cancelled: CancellationException) {
            // The load was thrown away because the pack changed. Only a caller that was itself
            // cancelled should see the cancellation; every other caller falls back to no pack.
            currentCoroutineContext().ensureActive()
            null
        }
    }

    /** Forgets [packageName]'s load, so the next [get] reads the pack again. */
    fun invalidate(packageName: String) {
        synchronized(lock) { loads.remove(packageName) }?.cancel()
    }

    // A hostile pack can fail in any way; every failure must read as "no pack".
    private fun loadOrNull(packageName: String): T? = try {
        load(packageName)
    } catch (_: Exception) {
        null
    }
}
