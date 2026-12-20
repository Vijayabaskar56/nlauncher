package com.vijayabaskar.nlauncher.ui

import com.vijayabaskar.nlauncher.settingsearch.LauncherSettingsSection
import com.vijayabaskar.nlauncher.settingsearch.SettingCategory
import com.vijayabaskar.nlauncher.settingsearch.SettingDestination
import com.vijayabaskar.nlauncher.settingsearch.SettingTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SearchTargetRulesTest {
    private val chrome = setting("chrome", "Chrome")
    private val calendar = setting("calendar", "Calendar")
    private val browse = listOf(
        ResultSection(ResultSectionKind.Favorites, listOf(calendar)),
        ResultSection(ResultSectionKind.Applications, listOf(chrome, calendar)),
    )
    private val matchesForC = listOf(ResultSection(ResultSectionKind.Results, listOf(chrome, calendar)))
    private val matchesForCa = listOf(ResultSection(ResultSectionKind.Results, listOf(calendar)))

    @Test
    fun sectionsThatAnswerTheQueryArmAndShowTheirTopRow() {
        val target = searchTarget("ca", matchesForCa, builtFor = "ca")
        assertEquals(calendar, target.armed)
        assertEquals(calendar, target.shown)
    }

    @Test
    fun betweenAKeystrokeAndItsResultsEnterIsDisarmedButTheRowsOnScreenKeepTheirTarget() {
        val target = searchTarget("ca", matchesForC, builtFor = "c")
        assertNull("ca typed over the list for c must not arm Enter", target.armed)
        assertEquals("the pill and top hit kept blinking out for a frame on every keystroke", chrome, target.shown)
    }

    @Test
    fun aFirstKeystrokeOverTheBrowseListShowsNoTarget() {
        val target = searchTarget("c", browse, builtFor = "")
        assertNull(target.armed)
        assertNull("a favourite must not be named as what Enter opens for c", target.shown)
    }

    @Test
    fun aBlankFieldArmsTheBrowseListButShowsNothing() {
        val target = searchTarget("", browse, builtFor = "")
        assertEquals(calendar, target.armed)
        assertNull("a blank query highlights nothing", target.shown)
    }

    @Test
    fun clearingTheFieldShowsNoTargetWhileTheMatchesLinger() {
        val target = searchTarget("", matchesForC, builtFor = "c")
        assertNull(target.armed)
        assertNull(target.shown)
    }

    @Test
    fun anUnknownBuiltForQueryFallsBackToTheListKind() {
        assertEquals(chrome, searchTarget("c", matchesForC, builtFor = null).armed)
        assertNull(searchTarget("c", browse, builtFor = null).armed)
    }

    @Test
    fun aHeldOverSectionNeverTakesEnterOrTheTopHit() {
        val heldOver = listOf(
            ResultSection(ResultSectionKind.Results, listOf(chrome), heldOver = true),
            ResultSection(ResultSectionKind.Web, listOf(calendar)),
        )
        val target = searchTarget("ch", heldOver, builtFor = "ch")
        assertEquals(calendar, target.armed)
        assertEquals(calendar, target.shown)
    }

    private fun setting(id: String, title: String) = SettingResult(
        SettingDestination(
            id = "setting:$id",
            title = title,
            keywords = emptyList(),
            target = SettingTarget.Launcher(LauncherSettingsSection.Search),
            category = SettingCategory.System,
        ),
    )
}
