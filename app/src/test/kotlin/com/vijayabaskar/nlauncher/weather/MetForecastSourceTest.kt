package com.vijayabaskar.nlauncher.weather

import com.vijayabaskar.nlauncher.online.http.FakeTransport
import com.vijayabaskar.nlauncher.online.http.OnlineHttpClient
import com.vijayabaskar.nlauncher.online.http.TestClock
import com.vijayabaskar.nlauncher.online.http.TransportRequest
import com.vijayabaskar.nlauncher.online.http.TransportResponse
import com.vijayabaskar.nlauncher.online.http.userAgentFor
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.Duration
import java.time.Instant

class MetForecastSourceTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val io = StandardTestDispatcher()
    private val clock = TestClock(Instant.parse("2026-12-20T10:00:00Z"))
    private val body = javaClass.getResource("/weather/met-compact-london.json")!!.readText()
    private val london = WeatherCell.of(51.51, -0.13)
    private var online = true
    private val transport = FakeTransport { request -> forecastResponse(request) }
    private val storeFile by lazy { File(folder.root, "weather/forecast.json") }

    private fun forecastResponse(
        request: TransportRequest,
        expires: String = "Sun, 20 Dec 2026 10:45:00 GMT",
        date: String = "Sun, 20 Dec 2026 10:00:00 GMT",
    ) = TransportResponse(
        200,
        "application/json",
        body.toByteArray(),
        request.url,
        truncated = false,
        headers = mapOf("expires" to expires, "date" to date, "last-modified" to "Sun, 20 Dec 2026 09:58:00 GMT"),
    )

    private fun source() = MetForecastSource(
        http = OnlineHttpClient(
            transport = transport,
            network = { online },
            userAgent = userAgentFor("1.0"),
            now = { clock.instant },
            log = {},
            ioDispatcher = io,
        ),
        store = WeatherStore(storeFile),
        now = { clock.instant },
        ioDispatcher = io,
    )

    @Test
    fun theFirstRefreshFetchesTheCellNamingTheProjectAndKeepsTheBody() = runTest(io) {
        val stored = source().refresh(london).stored!!

        val sent = transport.requests.single()
        assertEquals(metForecastUrl(london), sent.url)
        assertEquals("NLauncher/1.0 (+$PROJECT_URL)", sent.headers["User-Agent"])
        assertNull(sent.headers["If-Modified-Since"])
        assertEquals(london, stored.cell)
        assertEquals(clock.instant, stored.fetchedAt)
        assertEquals("Sun, 20 Dec 2026 09:58:00 GMT", stored.lastModified)
        assertEquals(89, stored.forecast()!!.points.size)
    }

    @Test
    fun theNextRequestWaitsForExpiresMeasuredAgainstTheServersClock() = runTest(io) {
        // The server's clock runs 10 minutes ahead of the phone's; only the 45 minutes between Date and Expires count.
        transport.respond = { request ->
            forecastResponse(request, expires = "Sun, 20 Dec 2026 10:55:00 GMT", date = "Sun, 20 Dec 2026 10:10:00 GMT")
        }

        val stored = source().refresh(london).stored!!

        assertEquals(clock.instant + Duration.ofMinutes(45), stored.refreshAt)
    }

    @Test
    fun neverSoonerThanThirtyMinutesNorLaterThanSixHours() = runTest(io) {
        transport.respond = { request -> forecastResponse(request, expires = "Sun, 20 Dec 2026 10:05:00 GMT") }
        assertEquals(clock.instant + Duration.ofMinutes(30), source().refresh(london).stored!!.refreshAt)

        clock.advance(Duration.ofHours(1))
        transport.respond = { request -> forecastResponse(request, expires = "Mon, 21 Dec 2026 10:00:00 GMT", date = "Sun, 20 Dec 2026 11:00:00 GMT") }
        assertEquals(clock.instant + Duration.ofHours(6), source().refresh(london).stored!!.refreshAt)
    }

    @Test
    fun withoutExpiresItWaitsTheMinimum() = runTest(io) {
        transport.respond = { request -> TransportResponse(200, "application/json", body.toByteArray(), request.url, truncated = false) }

        assertEquals(clock.instant + Duration.ofMinutes(30), source().refresh(london).stored!!.refreshAt)
    }

    @Test
    fun beforeItExpiresNothingIsSent() = runTest(io) {
        val weather = source()
        weather.refresh(london)
        clock.advance(Duration.ofMinutes(44))

        val outcome = weather.refresh(london)

        assertEquals(1, transport.requests.size)
        assertEquals(RefreshOutcome.Kind.Current, outcome.kind)
    }

    @Test
    fun afterItExpiresItAsksWhetherTheForecastChanged() = runTest(io) {
        val weather = source()
        weather.refresh(london)
        clock.advance(Duration.ofMinutes(46))
        transport.respond = { request ->
            TransportResponse(304, null, ByteArray(0), request.url, truncated = false, headers = mapOf("expires" to "Sun, 20 Dec 2026 11:30:00 GMT", "date" to "Sun, 20 Dec 2026 10:46:00 GMT"))
        }

        val outcome = weather.refresh(london)

        assertEquals("Sun, 20 Dec 2026 09:58:00 GMT", transport.requests.last().headers["If-Modified-Since"])
        assertEquals(RefreshOutcome.Kind.Updated, outcome.kind)
        val stored = outcome.stored!!
        assertEquals(clock.instant, stored.fetchedAt)
        assertEquals(clock.instant + Duration.ofMinutes(44), stored.refreshAt)
        assertEquals(89, stored.forecast()!!.points.size)
    }

    @Test
    fun anotherCellIsFetchedWholeAndReplacesTheLastOne() = runTest(io) {
        val weather = source()
        weather.refresh(london)
        val paris = WeatherCell.of(48.86, 2.35)

        val stored = weather.refresh(paris).stored!!

        assertNull(transport.requests.last().headers["If-Modified-Since"])
        assertEquals(paris, stored.cell)
        assertEquals(paris, WeatherStore(storeFile).read()!!.cell)
    }

    @Test
    fun offlineKeepsTheLastForecastAndSaysTheRefreshFailed() = runTest(io) {
        val weather = source()
        weather.refresh(london)
        clock.advance(Duration.ofHours(2))
        online = false

        val outcome = weather.refresh(london)

        assertEquals(RefreshOutcome.Kind.Failed, outcome.kind)
        assertEquals(Instant.parse("2026-12-20T10:00:00Z"), outcome.stored!!.fetchedAt)
        assertEquals(1, transport.requests.size)
    }

    @Test
    fun aFailedRefreshWaitsBeforeTryingAgainUnlessForced() = runTest(io) {
        val weather = source()
        online = false
        weather.refresh(london)
        online = true
        clock.advance(Duration.ofMinutes(4))

        assertEquals(RefreshOutcome.Kind.Failed, weather.refresh(london).kind)
        assertTrue(transport.requests.isEmpty())

        assertEquals(RefreshOutcome.Kind.Updated, weather.refresh(london, force = true).kind)
        assertEquals(1, transport.requests.size)
    }

    @Test
    fun aPageThatIsNotAForecastNeverReplacesTheGoodOne() = runTest(io) {
        val weather = source()
        weather.refresh(london)
        clock.advance(Duration.ofHours(1))
        transport.respond = { request -> FakeTransport.ok(request, "<html>Sign in to the Wi-Fi</html>", "text/html") }

        val outcome = weather.refresh(london)

        assertEquals(RefreshOutcome.Kind.Failed, outcome.kind)
        assertEquals(89, outcome.stored!!.forecast()!!.points.size)
    }

    @Test
    fun theLastForecastOutlivesTheProcess() = runTest(io) {
        source().refresh(london)

        val restarted = source()

        assertEquals(london, restarted.load()!!.cell)
        assertEquals(RefreshOutcome.Kind.Current, restarted.refresh(london).kind)
        assertEquals(1, transport.requests.size)
    }

    @Test
    fun anUnreadableFileReadsAsNothing() {
        storeFile.parentFile!!.mkdirs()
        storeFile.writeText("{not json")

        assertNull(WeatherStore(storeFile).read())
    }

    @Test
    fun httpDatesParseAndJunkIsIgnored() {
        assertEquals(Instant.parse("2026-12-20T10:45:00Z"), parseHttpDate("Sun, 20 Dec 2026 10:45:00 GMT"))
        assertNull(parseHttpDate("0"))
        assertNull(parseHttpDate(null))
    }
}
