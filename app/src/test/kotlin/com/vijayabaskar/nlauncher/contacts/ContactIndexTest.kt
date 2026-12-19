package com.vijayabaskar.nlauncher.contacts

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ContactIndexTest {
    private fun contact(name: String) = Contact(
        id = name.hashCode().toLong(),
        lookupKey = name,
        displayName = name,
        photoThumbnailUri = null,
        phones = emptyList(),
        emails = emptyList(),
        nicknames = emptyList(),
    )

    private val anna = contact("Anna")
    private val ben = contact("Ben")

    @Test
    fun `the address book is read once and kept for later keystrokes`() = runTest {
        var reads = 0
        val index = ContactIndex(backgroundScope, refreshDelayMs = 1_000) {
            reads++
            listOf(anna)
        }

        assertEquals(listOf(anna), index.contacts())
        assertEquals(listOf(anna), index.contacts())
        assertEquals(1, reads)
    }

    @Test
    fun `a keystroke that cancels its search does not cancel the read`() = runTest {
        val gate = CompletableDeferred<Unit>()
        var reads = 0
        val index = ContactIndex(backgroundScope, refreshDelayMs = 1_000) {
            reads++
            gate.await()
            listOf(anna)
        }

        val firstSearch = launch { index.contacts() }
        runCurrent()
        firstSearch.cancel()
        gate.complete(Unit)
        runCurrent()

        assertEquals(listOf(anna), index.contacts())
        assertEquals(1, reads)
    }

    @Test
    fun `a failed read is not kept, so the next search tries again`() = runTest {
        val answers = ArrayDeque(listOf(null, listOf(anna)))
        val index = ContactIndex(backgroundScope, refreshDelayMs = 1_000) { answers.removeFirst() }

        assertEquals(emptyList<Contact>(), index.contacts())
        assertEquals(listOf(anna), index.contacts())
    }

    @Test
    fun `a burst of changes reads the address book once, after a quiet spell`() = runTest {
        var reads = 0
        var stored = listOf(anna)
        val index = ContactIndex(backgroundScope, refreshDelayMs = 1_000) {
            reads++
            stored
        }
        index.contacts()

        stored = listOf(anna, ben)
        repeat(5) {
            index.invalidate()
            advanceTimeBy(500)
        }
        assertEquals("still debounced", 1, reads)
        assertEquals("the old index serves while it waits", listOf(anna), index.contacts())

        advanceTimeBy(600)
        runCurrent()
        assertEquals(2, reads)
        assertEquals(listOf(anna, ben), index.contacts())
    }

    @Test
    fun `an older read that finishes last does not replace a newer one`() = runTest {
        val first = CompletableDeferred<List<Contact>>()
        val second = CompletableDeferred<List<Contact>>()
        val reads = ArrayDeque(listOf(first, second))
        val index = ContactIndex(backgroundScope, refreshDelayMs = 1_000) { reads.removeFirst().await() }

        val firstSearch = async { index.contacts() }
        runCurrent()
        index.invalidate()
        advanceTimeBy(1_100)
        runCurrent()

        second.complete(listOf(anna, ben))
        runCurrent()
        first.complete(listOf(anna))
        runCurrent()

        assertEquals(listOf(anna), firstSearch.await())
        assertEquals(listOf(anna, ben), index.contacts())
    }

    @Test
    fun `a read that throws counts as failed`() = runTest {
        var calls = 0
        val index = ContactIndex(backgroundScope, refreshDelayMs = 1_000) {
            calls++
            if (calls == 1) throw IllegalStateException("provider fault")
            listOf(anna)
        }

        assertEquals(emptyList<Contact>(), index.contacts())
        assertEquals(listOf(anna), index.contacts())
    }
}
