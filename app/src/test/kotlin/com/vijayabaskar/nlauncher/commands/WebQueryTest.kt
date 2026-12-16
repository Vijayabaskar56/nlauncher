package com.vijayabaskar.nlauncher.commands

import java.net.URLDecoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WebQueryTest {
    private fun searchFor(query: String, defaultEngine: SearchEngine = SearchEngine.Google): WebSearch {
        val search = webSearch(query, defaultEngine)
        assertNotNull("expected a search for <$query>", search)
        return search!!
    }

    /** The decoded value of [name] in [url]'s query, split on the raw `&` and `=` before decoding. */
    private fun queryParameter(url: String, name: String): String? {
        val rawQuery = url.substringAfter('?', missingDelimiterValue = "").substringBefore('#')
        return rawQuery.split('&')
            .map { pair -> pair.substringBefore('=') to pair.substringAfter('=', missingDelimiterValue = "") }
            .firstOrNull { (key, _) -> key == name }
            ?.let { (_, value) -> URLDecoder.decode(value, "UTF-8") }
    }

    private fun assertLink(query: String, url: String, display: String) {
        assertEquals(OpenLink(url = url, display = display), linkIn(query))
    }

    private fun assertNotLink(query: String) {
        assertNull("expected no link for <$query>", linkIn(query))
    }

    // Web search: blank queries

    @Test
    fun emptyOrBlankQueryIsNoSearch() {
        assertNull(webSearch(""))
        assertNull(webSearch("   "))
        assertNull(webSearch("\t\n"))
        assertNull(webSearch(" "))
    }

    // Web search: default engine

    @Test
    fun queryWithoutPrefixSearchesGoogleForAllOfIt() {
        val search = searchFor("weather in chennai")

        assertEquals("Google", search.engineName)
        assertEquals("weather in chennai", search.terms)
        assertEquals("https://www.google.com/search?q=weather%20in%20chennai", search.url)
    }

    @Test
    fun queryWithoutPrefixSearchesTheChosenDefaultEngine() {
        val search = searchFor("weather in chennai", SearchEngine.DuckDuckGo)

        assertEquals("DuckDuckGo", search.engineName)
        assertEquals("weather in chennai", search.terms)
        assertEquals("https://duckduckgo.com/?q=weather%20in%20chennai", search.url)
    }

    @Test
    fun everyEngineALauncherDefaultCanBeChosen() {
        assertEquals(listOf(SearchEngine.Google, SearchEngine.DuckDuckGo), defaultSearchEngines)
        defaultSearchEngines.forEach { engine ->
            assertEquals(engine.displayName, searchFor("kotlin flow", engine).engineName)
        }
    }

    @Test
    fun termsAreTrimmedAndInnerWhitespaceCollapsed() {
        assertEquals("cheap flights", searchFor("  cheap \t  flights  ").terms)
    }

    @Test
    fun nonBreakingSpacesCountAsWhitespace() {
        val search = searchFor("yt lofi  beats")

        assertEquals("YouTube", search.engineName)
        assertEquals("lofi beats", search.terms)
    }

    @Test
    fun aWebAddressStillGetsASearch() {
        assertEquals("example.com", searchFor("example.com").terms)
    }

    // Web search: prefixes

    @Test
    fun eachPrefixPicksItsEngineAndURL() {
        val expected = mapOf(
            "g" to ("Google" to "https://www.google.com/search?q=kotlin%20flow"),
            "ddg" to ("DuckDuckGo" to "https://duckduckgo.com/?q=kotlin%20flow"),
            "yt" to ("YouTube" to "https://www.youtube.com/results?search_query=kotlin%20flow"),
            "w" to ("Wikipedia" to "https://en.wikipedia.org/w/index.php?search=kotlin%20flow"),
            "maps" to ("Google Maps" to "https://www.google.com/maps/search/?api=1&query=kotlin%20flow"),
            "gh" to ("GitHub" to "https://github.com/search?q=kotlin%20flow"),
            "play" to ("Google Play" to "https://play.google.com/store/search?q=kotlin%20flow&c=apps"),
        )

        expected.forEach { (prefix, engineAndUrl) ->
            val search = searchFor("$prefix kotlin flow")
            assertEquals(prefix, WebSearch(engineAndUrl.first, "kotlin flow", engineAndUrl.second), search)
        }
    }

    @Test
    fun aPrefixStillPicksItsEngineWhenAnotherIsTheDefault() {
        val google = searchFor("g kotlin flow", SearchEngine.DuckDuckGo)
        assertEquals("Google", google.engineName)
        assertEquals("https://www.google.com/search?q=kotlin%20flow", google.url)

        val youtube = searchFor("yt kotlin flow", SearchEngine.DuckDuckGo)
        assertEquals("YouTube", youtube.engineName)
        assertEquals("kotlin flow", youtube.terms)
    }

    @Test
    fun prefixIgnoresCase() {
        val search = searchFor("Yt cats")

        assertEquals("YouTube", search.engineName)
        assertEquals("cats", search.terms)
        assertEquals("Wikipedia", searchFor("W  Alan Turing").engineName)
        assertEquals("Alan Turing", searchFor("W  Alan Turing").terms)
    }

    @Test
    fun prefixAloneSearchesTheDefaultEngineForThatWord() {
        listOf("yt", "yt ", " yt  ", "maps").forEach { query ->
            val search = searchFor(query)
            assertEquals(query, "Google", search.engineName)
            assertEquals(query, query.trim(), search.terms)
        }
    }

    @Test
    fun prefixAloneUsesTheChosenDefaultEngineForThatWord() {
        val search = searchFor("yt", SearchEngine.DuckDuckGo)

        assertEquals("DuckDuckGo", search.engineName)
        assertEquals("yt", search.terms)
    }

    @Test
    fun prefixMustBeAWholeWord() {
        val search = searchFor("ytmusic charts")

        assertEquals("Google", search.engineName)
        assertEquals("ytmusic charts", search.terms)
    }

    @Test
    fun unknownFirstWordIsPartOfTheTerms() {
        assertEquals("bing kotlin", searchFor("bing kotlin").terms)
    }

    // Web search: encoding

    @Test
    fun specialCharactersSurviveARoundTrip() {
        val search = searchFor("c++ & c#")

        assertEquals("c++ & c#", queryParameter(search.url, "q"))
        assertEquals(listOf("q"), search.url.substringAfter('?').split('&').map { it.substringBefore('=') })
    }

    @Test
    fun anyTextSurvivesARoundTripOnEveryEngine() {
        val awkward = "100% \"quoted\" 'single' a=b?c/d#e+f 😀 தமிழ் 中文 русский"
        listOf("g", "ddg", "yt", "w", "gh", "play").forEach { prefix ->
            val search = searchFor("$prefix $awkward")
            val parameter = if (prefix == "yt") "search_query" else if (prefix == "w") "search" else "q"
            assertEquals(prefix, awkward, queryParameter(search.url, parameter))
        }
        assertEquals(awkward, queryParameter(searchFor("maps $awkward").url, "query"))
    }

    @Test
    fun urlHasNoRawSpacesOrNonAsciiCharacters() {
        val url = searchFor("g 😀 தமிழ் a b").url

        assertTrue(url, url.all { character -> character.code in 0x21..0x7E })
    }

    // Web search: bounds

    @Test
    fun hugePasteIsCutTo512CharactersOfTerms() {
        val search = searchFor("g " + "a".repeat(10_000))

        assertEquals(512, search.terms.length)
        assertTrue(search.url.length < 600)
    }

    @Test
    fun cutAtASpaceLeavesNoTrailingSpace() {
        val search = searchFor("a".repeat(511) + " b")

        assertEquals("a".repeat(511), search.terms)
        assertTrue(search.url, !search.url.endsWith("%20"))
    }

    @Test
    fun cutNeverSplitsASurrogatePair() {
        val emojiAtTheEdge = "a".repeat(511) + "😀" + "tail"

        val terms = searchFor(emojiAtTheEdge).terms

        assertEquals("a".repeat(511), terms)
        assertTrue(searchFor("a".repeat(510) + "😀tail").terms.endsWith("😀"))
    }

    // Links: with a scheme

    @Test
    fun httpAndHttpsAddressesAreKeptAsTyped() {
        assertLink("https://example.com", "https://example.com", "example.com")
        assertLink("http://example.com/a/b?c=d#e", "http://example.com/a/b?c=d#e", "example.com/a/b?c=d#e")
        assertLink("  https://news.ycombinator.com/item?id=1  ", "https://news.ycombinator.com/item?id=1", "news.ycombinator.com/item?id=1")
    }

    @Test
    fun schemeIsLowercasedButTheRestIsKept() {
        assertLink("Https://Example.com/Path", "https://Example.com/Path", "Example.com/Path")
        assertLink("HTTP://example.com", "http://example.com", "example.com")
    }

    @Test
    fun withASchemeAnySyntacticallyValidHostIsALink() {
        assertLink("https://intranet", "https://intranet", "intranet")
        assertLink("https://build.internal:8443/x", "https://build.internal:8443/x", "build.internal:8443/x")
        assertLink("http://localhost:3000", "http://localhost:3000", "localhost:3000")
        assertLink("http://192.168.1.1/admin", "http://192.168.1.1/admin", "192.168.1.1/admin")
    }

    @Test
    fun withASchemeABadHostIsNotALink() {
        listOf(
            "https://",
            "https:///path",
            "https://-bad.com",
            "https://bad-.com",
            "https://exa mple.com",
            "https://example..com",
            "https://.example.com",
            "https://example.com:",
            "https://example.com:99999",
            "https://example.com:abc",
            "https://1.2.3",
            "https://999.1.1.1",
            "https://exa_mple.com",
        ).forEach(::assertNotLink)
    }

    @Test
    fun otherSchemesAreNotLinks() {
        listOf(
            "javascript:alert(1)",
            "javascript://example.com/%0Aalert(1)",
            "file:///etc/passwd",
            "intent://scan/#Intent;scheme=zxing;end",
            "content://com.android.contacts/contacts",
            "mailto:a@b.com",
            "tel:+15551234567",
            "ftp://example.com",
            "data:text/html,hi",
            "http:/example.com",
        ).forEach(::assertNotLink)
    }

    @Test
    fun userInfoBeforeTheHostIsNotALink() {
        assertNotLink("https://google.com@evil.example")
        assertNotLink("https://user:pass@example.com")
        assertNotLink("google.com@evil.example")
        assertNotLink("https://evil.example\\@google.com")
    }

    // Links: without a scheme

    @Test
    fun hostWithAKnownDomainGetsHttps() {
        assertLink("example.com", "https://example.com", "example.com")
        assertLink("www.example.co.uk", "https://www.example.co.uk", "www.example.co.uk")
        assertLink(
            "github.com/user/repo?tab=readme#top",
            "https://github.com/user/repo?tab=readme#top",
            "github.com/user/repo?tab=readme#top",
        )
        assertLink("sub.domain.dev:8443/x", "https://sub.domain.dev:8443/x", "sub.domain.dev:8443/x")
        assertLink("my-site.io", "https://my-site.io", "my-site.io")
        assertLink("claude.ai", "https://claude.ai", "claude.ai")
        assertLink("example.in", "https://example.in", "example.in")
    }

    @Test
    fun capitalisedHostIsStillALink() {
        assertLink("Github.com", "https://Github.com", "Github.com")
        assertLink("EXAMPLE.COM/Path", "https://EXAMPLE.COM/Path", "EXAMPLE.COM/Path")
    }

    @Test
    fun atSignAndQueryAfterTheHostAreFine() {
        assertLink("medium.com/@user", "https://medium.com/@user", "medium.com/@user")
        assertLink("example.com?x=1", "https://example.com?x=1", "example.com?x=1")
        assertLink("example.com#top", "https://example.com#top", "example.com#top")
        assertLink("example.com/", "https://example.com/", "example.com/")
    }

    @Test
    fun internationalisedDomainIsALink() {
        assertLink("münchen.de", "https://münchen.de", "münchen.de")
    }

    @Test
    fun localhostAndIpv4GetHttp() {
        assertLink("localhost", "http://localhost", "localhost")
        assertLink("localhost:3000", "http://localhost:3000", "localhost:3000")
        assertLink("LocalHost:3000", "http://LocalHost:3000", "LocalHost:3000")
        assertLink("192.168.1.1", "http://192.168.1.1", "192.168.1.1")
        assertLink("10.0.0.2:8080/admin", "http://10.0.0.2:8080/admin", "10.0.0.2:8080/admin")
        assertLink("0.0.0.0", "http://0.0.0.0", "0.0.0.0")
        assertLink("255.255.255.255", "http://255.255.255.255", "255.255.255.255")
    }

    @Test
    fun badIpv4IsNotALink() {
        listOf("256.1.1.1", "1.2.3.4.5", "1.2.3", "01.2.3.4", "192.168.1.1:", "192.168.1.1:70000").forEach(::assertNotLink)
    }

    @Test
    fun textThatIsNotOneAddressIsNotALink() {
        listOf(
            "",
            "   ",
            "example.com is down",
            "example.com now",
            "a@b.com",
            "github",
            "1.5",
            "3.14",
            "v1.2.3",
            "1.2.3",
            "notes.txt",
            "photo.jpg",
            "node.js",
            "archive.zip",
            "movie.mov",
            "book.mobi",
            "example.",
            ".example.com",
            "example..com",
            "foo.bar123",
            "foo.123",
            "-bad.com",
            "bad-.com",
            "example.com:",
            "example.com:0",
            "localhost:",
            "localhost.",
            "exa\u0000mple.com",
        ).forEach(::assertNotLink)
    }

    @Test
    fun labelsLongerThan63CharactersAreNotAHost() {
        assertNotLink("a".repeat(64) + ".com")
        assertLink("a".repeat(63) + ".com", "https://" + "a".repeat(63) + ".com", "a".repeat(63) + ".com")
    }

    // Links: bounds

    @Test
    fun addressLongerThan2048CharactersIsNotALink() {
        assertNotLink("example.com/" + "a".repeat(2_100))
        assertLink("example.com/" + "a".repeat(2_000), "https://example.com/" + "a".repeat(2_000), "example.com/" + "a".repeat(2_000))
    }

    @Test
    fun hostileInputReturnsQuickly() {
        val hostile = listOf(
            "a".repeat(5_000),
            "a.".repeat(1_023),
            "a-".repeat(1_023) + "a.com",
            ".".repeat(2_047),
            "1.".repeat(1_023) + "1",
            "https://" + "a.".repeat(1_019) + "com",
            "https://" + "-".repeat(2_000),
            "a".repeat(2_040) + ".com",
            ("https://" + "a@".repeat(1_000)),
        )
        hostile.forEach { query -> linkIn(query); webSearch(query) }

        // The fastest of three runs, so a GC pause on a busy machine does not fail the gate.
        hostile.forEach { query ->
            val fastestMs = (1..3).minOf {
                val startNs = System.nanoTime()
                linkIn(query)
                webSearch(query)
                (System.nanoTime() - startNs) / 1_000_000
            }
            assertTrue("${query.take(20)}… took $fastestMs ms", fastestMs < 50)
        }
    }
}
