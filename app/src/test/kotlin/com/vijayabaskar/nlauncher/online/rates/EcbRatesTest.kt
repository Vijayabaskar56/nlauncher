package com.vijayabaskar.nlauncher.online.rates

import com.vijayabaskar.nlauncher.commands.convertCurrency
import com.vijayabaskar.nlauncher.online.http.DiskCache
import com.vijayabaskar.nlauncher.online.http.FakeTransport
import com.vijayabaskar.nlauncher.online.http.OnlineHttpClient
import com.vijayabaskar.nlauncher.online.http.TestClock
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException
import java.math.BigDecimal
import java.time.Duration
import java.time.LocalDate

class EcbRatesTest {
    private val io = StandardTestDispatcher()

    @get:Rule
    val folder = TemporaryFolder()

    private val feed = javaClass.getResource("/online/ecb-daily.xml")!!.readText()

    // Parsing

    @Test
    fun readsTheDateAndEveryRate() {
        val rates = parseEcbRates(feed)!!

        assertEquals(LocalDate.of(2026, 12, 18), rates.date)
        assertEquals(BigDecimal("1.0704"), rates.perEuro["USD"])
        assertEquals(BigDecimal("172.87"), rates.perEuro["JPY"])
        assertEquals(BigDecimal("18.9676"), rates.perEuro["ZAR"])
        // 29 published currencies plus the euro.
        assertEquals(30, rates.perEuro.size)
    }

    @Test
    fun acceptsEitherQuoteAndAnyAttributeOrder() {
        val xml = """<Cube><Cube time="2026-01-02"><Cube rate="1.1" currency="USD"/></Cube></Cube>"""

        assertEquals(BigDecimal("1.1"), parseEcbRates(xml)?.perEuro?.get("USD"))
    }

    @Test
    fun takesOnlyTheNewestDayOfAHistoryFeed() {
        val xml = """
            <Cube>
              <Cube time='2026-01-03'><Cube currency='USD' rate='1.2'/></Cube>
              <Cube time='2026-01-02'><Cube currency='USD' rate='1.1'/><Cube currency='GBP' rate='0.8'/></Cube>
            </Cube>
        """.trimIndent()

        val rates = parseEcbRates(xml)!!

        assertEquals(LocalDate.of(2026, 1, 3), rates.date)
        assertEquals(BigDecimal("1.2"), rates.perEuro["USD"])
        assertNull(rates.perEuro["GBP"])
    }

    @Test
    fun skipsMalformedRates() {
        val xml = """<Cube time='2026-01-02'><Cube currency='USD' rate='abc'/><Cube currency='usd' rate='1'/><Cube currency='GBP' rate='0.8'/></Cube>"""

        assertEquals(setOf("EUR", "GBP"), parseEcbRates(xml)!!.perEuro.keys)
    }

    @Test
    fun somethingElseIsNull() {
        assertNull(parseEcbRates("<html><body>Maintenance</body></html>"))
        assertNull(parseEcbRates("<Cube time='2026-01-02'></Cube>"))
        assertNull(parseEcbRates("<Cube time='yesterday'><Cube currency='USD' rate='1'/></Cube>"))
        assertNull(parseEcbRates(""))
    }

    @Test
    fun theFixtureConvertsEndToEnd() {
        val conversion = convertCurrency("10 usd to eur", parseEcbRates(feed), "INR")!!

        assertEquals("9.34 EUR", conversion.answer)
        assertEquals(LocalDate.of(2026, 12, 18), conversion.rateDate)
    }

    // Source

    private val transport = FakeTransport { request -> FakeTransport.ok(request, feed, "text/xml") }
    private val clock = TestClock()
    private var online = true

    private fun source(directory: java.io.File) = EcbRatesSource(
        OnlineHttpClient(
            transport = transport,
            network = { online },
            userAgent = "NLauncher/test",
            diskCache = DiskCache(directory, 1024 * 1024),
            now = { clock.instant },
            log = {},
            ioDispatcher = io,
        ),
    )

    @Test
    fun startsEmptyAndRefreshFillsIt() = runTest(io) {
        val source = source(folder.newFolder())
        assertNull(source.rates.value)

        val rates = source.refresh()

        assertEquals(LocalDate.of(2026, 12, 18), rates?.date)
        assertEquals(rates, source.rates.value)
        assertEquals(ECB_DAILY_RATES_URL, transport.requests.single().url)
    }

    @Test
    fun asksTheNetworkAtMostEveryTwelveHours() = runTest(io) {
        val directory = folder.newFolder()
        source(directory).refresh()
        clock.advance(Duration.ofHours(11))

        // A new process reads the disk instead of asking again.
        source(directory).refresh()
        assertEquals(1, transport.requests.size)

        clock.advance(Duration.ofHours(1))
        source(directory).refresh()
        assertEquals(2, transport.requests.size)
    }

    @Test
    fun offlineUsesTheLastFetchHoweverOld() = runTest(io) {
        val directory = folder.newFolder()
        source(directory).refresh()
        clock.advance(Duration.ofDays(10))
        online = false

        val rates = source(directory).refresh()

        assertEquals(LocalDate.of(2026, 12, 18), rates?.date)
    }

    @Test
    fun aFailedFetchKeepsTheRatesAlreadyLoaded() = runTest(io) {
        val source = source(folder.newFolder())
        source.refresh()
        clock.advance(Duration.ofDays(1))
        transport.respond = { request -> FakeTransport.ok(request, "<html>oops</html>", "text/html") }

        val rates = source.refresh()

        assertEquals(LocalDate.of(2026, 12, 18), rates?.date)
    }

    @Test
    fun aWrongBodyNeverReplacesTheFeedOnDisk() = runTest(io) {
        val directory = folder.newFolder()
        source(directory).refresh()
        clock.advance(Duration.ofDays(1))
        transport.respond = { request -> FakeTransport.ok(request, "<html>captive portal</html>", "text/html") }
        source(directory).refresh()
        online = false

        val rates = source(directory).refresh()

        assertEquals(LocalDate.of(2026, 12, 18), rates?.date)
    }

    @Test
    fun noFeedEverFetchedIsNull() = runTest(io) {
        transport.respond = { throw IOException() }

        assertNull(source(folder.newFolder()).refresh())
    }

    @Test
    fun theFeedIsKeptOnDisk() = runTest(io) {
        val directory = folder.newFolder()

        source(directory).refresh()

        assertTrue(directory.listFiles().orEmpty().isNotEmpty())
    }
}
