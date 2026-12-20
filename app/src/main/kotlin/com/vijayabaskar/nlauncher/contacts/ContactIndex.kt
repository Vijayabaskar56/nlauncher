package com.vijayabaskar.nlauncher.contacts

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** How long the address book must stay unchanged before it is read again; a sync writes in bursts. */
const val CONTACTS_REFRESH_DELAY_MS = 2_000L

/**
 * The address book held in memory, so a keystroke ranks contacts without reading them again.
 *
 * The first [contacts] call reads it with [read]; [invalidate] (the contacts changed) reads it
 * again once [refreshDelayMs] pass without another change, so a sync that writes a thousand rows
 * costs one read. Until then the old index answers. Reads run in [scope], not in the caller, so a
 * keystroke that cancels its search, or a search that times out, never cancels a read: a large
 * address book finishes loading while the user types. A read that fails (null or a throw) is not
 * kept, and the next search tries again.
 */
class ContactIndex(
    private val scope: CoroutineScope,
    private val refreshDelayMs: Long = CONTACTS_REFRESH_DELAY_MS,
    private val read: suspend () -> List<Contact>?,
) {
    private val lock = Any()

    @Volatile
    private var kept: List<Contact>? = null

    /** Of the reads that succeeded, the newest start; an older read that ends later is dropped. */
    private var keptGeneration = 0L
    private var startedGeneration = 0L
    private var pending: Deferred<List<Contact>?>? = null
    private var refresh: Job? = null

    /** Every contact, or none when the address book could not be read. */
    suspend fun contacts(): List<Contact> {
        kept?.let { contacts -> return contacts }
        val read = synchronized(lock) { pending ?: startRead() }
        return read.await().orEmpty()
    }

    /** The address book changed: read it again after a quiet spell. */
    fun invalidate() {
        synchronized(lock) {
            refresh?.cancel()
            refresh = scope.launch {
                delay(refreshDelayMs)
                synchronized(lock) { startRead() }.await()
            }
        }
    }

    /** Call holding [lock]. */
    private fun startRead(): Deferred<List<Contact>?> {
        val generation = ++startedGeneration
        val started = scope.async {
            val contacts = readOrNull()
            synchronized(lock) {
                if (contacts != null && generation > keptGeneration) {
                    kept = contacts
                    keptGeneration = generation
                }
            }
            contacts
        }
        pending = started
        started.invokeOnCompletion {
            synchronized(lock) { if (pending === started) pending = null }
        }
        return started
    }

    private suspend fun readOrNull(): List<Contact>? = try {
        read()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }
}
