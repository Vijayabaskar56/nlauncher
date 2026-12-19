package com.vijayabaskar.nlauncher.online.wikipedia

import com.vijayabaskar.nlauncher.online.http.FakeTransport
import com.vijayabaskar.nlauncher.online.http.OnlineHttpClient
import com.vijayabaskar.nlauncher.online.http.TransportResponse
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.util.Locale

class WikipediaTest {
    private val fixture = javaClass.getResource("/online/wikipedia-search-kotlin.json")!!.readText()
    private val base = "https://en.wikipedia.org"

    // Parsing the captured response

    @Test
    fun readsEveryArticle() {
        val articles = parseWikipediaSearch(fixture, base)

        assertEquals(listOf("Kotlin", "Kotlin Island", "JetBrains"), articles.map(WikipediaArticle::title))
    }

    @Test
    fun readsTheDescriptionAndPlainExtract() {
        val kotlin = parseWikipediaSearch(fixture, base).first()

        assertEquals("General-purpose programming language", kotlin.description)
        assertTrue(kotlin.extract, kotlin.extract.startsWith("Kotlin (/ˈkɒtlɪn/) is a cross-platform"))
        assertTrue(kotlin.extract, '<' !in kotlin.extract)
    }

    @Test
    fun decodesReferencesInTheExtract() {
        val jetBrains = parseWikipediaSearch(fixture, base)[2]

        assertTrue(jetBrains.extract, jetBrains.extract.startsWith("Studio, Google's official IDE"))
    }

    @Test
    fun givesAProtocolRelativeThumbnailHttps() {
        val island = parseWikipediaSearch(fixture, base)[1]

        assertTrue(island.thumbnailUrl!!, island.thumbnailUrl!!.startsWith("https://thumb.wikimedia.org/wikipedia/commons/thumb/7/79/"))
    }

    @Test
    fun anArticleWithoutAThumbnailHasNone() {
        assertNull(parseWikipediaSearch(fixture, base).first().thumbnailUrl)
    }

    @Test
    fun buildsTheArticleUrlFromItsKey() {
        assertEquals("https://en.wikipedia.org/wiki/Kotlin_Island", parseWikipediaSearch(fixture, base)[1].url)
    }

    @Test
    fun encodesKeysForThePath() {
        val json = """{"pages":[{"key":"C++","title":"C++"},{"key":"Help:Contents","title":"Help:Contents"},{"key":"Zürich","title":"Zürich"}]}"""

        assertEquals(
            listOf(
                "https://en.wikipedia.org/wiki/C%2B%2B",
                "https://en.wikipedia.org/wiki/Help:Contents",
                "https://en.wikipedia.org/wiki/Z%C3%BCrich",
            ),
            parseWikipediaSearch(json, base).map(WikipediaArticle::url),
        )
    }

    @Test
    fun skipsAPageWithoutATitleAndToleratesMissingFields() {
        val json = """{"pages":[{"key":"x"},{"title":"Only title","extra":1}]}"""

        val articles = parseWikipediaSearch(json, base)

        assertEquals(listOf(WikipediaArticle("Only title", null, "", null, "https://en.wikipedia.org/wiki/Only_title")), articles)
    }

    @Test
    fun malformedJsonIsNoArticles() {
        assertEquals(emptyList<WikipediaArticle>(), parseWikipediaSearch("{not json", base))
        assertEquals(emptyList<WikipediaArticle>(), parseWikipediaSearch("""{"error":"x"}""", base))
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
    fun theSearchUrlEncodesTheQuery() {
        assertEquals(
            "https://en.wikipedia.org/w/rest.php/v1/search/page?q=rock%20%26%20roll&limit=5",
            wikipediaSearchUrl(base, " rock & roll ", 5),
        )
    }

    @Test
    fun theLimitStaysInTheApisRange() {
        assertTrue(wikipediaSearchUrl(base, "kotlin", 50)!!.endsWith("limit=10"))
        assertTrue(wikipediaSearchUrl(base, "kotlin", 0)!!.endsWith("limit=1"))
    }

    @Test
    fun queriesUnderThreeCharactersSendNothing() {
        assertNull(wikipediaSearchUrl(base, "ko", 5))
        assertNull(wikipediaSearchUrl(base, "  k  ", 5))
    }

    // Source

    private val transport = FakeTransport { request -> FakeTransport.ok(request, fixture, "application/json; charset=utf-8") }
    private val client = OnlineHttpClient(transport, network = { true }, userAgent = "NLauncher/test", log = {})

    @Test
    fun searchAsksTheWikiAndReturnsUpToTheLimit() = runTest {
        val articles = WikipediaSource(client, baseUrl = { base }).search("kotlin", limit = 2)

        assertEquals(listOf("Kotlin", "Kotlin Island"), articles.map(WikipediaArticle::title))
        assertEquals("https://en.wikipedia.org/w/rest.php/v1/search/page?q=kotlin&limit=2", transport.requests.single().url)
        assertEquals("application/json", transport.requests.single().headers["Accept"])
    }

    @Test
    fun aShortQuerySendsNothing() = runTest {
        assertEquals(emptyList<WikipediaArticle>(), WikipediaSource(client, baseUrl = { base }).search("ko", 5))
        assertTrue(transport.requests.isEmpty())
    }

    @Test
    fun aFailureIsNoArticles() = runTest {
        transport.respond = { throw IOException() }

        assertEquals(emptyList<WikipediaArticle>(), WikipediaSource(client, baseUrl = { base }).search("kotlin", 5))
    }

    @Test
    fun aTruncatedResponseIsNoArticles() = runTest {
        transport.respond = { request -> TransportResponse(200, null, fixture.toByteArray(), request.url, truncated = true) }

        assertEquals(emptyList<WikipediaArticle>(), WikipediaSource(client, baseUrl = { base }).search("kotlin", 5))
    }

    @Test
    fun theSameQueryAgainIsAnsweredFromMemory() = runTest {
        val source = WikipediaSource(client, baseUrl = { base })
        source.search("kotlin", 3)

        source.search("kotlin", 3)

        assertEquals(1, transport.requests.size)
    }
}
