package com.vijayabaskar.nlauncher.online.http

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException
import java.net.SocketTimeoutException
import java.time.Duration

class OnlineHttpClientTest {
    private val io = StandardTestDispatcher()

    @get:Rule
    val folder = TemporaryFolder()

    private val transport = FakeTransport()
    private val clock = TestClock()
    private var online = true
    private val logged = mutableListOf<String>()

    private fun client(diskCache: DiskCache? = null, memoryCache: MemoryCache = MemoryCache(1024 * 1024)) = OnlineHttpClient(
        transport = transport,
        network = { online },
        userAgent = userAgentFor("1.2.3"),
        memoryCache = memoryCache,
        diskCache = diskCache,
        now = { clock.instant },
        log = { message -> logged += message },
        ioDispatcher = io,
    )

    private fun get(ttl: Duration = Duration.ofMinutes(10), disk: Boolean = false, stale: Boolean = false, maxBytes: Int = DEFAULT_MAX_BYTES) =
        HttpGet("https://example.com/a", cacheTtl = ttl, maxBytes = maxBytes, useDiskCache = disk, staleWhenUnavailable = stale)

    // Request shape

    @Test
    fun sendsTheUserAgentGzipAndTimeouts() = runTest(io) {
        client().get(HttpGet("https://example.com/a", Duration.ofMinutes(1), maxBytes = 1000, accept = "application/json"))

        val sent = transport.requests.single()
        assertEquals("NLauncher/1.2.3", sent.headers["User-Agent"])
        assertEquals("gzip", sent.headers["Accept-Encoding"])
        assertEquals("application/json", sent.headers["Accept"])
        assertEquals(3_000, sent.connectTimeoutMillis)
        assertEquals(5_000, sent.readTimeoutMillis)
        assertEquals(1000, sent.maxBytes)
    }

    @Test
    fun userAgentNamesOnlyTheAppAndVersion() {
        assertEquals("NLauncher/0.1.0", userAgentFor("0.1.0"))
    }

    @Test
    fun returnsTheBodyAndItsType() = runTest(io) {
        transport.respond = { request -> FakeTransport.ok(request, "héllo", "text/plain; charset=utf-8") }

        val body = client().get(get())!!

        assertEquals("héllo", body.text())
        assertEquals("https://example.com/a", body.finalUrl)
        assertEquals(clock.instant, body.fetchedAt)
        assertFalse(body.isStale)
    }

    // Failures

    @Test
    fun aStatusOutside2xxIsNull() = runTest(io) {
        transport.respond = { request -> FakeTransport.status(request, 503) }

        assertNull(client().get(get()))
        assertEquals(listOf("Request failed: HTTP 503"), logged)
    }

    @Test
    fun aTransportFailureIsNullAndLogsOnlyTheClass() = runTest(io) {
        transport.respond = { throw IOException("https://example.com/secret-query") }

        assertNull(client().get(get()))
        assertEquals(listOf("Request failed: java.io.IOException"), logged)
    }

    @Test
    fun aSocketTimeoutIsNull() = runTest(io) {
        transport.respond = { throw SocketTimeoutException("Read timed out") }

        assertNull(client().get(get()))
    }

    @Test
    fun aRefusedPermissionIsNull() = runTest(io) {
        transport.respond = { throw SecurityException("Permission denied (missing INTERNET permission?)") }

        assertNull(client().get(get()))
    }

    @Test
    fun aRequestPastTheTotalTimeoutIsNull() = runTest(io) {
        transport.respond = { request ->
            delay(TOTAL_TIMEOUT_MILLIS + 1)
            FakeTransport.ok(request, "late")
        }

        assertNull(client().get(get()))
    }

    @Test
    fun aRequestJustInsideTheTotalTimeoutAnswers() = runTest(io) {
        transport.respond = { request ->
            delay(TOTAL_TIMEOUT_MILLIS - 1)
            FakeTransport.ok(request, "in time")
        }

        assertEquals("in time", client().get(get())?.text())
    }

