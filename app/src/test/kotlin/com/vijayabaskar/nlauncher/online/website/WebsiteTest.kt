package com.vijayabaskar.nlauncher.online.website

import com.vijayabaskar.nlauncher.online.http.FakeTransport
import com.vijayabaskar.nlauncher.online.http.OnlineHttpClient
import com.vijayabaskar.nlauncher.online.http.TransportResponse
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class WebsiteTest {
    private val io = StandardTestDispatcher()

    private fun fixture(name: String) = javaClass.getResource("/online/$name")!!.readText()

    private val fullHead = fixture("page-full-head.html")
    private val pageUrl = "https://example.com/start"

    // Head parsing

    @Test
    fun prefersOpenGraphTitleAndDescription() {
        val head = parsePageHead(fullHead, pageUrl)

        assertEquals("Example & Co", head.title)
        assertEquals("Open Graph description.", head.description)
        assertEquals("Example", head.siteName)
    }

    @Test
    fun resolvesTheShareImageAgainstThePage() {
        assertEquals("https://example.com/images/share.png", parsePageHead(fullHead, pageUrl).imageUrl)
    }

    @Test(timeout = 10_000)
    fun aPageWithOneHugeAttributeNameIsReadInTime() {
        val head = parsePageHead("<head><title>Odd</title><meta " + "a".repeat(64_000) + "></head>", pageUrl)

        assertEquals("Odd", head.title)
    }

    @Test
    fun picksTheLargestBitmapIcon() {
        assertEquals("https://example.com/apple-touch-icon.png", parsePageHead(fullHead, pageUrl).faviconUrl)
    }

    @Test
    fun fallsBackToTheTitleTagAndPlainDescription() {
        val html = """<head><title> Plain &mdash; title </title><meta name="description" content="Plain description"></head>"""

        val head = parsePageHead(html, pageUrl)

        assertEquals("Plain — title", head.title)
        assertEquals("Plain description", head.description)
        assertNull(head.imageUrl)
        assertNull(head.siteName)
    }

    @Test
    fun ignoresCommentsScriptsAndTheBody() {
        val html = """<head><!-- <title>Hidden</title> --><script>var t = "<title>Script</title>"</script></head><body><title>Body</title></body>"""

        assertNull(parsePageHead(html, pageUrl).title)
    }

    @Test
    fun readsUppercaseTagsAndUnquotedAttributes() {
        val head = parsePageHead(fixture("page-bare-head.html"), pageUrl)

        assertEquals("Bare page", head.title)
        assertEquals("Unquoted", head.description)
    }

    @Test
    fun withoutAnIconLinkUsesTheSitesFavicon() {
        assertEquals("https://example.com/favicon.ico", parsePageHead("<head><title>x</title></head>", pageUrl).faviconUrl)
    }

    @Test
    fun skipsSvgIcons() {
        val html = """<head><link rel="icon" href="/icon.svg"><link rel="shortcut icon" href="/f.ico"></head>"""

        assertEquals("https://example.com/f.ico", parsePageHead(html, pageUrl).faviconUrl)
    }

    @Test
    fun respectsABaseHref() {
        val html = """<head><base href="https://static.example.com/assets/"><meta property="og:image" content="share.png"></head>"""

        assertEquals("https://static.example.com/assets/share.png", parsePageHead(html, pageUrl).imageUrl)
    }

    @Test
    fun refusesANonWebImage() {
        val html = """<head><meta property="og:image" content="javascript:alert(1)"><meta name="twitter:image" content="data:image/png;base64,AA"></head>"""

        assertNull(parsePageHead(html, pageUrl).imageUrl)
    }

    @Test
    fun cutsALongTitle() {
        val html = "<head><title>${"a".repeat(500)}</title></head>"

        val title = parsePageHead(html, pageUrl).title!!

        assertEquals(200, title.length)
        assertTrue(title.endsWith("…"))
    }

    @Test
    fun readsAHeadCutMidway() {
        val cut = fullHead.substring(0, fullHead.indexOf("<link rel=\"icon\""))

        val head = parsePageHead(cut, pageUrl)

        assertEquals("Example & Co", head.title)
        assertEquals("https://example.com/favicon.ico", head.faviconUrl)
    }

    // Charset

    @Test
    fun theHeadersCharsetWins() {
        assertEquals(Charsets.ISO_8859_1, pageCharset("<meta charset=utf-8>".toByteArray(), "text/html; charset=ISO-8859-1"))
    }

    @Test
    fun aMetaCharsetIsSniffed() {
        assertEquals(Charsets.ISO_8859_1, pageCharset("<head><meta charset=\"iso-8859-1\">".toByteArray(), "text/html"))
        assertEquals(
            Charsets.ISO_8859_1,
            pageCharset("<meta http-equiv=\"Content-Type\" content=\"text/html; charset=ISO-8859-1\">".toByteArray(), null),
        )
    }

    @Test
    fun noCharsetMeansUtf8() {
        assertEquals(Charsets.UTF_8, pageCharset("<head></head>".toByteArray(), null))
        assertEquals(Charsets.UTF_8, pageCharset("<meta charset=\"bogus-9\">".toByteArray(), null))
    }

    // Which queries are fetched

    @Test
    fun aDomainIsPreviewedOverHttps() {
        assertEquals("https://example.com", previewUrlFor("example.com"))
        assertEquals("https://example.com/docs?x=1", previewUrlFor("https://example.com/docs?x=1"))
    }

    @Test
    fun plainHttpIsNotFetched() {
        assertNull(previewUrlFor("http://example.com"))
    }

    @Test
    fun localAddressesAreNotFetched() {
        listOf(
            "localhost:8080", "https://localhost", "192.168.1.1", "https://10.0.0.1/admin",
            "https://printer.local", "https://nas.lan", "https://router.home.arpa",
        ).forEach { query -> assertNull(query, previewUrlFor(query)) }
    }

    @Test
    fun aPublicHttpsPictureMayBeFetched() {
        assertTrue(isFetchableWebUrl("https://upload.wikimedia.org/a/b.jpg"))
        assertTrue(isFetchableWebUrl("https://example.com/favicon.ico"))
    }

    @Test
    fun aPictureOverPlainHttpOrOnTheLocalNetworkIsNotFetched() {
        listOf(
            "http://example.com/favicon.ico",
            "https://localhost/icon.png",
            "https://192.168.1.1/icon.png",
            "https://[::1]/icon.png",
            "https://printer.local/icon.png",
            "https://router.lan./icon.png",
            "ftp://example.com/icon.png",
            "not a url",
        ).forEach { url -> assertEquals(url, false, isFetchableWebUrl(url)) }
    }

    @Test
    fun aSearchIsNotFetched() {
        assertNull(previewUrlFor("kotlin coroutines"))
        assertNull(previewUrlFor("chrome"))
        assertNull(previewUrlFor(""))
    }

    // Source

    private val transport = FakeTransport { request -> FakeTransport.ok(request, fullHead, "text/html; charset=utf-8") }
    private val source = WebsiteSource(OnlineHttpClient(transport, network = { true }, userAgent = "NLauncher/test", log = {}, ioDispatcher = io))

    @Test
    fun searchFetchesTheHeadAndAsksForAtMost64Kb() = runTest(io) {
        val preview = source.search("example.com")!!

        assertEquals("Example & Co", preview.title)
        assertEquals("https://example.com", preview.url)
        assertEquals(64 * 1024, transport.requests.single().maxBytes)
        assertEquals("https://example.com", transport.requests.single().url)
    }

    @Test
    fun thePreviewOpensTheAddressRedirectedTo() = runTest(io) {
        transport.respond = { request ->
            TransportResponse(200, "text/html", fullHead.toByteArray(), "https://www.example.com/en/", truncated = false)
        }

        val preview = source.search("example.com")!!

        assertEquals("https://www.example.com/en/", preview.url)
        assertEquals("https://www.example.com/images/share.png", preview.imageUrl)
    }

    @Test
    fun aCutPageStillPreviews() = runTest(io) {
        transport.respond = { request ->
            TransportResponse(200, "text/html", fullHead.toByteArray(), request.url, truncated = true)
        }

        assertEquals("Example & Co", source.search("example.com")?.title)
    }

    @Test
    fun somethingOtherThanHtmlIsNoPreview() = runTest(io) {
        transport.respond = { request -> FakeTransport.ok(request, "%PDF-1.7", "application/pdf") }

        assertNull(source.search("example.com/file"))
    }

    @Test
    fun aPageThatSaysNothingIsNoPreview() = runTest(io) {
        transport.respond = { request -> FakeTransport.ok(request, "<html><body>hi</body></html>", "text/html") }

        assertNull(source.search("example.com"))
    }

    @Test
    fun aFailureIsNoPreview() = runTest(io) {
        transport.respond = { throw IOException() }

        assertNull(source.search("example.com"))
    }

    @Test
    fun aQueryThatIsNoAddressSendsNothing() = runTest(io) {
        assertNull(source.search("weather today"))
        assertTrue(transport.requests.isEmpty())
    }

    @Test
    fun readsALatin1Page() = runTest(io) {
        val html = "<head><title>Caf\u00e9</title></head>"
        transport.respond = { request ->
            TransportResponse(200, "text/html; charset=ISO-8859-1", html.toByteArray(Charsets.ISO_8859_1), request.url, truncated = false)
        }

        assertEquals("Café", source.search("example.com")?.title)
    }
}
