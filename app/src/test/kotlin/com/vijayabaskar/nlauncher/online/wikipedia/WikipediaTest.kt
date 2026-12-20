package com.vijayabaskar.nlauncher.online.wikipedia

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
import java.util.Locale

class WikipediaTest {
    private val io = StandardTestDispatcher()

    private val fixture = javaClass.getResource("/online/wikipedia-query-kotlin.json")!!.readText()
    private val base = "https://en.wikipedia.org"

    // Parsing the captured response

    @Test
    fun readsEveryArticleInSearchRank() {
        val articles = parseWikipediaSearch(fixture, base)

        assertEquals(listOf("Kotlin", "Kotlin Island", "JetBrains"), articles.map(WikipediaArticle::title))
    }

    @Test
    fun readsTheDescriptionAndIntro() {
        val kotlin = parseWikipediaSearch(fixture, base).first()

        assertEquals("General-purpose programming language", kotlin.description)
        assertTrue(kotlin.extract, kotlin.extract.startsWith("Kotlin () is a cross-platform, statically typed"))
        assertTrue(kotlin.extract, kotlin.extract.endsWith("depends on the Java Class Library."))
    }

    @Test
    fun readsTheLeadImage() {
        val island = parseWikipediaSearch(fixture, base)[1]

        assertTrue(island.thumbnailUrl!!, island.thumbnailUrl!!.startsWith("https://thumb.wikimedia.org/wikipedia/commons/thumb/7/79/"))
    }

    @Test
    fun anArticleWithoutAnImageHasNone() {
        assertNull(parseWikipediaSearch(fixture, base)[2].thumbnailUrl)
    }

    @Test
    fun opensTheArticlesOwnAddress() {
        assertEquals("https://en.wikipedia.org/wiki/Kotlin_Island", parseWikipediaSearch(fixture, base)[1].url)
    }

    @Test
    fun withoutAnAddressBuildsOneFromTheTitle() {
        val json = """{"query":{"pages":[{"index":1,"title":"C++"},{"index":2,"title":"Help:Contents"},{"index":3,"title":"Zürich city"}]}}"""

        assertEquals(
            listOf(
                "https://en.wikipedia.org/wiki/C%2B%2B",
                "https://en.wikipedia.org/wiki/Help:Contents",
                "https://en.wikipedia.org/wiki/Z%C3%BCrich_city",
            ),
            parseWikipediaSearch(json, base).map(WikipediaArticle::url),
        )
    }

    @Test
    fun aProtocolRelativeImageBecomesHttpsAndHttpIsDropped() {
        val json = """{"query":{"pages":[
            {"index":1,"title":"A","thumbnail":{"source":"//upload.example.org/a.png"},"fullurl":"http://w.org/wiki/A"},
            {"index":2,"title":"B","thumbnail":{"source":"http://upload.example.org/b.png"}}
        ]}}"""

        val articles = parseWikipediaSearch(json, base)

        assertEquals("https://upload.example.org/a.png", articles[0].thumbnailUrl)
        assertEquals("https://en.wikipedia.org/wiki/A", articles[0].url)
        assertNull(articles[1].thumbnailUrl)
    }

    @Test
    fun skipsAPageWithoutATitleAndToleratesMissingFields() {
        val json = """{"query":{"pages":[{"index":1},{"title":"Only title","extra":1}]}}"""

        val articles = parseWikipediaSearch(json, base)

        assertEquals(listOf(WikipediaArticle("Only title", null, "", null, "https://en.wikipedia.org/wiki/Only_title")), articles)
    }

    @Test
    fun noMatchesAndMalformedJsonAreNoArticles() {
        assertEquals(emptyList<WikipediaArticle>(), parseWikipediaSearch("""{"batchcomplete":true}""", base))
        assertEquals(emptyList<WikipediaArticle>(), parseWikipediaSearch("{not json", base))
        assertEquals(emptyList<WikipediaArticle>(), parseWikipediaSearch("""{"error":{"code":"x"}}""", base))
        assertEquals(emptyList<WikipediaArticle>(), parseWikipediaSearch("", base))
    }

    // The wiki and the request

    @Test
    fun theWikiFollowsTheLocalesLanguage() {
        assertEquals("https://de.wikipedia.org", wikipediaBaseUrl(null, Locale.GERMANY))
        assertEquals("https://ja.wikipedia.org", wikipediaBaseUrl(null, Locale.JAPAN))
    }

    @Test
    fun oldLanguageCodesMapToWikipedias() {
        assertEquals("https://he.wikipedia.org", wikipediaBaseUrl(null, Locale.forLanguageTag("iw")))
        assertEquals("https://id.wikipedia.org", wikipediaBaseUrl(null, Locale.forLanguageTag("in")))
        assertEquals("https://no.wikipedia.org", wikipediaBaseUrl(null, Locale.forLanguageTag("nb")))
    }