    @Test
    fun anInvalidBodyIsAFailureAndIsNotCached() = runTest(io) {
        transport.respond = { request -> FakeTransport.ok(request, "portal") }
        val client = client()
        val request = HttpGet("https://example.com/a", Duration.ofMinutes(10), isValid = { body -> body.text() == "real" })

        assertNull(client.get(request))
        assertNull(client.get(request))
        assertEquals(2, transport.requests.size)
        assertEquals("Request failed: invalid body", logged.first())
    }

    @Test
    fun anInvalidBodyFallsBackToStale() = runTest(io) {
        val client = client()
        val request = HttpGet("https://example.com/a", Duration.ofMinutes(10), staleWhenUnavailable = true, isValid = { body -> body.text() != "portal" })
        client.get(request)
        clock.advance(Duration.ofHours(1))
        transport.respond = { sent -> FakeTransport.ok(sent, "portal") }

        val body = client.get(request)!!

        assertEquals("body", body.text())
        assertTrue(body.isStale)
    }

    // Offline

    @Test
    fun offlineSendsNothing() = runTest(io) {
        online = false

        assertNull(client().get(get()))
        assertTrue(transport.requests.isEmpty())
    }

    @Test
    fun aNetworkCheckThatThrowsStillTriesTheRequest() = runTest(io) {
        val client = OnlineHttpClient(
            transport = transport,
            network = { throw SecurityException("no ACCESS_NETWORK_STATE") },
            userAgent = "NLauncher/1",
            log = {},
            ioDispatcher = io,
        )

        assertEquals("body", client.get(get())?.text())
    }

    // Memory cache

    @Test
    fun aFreshMemoryEntryAnswersWithoutARequest() = runTest(io) {
        val client = client()
        client.get(get())
        clock.advance(Duration.ofMinutes(9))

        assertEquals("body", client.get(get())?.text())
        assertEquals(1, transport.requests.size)
    }

    @Test
    fun anExpiredMemoryEntryIsFetchedAgain() = runTest(io) {
        val client = client()
        client.get(get())
        clock.advance(Duration.ofMinutes(10))

        client.get(get())

        assertEquals(2, transport.requests.size)
    }

    @Test
    fun eachReadAppliesItsOwnTtl() = runTest(io) {
        val client = client()
        client.get(get(ttl = Duration.ofHours(1)))
        clock.advance(Duration.ofMinutes(5))

        client.get(get(ttl = Duration.ofMinutes(1)))

        assertEquals(2, transport.requests.size)
    }

    @Test
    fun aDifferentCapIsADifferentEntry() = runTest(io) {
        val client = client()
        client.get(get(maxBytes = 64))

        client.get(get(maxBytes = 1024))

        assertEquals(2, transport.requests.size)
    }

    @Test
    fun theMemoryCacheDropsTheLeastRecentlyUsedPastItsSize() {
        val cache = MemoryCache(maxBytes = 10)
        val entry = { text: String -> CachedResponse(text.toByteArray(), null, "u", clock.instant) }
        cache.put("a", entry("aaaa"))
        cache.put("b", entry("bbbb"))
        cache.get("a")

        cache.put("c", entry("cccc"))

        assertEquals("aaaa", cache.get("a")?.body?.decodeToString())
        assertNull(cache.get("b"))
        assertEquals("cccc", cache.get("c")?.body?.decodeToString())
    }

    @Test
    fun theMemoryCacheSkipsABodyLargerThanItself() {
        val cache = MemoryCache(maxBytes = 3)

        cache.put("a", CachedResponse("abcd".toByteArray(), null, "u", clock.instant))

        assertNull(cache.get("a"))
    }

    // Disk cache

    @Test
    fun aFreshDiskEntryOutlivesTheProcess() = runTest(io) {
        val directory = folder.newFolder("online")
        client(DiskCache(directory, 1024 * 1024)).get(get(disk = true))

        val restarted = client(DiskCache(directory, 1024 * 1024))
        clock.advance(Duration.ofMinutes(5))

        assertEquals("body", restarted.get(get(disk = true))?.text())
        assertEquals(1, transport.requests.size)
    }

    @Test
    fun aDamagedFileOnDiskReadsAsMissing() {
        val directory = folder.newFolder("online")
        val cache = DiskCache(directory, 1024 * 1024)
        cache.put("key", CachedResponse("body".toByteArray(), null, "https://example.com/a", clock.instant))
        val file = directory.listFiles()!!.single()
        val bytes = file.readBytes()
        // The body's length sits just before the body; claim two billion bytes.
        byteArrayOf(0x7F, -1, -1, -1).copyInto(bytes, bytes.size - 8)
        file.writeBytes(bytes)

        assertNull(cache.get("key"))
    }

