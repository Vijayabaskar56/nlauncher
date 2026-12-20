package com.vijayabaskar.nlauncher.online.places

import com.vijayabaskar.nlauncher.online.http.FakeTransport
import com.vijayabaskar.nlauncher.online.http.OnlineHttpClient
import com.vijayabaskar.nlauncher.weather.PROJECT_URL
import kotlinx.coroutines.async
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlacesSourceTest {
    private val io = StandardTestDispatcher()
    private val fixture = javaClass.getResource("/online/overpass-cafe.json")!!.readText()
    private val transport = FakeTransport { request -> FakeTransport.ok(request, fixture, "application/json") }
    private val client = OnlineHttpClient(transport, network = { true }, userAgent = "NLauncher/test", log = {}, ioDispatcher = io)
    private val origin = PlaceOrigin(51.51, -0.13)

    private fun TestScope.source(): PlacesSource = PlacesSource(
        http = client,
        spacing = RequestSpacing(minIntervalMs = 1_000, nowMs = { currentTime }),
        cache = PlacesCache(ttlMs = 30 * 60_000L, maxEntries = 4, nowMs = { currentTime }),
    )

    @Test
    fun findsPlacesNearTheOrigin() = runTest(io) {
        val places = source().search("cafe", origin, language = "en")!!

        assertEquals("Caffè Nero", places.first().name)
        assertEquals(overpassUrl("cafe", origin), transport.requests.single().url)
    }

    @Test
    fun namesTheProjectInTheUserAgent() = runTest(io) {
        source().search("cafe", origin, language = "en")

        assertEquals("NLauncher/test (+$PROJECT_URL)", transport.requests.single().headers["User-Agent"])
    }

    @Test
    fun theSameSearchInTheSameCellIsAnsweredFromMemory() = runTest(io) {
        val source = source()
        source.search("cafe", origin, language = "en")
        val again = source.search("cafe", origin, language = "en")

        assertEquals(1, transport.requests.size)
        assertEquals("Caffè Nero", again!!.first().name)
    }

    @Test
    fun anotherCellAsksAgain() = runTest(io) {
        val source = source()
        source.search("cafe", origin, language = "en")
        source.search("cafe", PlaceOrigin(48.86, 2.35), language = "en")

        assertEquals(2, transport.requests.size)
    }

    @Test
    fun aFailureIsNotRemembered() = runTest(io) {
        transport.respond = { request -> FakeTransport.status(request, 429) }
        val source = source()

        assertNull(source.search("cafe", origin, language = "en"))
        transport.respond = { request -> FakeTransport.ok(request, fixture, "application/json") }
        advanceUntilIdle()
        assertEquals("Caffè Nero", source.search("cafe", origin, language = "en")!!.first().name)
    }

    @Test
    fun aServerRemarkIsAFailure() = runTest(io) {
        transport.respond = { request -> FakeTransport.ok(request, """{"elements":[],"remark":"runtime error"}""", "application/json") }

        assertNull(source().search("cafe", origin, language = "en"))
    }

    @Test
    fun requestsAreSentAtMostOncePerSecond() = runTest(io) {
        val source = source()
        val sentAt = mutableListOf<Long>()
        transport.respond = { request ->
            sentAt += currentTime
            FakeTransport.ok(request, fixture, "application/json")
        }

        val first = async { source.search("cafe", origin, language = "en") }
        val second = async { source.search("caff", origin, language = "en") }
        val third = async { source.search("caffe", origin, language = "en") }
        first.await()
        second.await()
        third.await()

        assertEquals(3, sentAt.size)
        assertTrue(sentAt.toString(), sentAt.zipWithNext().all { (earlier, later) -> later - earlier >= 1_000 })
    }

    @Test
    fun aShortQuerySendsNothing() = runTest(io) {
        assertEquals(emptyList<NearbyPlace>(), source().search("ca", origin, language = "en"))
        assertTrue(transport.requests.isEmpty())
    }

    // The memory cache on its own

    @Test
    fun cacheEntriesExpire() {
        var now = 0L
        val cache = PlacesCache(ttlMs = 1_000, maxEntries = 4, nowMs = { now })
        cache.put("a", emptyList())

        now = 999
        assertEquals(emptyList<NearbyPlace>(), cache.get("a"))
        now = 1_000
        assertNull(cache.get("a"))
    }

    @Test
    fun cacheDropsTheLeastRecentlyUsed() {
        val cache = PlacesCache(ttlMs = 1_000, maxEntries = 2, nowMs = { 0L })
        cache.put("a", emptyList())
        cache.put("b", emptyList())
        cache.get("a")
        cache.put("c", emptyList())

        assertNull(cache.get("b"))
        assertEquals(emptyList<NearbyPlace>(), cache.get("a"))
    }
}
