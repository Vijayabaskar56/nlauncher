package com.vijayabaskar.nlauncher.ui

import com.vijayabaskar.nlauncher.commands.Calculation
import com.vijayabaskar.nlauncher.commands.OpenLink
import com.vijayabaskar.nlauncher.commands.WebSearch
import com.vijayabaskar.nlauncher.commands.linkIn
import com.vijayabaskar.nlauncher.search.ArticleItem
import com.vijayabaskar.nlauncher.search.PlaceItem
import com.vijayabaskar.nlauncher.search.WebsiteItem
import com.vijayabaskar.nlauncher.settingsearch.LauncherSettingsSection
import com.vijayabaskar.nlauncher.settingsearch.SettingCategory
import com.vijayabaskar.nlauncher.settingsearch.SettingDestination
import com.vijayabaskar.nlauncher.settingsearch.SettingTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Enter on a typed address opens it; an online card never takes Enter from the link or web search the query names. */
class EnterLinkRuleTest {
    private val githubCard = WebsiteResult(WebsiteItem(url = "https://github.com", title = "GitHub"))
    private val githubLink = CommandResult(OpenLink(url = "https://github.com", display = "github.com"))
    private val githubSearch = CommandResult(WebSearch("Google", "github.com", "https://www.google.com/search?q=github.com"))
    private val http3Article = ArticleResult(ArticleItem(title = "HTTP/3", url = "https://en.wikipedia.org/wiki/HTTP/3", source = "Wikipedia"))
    private val http3Search = CommandResult(WebSearch("Google", "http/3", "https://www.google.com/search?q=http%2F3"))

    @Test
    fun aTypedAddressOpensTheSiteNotItsCard() {
        val sections = listOf(
            ResultSection(ResultSectionKind.Websites, listOf(githubCard)),
            ResultSection(ResultSectionKind.Web, listOf(githubLink, githubSearch)),
        )

        assertEquals(listOf(githubLink), enterCandidates(sections).take(1))
    }

    @Test
    fun anArticleNeverTakesEnterFromTheWebRowTheQueryNames() {
        // "http/3" names no host, so it is no link; Enter searches the web for it rather than opening an article.
        assertNull(linkIn("http/3"))
        val sections = listOf(
            ResultSection(ResultSectionKind.Articles, listOf(http3Article)),
            ResultSection(ResultSectionKind.Web, listOf(http3Search)),
        )

        assertEquals(listOf(http3Search), enterCandidates(sections))
    }

    @Test
    fun aMatchTheQueryNamesStillBeatsTheLink() {
        val match = SettingResult(
            SettingDestination(
                id = "setting:github",
                title = "github.com",
                keywords = emptyList(),
                target = SettingTarget.Launcher(LauncherSettingsSection.Search),
                category = SettingCategory.System,
            ),
        )
        val sections = listOf(
            ResultSection(ResultSectionKind.Results, listOf(match)),
            ResultSection(ResultSectionKind.Websites, listOf(githubCard)),
            ResultSection(ResultSectionKind.Web, listOf(githubLink)),
        )

        assertEquals(listOf(match), enterCandidates(sections))
    }

    @Test
    fun anAnswerStillBeatsTheWebRows() {
        val answer = CommandResult(Calculation(expression = "2+2", answer = "4"))
        val sections = listOf(
            ResultSection(ResultSectionKind.Answer, listOf(answer)),
            ResultSection(ResultSectionKind.Articles, listOf(http3Article)),
            ResultSection(ResultSectionKind.Web, listOf(http3Search)),
        )

        assertEquals(listOf(answer), enterCandidates(sections))
    }

    @Test
    fun withNoWebRowAnOnlineCardTakesEnter() {
        // Filtered to online results only, nothing else is left to open.
        val sections = listOf(ResultSection(ResultSectionKind.Articles, listOf(http3Article)))

        assertEquals(listOf(http3Article), enterCandidates(sections))
    }

    @Test
    fun aPlaceNeverTakesEnterFromTheWebSearch() {
        // A place answers after a network round trip; Enter must not jump to it from the web search.
        val pharmacy = PlaceResult(PlaceItem(placeId = "osm:node/1", name = "Boots", latitude = 51.51, longitude = -0.13))
        val search = CommandResult(WebSearch("Google", "boots", "https://www.google.com/search?q=boots"))
        val sections = listOf(
            ResultSection(ResultSectionKind.Places, listOf(pharmacy)),
            ResultSection(ResultSectionKind.Web, listOf(search)),
        )

        assertEquals(listOf(search), enterCandidates(sections))
    }
}