    @Test
    fun theDiskIsUsedOnlyWhenTheRequestAsks() = runTest(io) {
        val directory = folder.newFolder("online")
        client(DiskCache(directory, 1024 * 1024)).get(get(disk = false))

        assertTrue(directory.listFiles().orEmpty().isEmpty())
    }

    @Test
    fun diskFileNamesHoldNoAddress() = runTest(io) {
        val directory = folder.newFolder("online")
        client(DiskCache(directory, 1024 * 1024)).get(get(disk = true))

        val name = directory.listFiles()!!.single().name
        assertFalse(name.contains("example"))
        assertTrue(name.matches(Regex("[0-9a-f]{64}")))
    }

    @Test
    fun anExpiredDiskEntryIsKeptForStaleUse() = runTest(io) {
        val directory = folder.newFolder("online")
        client(DiskCache(directory, 1024 * 1024)).get(get(disk = true, stale = true))
        clock.advance(Duration.ofDays(3))
        online = false

        val body = client(DiskCache(directory, 1024 * 1024)).get(get(disk = true, stale = true))!!

        assertEquals("body", body.text())
        assertTrue(body.isStale)
    }

    @Test
    fun aFailedRefreshServesStaleWhenAllowed() = runTest(io) {
        val client = client(DiskCache(folder.newFolder("online"), 1024 * 1024))
        client.get(get(disk = true, stale = true))
        clock.advance(Duration.ofHours(1))
        transport.respond = { throw IOException() }

        val body = client.get(get(disk = true, stale = true))!!

        assertTrue(body.isStale)
        assertEquals(2, transport.requests.size)
    }

    @Test
    fun aFailedRefreshIsNullWhenStaleIsNotAllowed() = runTest(io) {
        val client = client()
        client.get(get())
        clock.advance(Duration.ofHours(1))
        transport.respond = { throw IOException() }

        assertNull(client.get(get()))
    }

    @Test
    fun theDiskCacheDropsTheOldestPastItsSize() {
        val directory = folder.newFolder("online")
        val cache = DiskCache(directory, maxBytes = 300)
        val entry = CachedResponse(ByteArray(100), null, "u", clock.instant)
        cache.put("a", entry)
        directory.listFiles()!!.single().setLastModified(1_000)
        cache.put("b", entry)
        directory.listFiles()!!.first { file -> file.lastModified() != 1_000L }.setLastModified(2_000)

        cache.put("c", entry)

        assertNull(cache.get("a"))
        assertTrue(cache.get("b") != null)
        assertTrue(cache.get("c") != null)
    }

    @Test
    fun aCorruptDiskEntryReadsAsMissing() {
        val directory = folder.newFolder("online")
        val cache = DiskCache(directory, 1024)
        cache.put("a", CachedResponse("x".toByteArray(), "text/plain", "u", clock.instant))
        directory.listFiles()!!.single().writeBytes(byteArrayOf(1, 2, 3))

        assertNull(cache.get("a"))
    }

    @Test
    fun aDiskEntryKeepsEveryField() {
        val cache = DiskCache(folder.newFolder("online"), 1024)
        cache.put("a", CachedResponse("x".toByteArray(), "text/html", "https://b", clock.instant, truncated = true))

        val read = cache.get("a")!!

        assertEquals("x", read.body.decodeToString())
        assertEquals("text/html", read.contentType)
        assertEquals("https://b", read.finalUrl)
        assertEquals(clock.instant, read.fetchedAt)
        assertTrue(read.truncated)
    }

    // Cancellation

    @Test
    fun cancellingTheCallerCancelsTheTransport() = runTest(io) {
        val started = CompletableDeferred<Unit>()
        val cancelled = CompletableDeferred<Unit>()
        transport.respond = {
            started.complete(Unit)
            try {
                awaitCancellation()
            } finally {
                cancelled.complete(Unit)
            }
        }

        val job = launch { client().get(get()) }
        started.await()
        job.cancel()
        runCurrent()

        assertTrue(cancelled.isCompleted)
        assertTrue(job.isCancelled)
    }