    @Test
    fun aLocaleWithoutALanguageUsesEnglish() {
        assertEquals("https://en.wikipedia.org", wikipediaBaseUrl(null, Locale.ROOT))
    }

    @Test
    fun aValidCustomWikiWins() {
        assertEquals("https://wiki.example.org", wikipediaBaseUrl(" https://wiki.example.org/ ", Locale.GERMANY))
    }

    @Test
    fun anInvalidCustomWikiFallsBackToTheLocale() {
        listOf("http://wiki.example.org", "wiki.example.org", "https://user@wiki.example.org", "https://w.org/?q=1", "", "javascript:alert(1)")
            .forEach { custom -> assertEquals(custom, "https://de.wikipedia.org", wikipediaBaseUrl(custom, Locale.GERMANY)) }
    }

    @Test
    fun theSearchUrlEncodesTheQueryAndAsksForEveryField() {
        val url = wikipediaSearchUrl(base, " rock & roll ", 5)!!

        assertTrue(url, url.startsWith("https://en.wikipedia.org/w/api.php?action=query&format=json&formatversion=2"))
        assertTrue(url, "&gsrsearch=rock%20%26%20roll&" in url)
        assertTrue(url, "&gsrlimit=5&" in url)
        assertTrue(url, "&prop=extracts%7Cpageimages%7Cdescription%7Cinfo&" in url)
        assertTrue(url, "&pithumbsize=240&" in url)
    }

    @Test
    fun theLimitStaysInRange() {
        assertTrue(wikipediaSearchUrl(base, "kotlin", 50)!!.contains("&gsrlimit=10&"))
        assertTrue(wikipediaSearchUrl(base, "kotlin", 0)!!.contains("&gsrlimit=1&"))
    }

    @Test
    fun queriesUnderThreeCharactersSendNothing() {
        assertNull(wikipediaSearchUrl(base, "ko", 5))
        assertNull(wikipediaSearchUrl(base, "  k  ", 5))
    }

    // Source

    private val transport = FakeTransport { request -> FakeTransport.ok(request, fixture, "application/json; charset=utf-8") }
    private val client = OnlineHttpClient(transport, network = { true }, userAgent = "NLauncher/test", log = {}, ioDispatcher = io)

    @Test
    fun searchAsksTheWikiAndReturnsUpToTheLimit() = runTest(io) {
        val articles = WikipediaSource(client, baseUrl = { base }).search("kotlin", limit = 2)

        assertEquals(listOf("Kotlin", "Kotlin Island"), articles.map(WikipediaArticle::title))
        assertEquals(wikipediaSearchUrl(base, "kotlin", 2), transport.requests.single().url)
        assertEquals("application/json", transport.requests.single().headers["Accept"])
    }

    @Test
    fun aShortQuerySendsNothing() = runTest(io) {
        assertEquals(emptyList<WikipediaArticle>(), WikipediaSource(client, baseUrl = { base }).search("ko", 5))
        assertTrue(transport.requests.isEmpty())
    }

    @Test
    fun aFailureIsNoArticles() = runTest(io) {
        transport.respond = { throw IOException() }

        assertEquals(emptyList<WikipediaArticle>(), WikipediaSource(client, baseUrl = { base }).search("kotlin", 5))
    }

    @Test
    fun aTruncatedResponseIsNoArticles() = runTest(io) {
        transport.respond = { request -> TransportResponse(200, null, fixture.toByteArray(), request.url, truncated = true) }

        assertEquals(emptyList<WikipediaArticle>(), WikipediaSource(client, baseUrl = { base }).search("kotlin", 5))
    }

    @Test
    fun theSameQueryAgainIsAnsweredFromMemory() = runTest(io) {
        val source = WikipediaSource(client, baseUrl = { base })
        source.search("kotlin", 3)

        source.search("kotlin", 3)

        assertEquals(1, transport.requests.size)
    }

    @Test
    fun aTypedWikiAddressIsSavedWithoutItsTrailingSlash() {
        assertEquals("https://wiki.example.org", typedWikiBaseUrl(" https://wiki.example.org/ "))
    }

    @Test
    fun aTypedWikiHostGetsHttps() {
        assertEquals("https://wiki.example.org", typedWikiBaseUrl("wiki.example.org"))
    }

    @Test
    fun anEmptyWikiAddressMeansWikipedia() {
        assertEquals("", typedWikiBaseUrl("   "))
    }

    @Test
    fun aTypedWikiAddressThatIsNotHttpsIsRefused() {
        assertNull(typedWikiBaseUrl("http://wiki.example.org"))
        assertNull(typedWikiBaseUrl("ftp://wiki.example.org"))
        assertNull(typedWikiBaseUrl("https://"))
        assertNull(typedWikiBaseUrl("wiki example"))
    }
}
