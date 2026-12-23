package com.vijayabaskar.nlauncher.search

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProviderRunnerTest {
    private class FakeProvider(
        override val id: SearchProviderId,
        private val latencyMs: Long = 0,
        override val debounceMs: Long = 0,
        override val timeoutMs: Long = 1_000,
        private val answer: suspend (String) -> ProviderOutput<String> = { query -> ProviderOutput.Ranked(listOf("${id.name}:$query")) },
    ) : SearchProvider<String> {
        val queries = mutableListOf<String>()
        var cancelled = 0

        override suspend fun search(query: String): ProviderOutput<String> {
            queries += query
            try {
                delay(latencyMs)
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                cancelled++
                throw cancel
            }
            return answer(query)
        }
    }

    private fun ranked(vararg items: String): ProviderOutput<String> = ProviderOutput.Ranked(items.toList())

    @Test
    fun eachProviderIsShownAsSoonAsItAnswers() = runTest {
        val fast = FakeProvider(SearchProviderId.Contacts, latencyMs = 10)
        val slow = FakeProvider(SearchProviderId.Files, latencyMs = 100)
        val requests = MutableStateFlow(ProviderRequest("ma", listOf(fast, slow)))
        val seen = mutableListOf<Map<SearchProviderId, ProviderOutput<String>>>()

        val job = launch { providerAnswers(requests).collect { answers -> seen += answers.outputs } }
        advanceUntilIdle()
        job.cancel()

        assertEquals(
            listOf(
                emptyMap(),
                mapOf(SearchProviderId.Contacts to ranked("Contacts:ma")),
                mapOf(SearchProviderId.Contacts to ranked("Contacts:ma"), SearchProviderId.Files to ranked("Files:ma")),
            ),
            seen,
        )
    }

    @Test
    fun aNewQueryCancelsTheSearchStillRunningForTheOldOne() = runTest {
        val slow = FakeProvider(SearchProviderId.Files, latencyMs = 100)
        val requests = MutableStateFlow(ProviderRequest("m", listOf(slow)))
        val seen = mutableListOf<Map<SearchProviderId, ProviderOutput<String>>>()

        val job = launch { providerAnswers(requests).collect { answers -> seen += answers.outputs } }
        advanceTimeBy(50)
        requests.value = ProviderRequest("ma", listOf(slow))
        advanceUntilIdle()
        job.cancel()

        assertEquals(1, slow.cancelled)
        assertEquals(mapOf(SearchProviderId.Files to ranked("Files:ma")), seen.last())
        assertTrue(seen.none { answers -> answers[SearchProviderId.Files] == ranked("Files:m") })
    }

    @Test
    fun theLastAnswerStaysUntilTheNewOneArrivesSoSectionsDoNotFlicker() = runTest {
        val provider = FakeProvider(SearchProviderId.Contacts, latencyMs = 20)
        val requests = MutableStateFlow(ProviderRequest("ma", listOf(provider)))
        val seen = mutableListOf<Map<SearchProviderId, ProviderOutput<String>>>()

        val job = launch { providerAnswers(requests).collect { answers -> seen += answers.outputs } }
        advanceUntilIdle()
        requests.value = ProviderRequest("mar", listOf(provider))
        runCurrent()
        val whileTyping = seen.last()
        advanceUntilIdle()
        job.cancel()

        assertEquals(mapOf(SearchProviderId.Contacts to ranked("Contacts:ma")), whileTyping)
        assertEquals(mapOf(SearchProviderId.Contacts to ranked("Contacts:mar")), seen.last())
    }

    @Test
    fun anOnlineAnswerStaysOnlyWhileTheQueryExtendsTheOneItWasFetchedFor() = runTest {
        val online = FakeProvider(SearchProviderId.Wikipedia, latencyMs = 20, debounceMs = 300)
        val requests = MutableStateFlow(ProviderRequest("10 usd", listOf(online)))
        val seen = mutableListOf<Map<SearchProviderId, ProviderOutput<String>>>()

        val job = launch { providerAnswers(requests).collect { answers -> seen += answers.outputs } }
        advanceUntilIdle()
        requests.value = ProviderRequest("10 usd to", listOf(online))
        runCurrent()
        val stillTyping = seen.last()
        requests.value = ProviderRequest("clock", listOf(online))
        runCurrent()
        val diverged = seen.last()
        advanceUntilIdle()
        job.cancel()

        assertEquals(mapOf(SearchProviderId.Wikipedia to ranked("Wikipedia:10 usd")), stillTyping)
        assertEquals(emptyMap<SearchProviderId, ProviderOutput<String>>(), diverged)
        assertEquals(mapOf(SearchProviderId.Wikipedia to ranked("Wikipedia:clock")), seen.last())
    }

    @Test
    fun anOnlineAnswerGoesWhenTheQueryIsCutBack() = runTest {
        val online = FakeProvider(SearchProviderId.Websites, debounceMs = 300)
        val requests = MutableStateFlow(ProviderRequest("example.com", listOf(online)))
        val seen = mutableListOf<Map<SearchProviderId, ProviderOutput<String>>>()

        val job = launch { providerAnswers(requests).collect { answers -> seen += answers.outputs } }
        advanceUntilIdle()
        requests.value = ProviderRequest("example.co", listOf(online))
        runCurrent()
        val cutBack = seen.last()
        advanceUntilIdle()
        job.cancel()

        assertEquals(emptyMap<SearchProviderId, ProviderOutput<String>>(), cutBack)
    }

    @Test
    fun aLocalAnswerStaysUntilItsProviderAnswersTheNewQuery() = runTest {
        val local = FakeProvider(SearchProviderId.Contacts, latencyMs = 20)
        val requests = MutableStateFlow(ProviderRequest("ann", listOf(local)))
        val seen = mutableListOf<Map<SearchProviderId, ProviderOutput<String>>>()

        val job = launch { providerAnswers(requests).collect { answers -> seen += answers.outputs } }
        advanceUntilIdle()
        requests.value = ProviderRequest("bob", listOf(local))
        runCurrent()
        val beforeAnswer = seen.last()
        advanceUntilIdle()
        job.cancel()

        assertEquals(mapOf(SearchProviderId.Contacts to ranked("Contacts:ann")), beforeAnswer)
    }

    @Test
    fun aBlankQueryOrAProviderSwitchedOffClearsItsSection() = runTest {
        val contacts = FakeProvider(SearchProviderId.Contacts)
        val files = FakeProvider(SearchProviderId.Files)
        val requests = MutableStateFlow(ProviderRequest("ma", listOf(contacts, files)))
        val seen = mutableListOf<Map<SearchProviderId, ProviderOutput<String>>>()

        val job = launch { providerAnswers(requests).collect { answers -> seen += answers.outputs } }
        advanceUntilIdle()
        requests.value = ProviderRequest("ma", listOf(contacts))
        advanceUntilIdle()
        val afterSwitchOff = seen.last()
        requests.value = ProviderRequest(" ", listOf(contacts))
        advanceUntilIdle()
        job.cancel()

        assertEquals(setOf(SearchProviderId.Contacts), afterSwitchOff.keys)
        assertEquals(emptyMap<SearchProviderId, ProviderOutput<String>>(), seen.last())
        assertEquals(listOf("ma"), files.queries)
    }

    @Test
    fun anOnlineProviderWaitsForTypingToPauseBeforeItIsAsked() = runTest {
        val online = FakeProvider(SearchProviderId.Wikipedia, debounceMs = 300)
        val requests = MutableStateFlow(ProviderRequest("e", listOf(online)))

        val job = launch { providerAnswers(requests).collect { } }
        advanceTimeBy(100)
        requests.value = ProviderRequest("ei", listOf(online))
        advanceTimeBy(100)
        requests.value = ProviderRequest("eif", listOf(online))
        advanceUntilIdle()
        job.cancel()

        assertEquals(listOf("eif"), online.queries)
    }

    @Test
    fun aProviderThatThrowsOrTimesOutCostsOnlyItsOwnSection() = runTest {
        val broken = FakeProvider(SearchProviderId.Contacts) { error("provider failed") }
        val stuck = FakeProvider(SearchProviderId.Calendar, timeoutMs = 50) { awaitCancellation() }
        val fine = FakeProvider(SearchProviderId.Files)
        val requests = MutableStateFlow(ProviderRequest("ma", listOf(broken, stuck, fine)))

        val answers = CompletableDeferred<Map<SearchProviderId, ProviderOutput<String>>>()
        val job = launch { providerAnswers(requests).collect { latest -> if (latest.outputs.isNotEmpty()) answers.complete(latest.outputs) } }
        advanceUntilIdle()
        job.cancel()

        assertEquals(mapOf(SearchProviderId.Files to ranked("Files:ma")), answers.await())
    }

    @Test
    fun theSameQueryIsAskedAgainWhenTheCapsOrWhatIsReadableChange() = runTest {
        val asked = mutableListOf<ResultCaps>()
        val provider = object : SearchProvider<String> {
            override val id = SearchProviderId.Files
            override suspend fun search(query: String): ProviderOutput<String> = error("asked without caps")
            override suspend fun search(query: String, caps: ResultCaps): ProviderOutput<String> {
                asked += caps
                return ProviderOutput.empty()
            }
        }
        val requests = MutableStateFlow(ProviderRequest("ma", listOf(provider), readable = "some photos"))

        val job = launch { providerAnswers(requests).collect { } }
        advanceUntilIdle()
        requests.value = ProviderRequest("ma", listOf(provider), ResultCaps.Alone, readable = "some photos")
        advanceUntilIdle()
        requests.value = ProviderRequest("ma", listOf(provider), ResultCaps.Alone, readable = "every photo")
        advanceUntilIdle()
        job.cancel()

        assertEquals(listOf(ResultCaps.Mixed, ResultCaps.Alone, ResultCaps.Alone), asked)
    }

    @Test
    fun theFlowEndsWhenTheRequestsDo() = runTest {
        val provider = FakeProvider(SearchProviderId.Contacts)
        val requests = kotlinx.coroutines.flow.flowOf(ProviderRequest("ma", listOf(provider)))

        val all = providerAnswers(requests).toList()

        assertEquals(mapOf(SearchProviderId.Contacts to ranked("Contacts:ma")), all.last().outputs)
        assertEquals(mapOf(SearchProviderId.Contacts to "ma"), all.last().answeredFor)
    }
}