    @Test
    fun aDisconnectFailureAfterCancelEndsAsCancelledNotLogged() = runTest(io) {
        val started = CompletableDeferred<Unit>()
        transport.respond = {
            started.complete(Unit)
            try {
                awaitCancellation()
            } finally {
                @Suppress("ThrowFromFinallyBlock")
                throw IOException("Socket closed")
            }
        }

        val job = launch { client().get(get()) }
        started.await()
        job.cancel()
        advanceTimeBy(1)

        assertTrue(job.isCancelled)
        assertTrue(logged.isEmpty())
    }

    // Conditional requests, for a source that keeps its own store

    private fun conditional(ifModifiedSince: String? = null, isValid: (HttpBody) -> Boolean = { true }) = HttpConditionalGet(
        url = "https://example.com/forecast",
        ifModifiedSince = ifModifiedSince,
        userAgentContact = "https://example.com/project",
        isValid = isValid,
    )

    @Test
    fun aConditionalGetNamesTheContactAndTheLastModifiedTime() = runTest(io) {
        client().getConditional(conditional(ifModifiedSince = "Sun, 20 Dec 2026 09:58:00 GMT"))

        val sent = transport.requests.single()
        assertEquals("NLauncher/1.2.3 (+https://example.com/project)", sent.headers["User-Agent"])
        assertEquals("Sun, 20 Dec 2026 09:58:00 GMT", sent.headers["If-Modified-Since"])
        assertEquals("gzip", sent.headers["Accept-Encoding"])
    }

    @Test
    fun aConditionalGetWithoutAContactSendsTheSharedUserAgent() = runTest(io) {
        client().getConditional(HttpConditionalGet("https://example.com/forecast"))

        val sent = transport.requests.single()
        assertEquals("NLauncher/1.2.3", sent.headers["User-Agent"])
        assertNull(sent.headers["If-Modified-Since"])
    }

    @Test
    fun aConditionalGetReturnsTheBodyHeadersAndTime() = runTest(io) {
        transport.respond = { request ->
            TransportResponse(200, "application/json", "{}".toByteArray(), request.url, truncated = false, headers = mapOf("expires" to "later"))
        }

        val response = client().getConditional(conditional())!!

        assertEquals(200, response.statusCode)
        assertEquals("{}", response.body.text())
        assertEquals("later", response.headers["expires"])
        assertEquals(clock.instant, response.body.fetchedAt)
        assertFalse(response.notModified)
    }

    @Test
    fun notModifiedIsAnAnswerNotAFailure() = runTest(io) {
        transport.respond = { request ->
            TransportResponse(304, null, ByteArray(0), request.url, truncated = false, headers = mapOf("expires" to "later"))
        }

        val response = client().getConditional(conditional(ifModifiedSince = "Sun, 20 Dec 2026 09:58:00 GMT"))!!

        assertTrue(response.notModified)
        assertEquals("later", response.headers["expires"])
        assertTrue(logged.isEmpty())
    }

    @Test
    fun aConditionalGetNeverUsesOrFillsTheCaches() = runTest(io) {
        val memory = MemoryCache(1024 * 1024)
        val http = client(memoryCache = memory)

        http.getConditional(conditional())
        http.getConditional(conditional())

        assertEquals(2, transport.requests.size)
        assertNull(memory.get("$DEFAULT_MAX_BYTES https://example.com/forecast"))
    }

    @Test
    fun aConditionalGetSendsNothingOffline() = runTest(io) {
        online = false

        assertNull(client().getConditional(conditional()))
        assertTrue(transport.requests.isEmpty())
    }

    @Test
    fun aConditionalGetFailsOnAnErrorStatusOrAnInvalidBody() = runTest(io) {
        transport.respond = { request -> FakeTransport.status(request, 503) }
        assertNull(client().getConditional(conditional()))

        transport.respond = { request -> FakeTransport.ok(request, "<html>portal</html>") }
        assertNull(client().getConditional(conditional(isValid = { body -> body.text().startsWith("{") })))
        assertEquals(listOf("Request failed: HTTP 503", "Request failed: invalid body"), logged)
    }
}
