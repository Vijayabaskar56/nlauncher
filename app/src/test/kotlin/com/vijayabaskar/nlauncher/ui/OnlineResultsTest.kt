package com.vijayabaskar.nlauncher.ui

import com.vijayabaskar.nlauncher.online.website.WebsitePreview
import com.vijayabaskar.nlauncher.online.wikipedia.WikipediaArticle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OnlineResultsTest {
    private val article = WikipediaArticle(
        title = "Mercury (planet)",
        description = "Planet in the Solar System",
        extract = "Mercury is the first planet from the Sun.",
        thumbnailUrl = "https://upload.wikimedia.org/mercury.jpg",
        url = "https://en.wikipedia.org/wiki/Mercury_(planet)",
    )

    @Test
    fun anArticleKeepsItsDescriptionIntroAndPicture() {
        val item = articleResultOf(article, "https://en.wikipedia.org").article

        assertEquals("Planet in the Solar System", item.description)
        assertEquals("Mercury is the first planet from the Sun.", item.summary)
        assertEquals("https://upload.wikimedia.org/mercury.jpg", item.imageUrl)
        assertEquals("Wikipedia", item.source)
    }

    @Test
    fun anArticleIsKeyedByItsAddress() {
        assertEquals("1:article:https://en.wikipedia.org/wiki/Mercury_(planet)", articleResultOf(article, "https://en.wikipedia.org").id)
    }

    @Test
    fun anArticleWithoutAnIntroHasNoSummary() {
        assertNull(articleResultOf(article.copy(extract = ""), "https://en.wikipedia.org").article.summary)
    }

    @Test
    fun aCustomWikiIsNamedByItsHost() {
        assertEquals("wiki.example.org", articleResultOf(article, "https://wiki.example.org").article.source)
    }

    private val preview = WebsitePreview(
        url = "https://example.com/",
        title = "Example",
        description = "An example site.",
        imageUrl = null,
        faviconUrl = "https://example.com/favicon.ico",
        siteName = "Example Inc",
    )

    @Test
    fun aWebsiteOpensTheAddressItWasRedirectedTo() {
        val item = websiteResultOf(preview)!!.website

        assertEquals("https://example.com/", item.url)
        assertEquals("Example", item.title)
        assertEquals("An example site.", item.description)
        assertEquals("https://example.com/favicon.ico", item.iconUrl)
    }

    @Test
    fun aWebsiteWithoutATitleIsNamedBySiteThenDescription() {
        assertEquals("Example Inc", websiteResultOf(preview.copy(title = null))!!.title)
        val described = websiteResultOf(preview.copy(title = null, siteName = null))!!
        assertEquals("An example site.", described.title)
        assertNull(described.website.description)
    }

    @Test
    fun aWebsiteThatNamesNothingHasNoRow() {
        assertNull(websiteResultOf(preview.copy(title = null, siteName = null, description = null)))
    }
}
