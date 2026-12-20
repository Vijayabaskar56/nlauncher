package com.vijayabaskar.nlauncher.ui

import com.vijayabaskar.nlauncher.commands.CustomEngine
import com.vijayabaskar.nlauncher.commands.OpenLink
import com.vijayabaskar.nlauncher.commands.QuickAction
import com.vijayabaskar.nlauncher.commands.QuickActionKind
import com.vijayabaskar.nlauncher.commands.SearchEngine
import com.vijayabaskar.nlauncher.commands.WebSearch
import com.vijayabaskar.nlauncher.commands.defaultQuickActionOrder
import com.vijayabaskar.nlauncher.settingsearch.LauncherSettingsSection
import com.vijayabaskar.nlauncher.settingsearch.SettingCategory
import com.vijayabaskar.nlauncher.settingsearch.SettingDestination
import com.vijayabaskar.nlauncher.settingsearch.SettingTarget
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuickActionSectionTest {
    private val today = LocalDate.of(2026, 12, 20)

    private fun section(
        query: String,
        order: List<QuickActionKind> = defaultQuickActionOrder,
        engine: SearchEngine = SearchEngine.Google,
        customEngines: List<CustomEngine> = emptyList(),
    ) = quickActionSection(query, QuickActionContext(order, engine, customEngines, today, ZoneOffset.UTC, dayFirst = true))

    private val chrome = SettingResult(
        SettingDestination(
            id = "setting:chrome",
            title = "Chrome",
            keywords = emptyList(),
            target = SettingTarget.Launcher(LauncherSettingsSection.Search),
            category = SettingCategory.System,
        ),
    )

    @Test
    fun numberGetsAQuickActionsSectionWhoseFirstRowTakesEnter() {
        val rows = section("5550142")!!.results.map { result -> result as QuickActionResult }

        assertEquals(listOf(QuickActionKind.Call, QuickActionKind.Message, QuickActionKind.AddContact, QuickActionKind.Share), rows.map { row -> row.action.kind })
        assertEquals(listOf(true, false, false, false), rows.map(QuickActionResult::takesEnter))
        assertEquals("5550142", rows.first().display)
    }

    @Test
    fun blankQueryOrNoKindsGetsNoSection() {
        assertNull(section("   "))
        assertNull(section("5550142", order = emptyList()))
    }

    @Test
    fun theWebActionSearchesTheUsersEngine() {
        val mdn = CustomEngine(name = "MDN", urlTemplate = "https://developer.mozilla.org/search?q={terms}", prefix = "mdn")
        val web = section("mdn grid", engine = SearchEngine.DuckDuckGo, customEngines = listOf(mdn))!!.results
            .map { result -> (result as QuickActionResult).action }
            .filterIsInstance<QuickAction.SearchWeb>()
            .single()

        assertEquals(QuickAction.SearchWeb(url = "https://developer.mozilla.org/search?q=grid", engineName = "MDN"), web)
    }

    // Enter, over the list the view model builds.

    private val webSearch = CommandResult(WebSearch("Google", "qxzvjw", "https://www.google.com/search?q=qxzvjw"))
    private val link = CommandResult(OpenLink("https://example.com", "example.com"))

    @Test
    fun enterOnUnmatchedTextStillRunsTheWebSearch() {
        val sections = listOf(section("qxzvjw")!!, ResultSection(ResultSectionKind.Web, listOf(webSearch)))

        assertEquals(listOf(webSearch), enterCandidates(sections))
    }

    @Test
    fun enterOnALinkStillOpensTheLinkRow() {
        val sections = listOf(section("example.com")!!, ResultSection(ResultSectionKind.Web, listOf(link)))

        assertEquals(listOf(link), enterCandidates(sections))
    }

    @Test
    fun enterOnANumberCallsIt() {
        val actions = section("5550142")!!
        val sections = listOf(actions, ResultSection(ResultSectionKind.Web, listOf(webSearch)))

        assertEquals(listOf(actions.results.first()), enterCandidates(sections))
    }

    @Test
    fun anAppMatchStillWinsEnterOverATimer() {
        val sections = listOf(ResultSection(ResultSectionKind.Results, listOf(chrome)), section("10 min")!!)

        assertEquals(listOf(chrome), enterCandidates(sections))
    }
}
