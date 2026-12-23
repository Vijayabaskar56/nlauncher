package com.vijayabaskar.nlauncher.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import com.vijayabaskar.nlauncher.commands.Calculation
import com.vijayabaskar.nlauncher.settings.AllAppsLayout
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.settingsearch.LauncherSettingsSection
import com.vijayabaskar.nlauncher.settingsearch.SettingCategory
import com.vijayabaskar.nlauncher.settingsearch.SettingDestination
import com.vijayabaskar.nlauncher.settingsearch.SettingTarget
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.V2Surface
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The path used all day: what is typed shows in place on its first frame. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class SearchTypingTest {
    @get:Rule
    val rule = createComposeRule()

    private fun setting(id: String, title: String) = SettingResult(
        SettingDestination(
            id = "setting:$id",
            title = title,
            keywords = emptyList(),
            target = SettingTarget.Launcher(LauncherSettingsSection.Search),
            category = SettingCategory.System,
        ),
    )

    private val chrome = setting("chrome", "Chrome")
    private val calendar = setting("calendar", "Calendar")
    private val camera = setting("camera", "Camera")
    private val icons = RowIcons(cached = { _, _ -> null }, lastShown = { null }, load = { _, _ -> null })
    private val browse = listOf(ResultSection(ResultSectionKind.Applications, listOf(calendar, camera, chrome)))

    private var query by mutableStateOf("")
    private var shown by mutableStateOf(QuerySections("", browse))

    private fun showSearch() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                LauncherScreen(
                    query = query,
                    sections = shown.sections,
                    sectionsQuery = shown.query,
                    onQueryChange = { query = it },
                    onLaunch = {},
                    icons = icons,
                    iconStyleKey = 0,
                    onOpenSettings = {},
                    onShowActions = {},
                    onClose = {},
                    focusReady = true,
                    opensKeyboard = false,
                )
            }
        }
        rule.mainClock.advanceTimeByFrame()
    }

    private fun matches(vararg results: LauncherResult) = listOf(ResultSection(ResultSectionKind.Results, results.toList()))

    /** Runs [change] and draws the one frame that answers it. */
    private fun frameAfter(change: () -> Unit) {
        rule.runOnUiThread(change)
        rule.waitForIdle()
        rule.mainClock.advanceTimeByFrame()
    }

    private fun arrive(forQuery: String, sections: List<ResultSection>) = frameAfter { shown = QuerySections(forQuery, sections) }

    private fun boundsOf(vararg texts: String) = texts.map { text -> rule.onNodeWithText(text).fetchSemanticsNode().boundsInRoot }

    /** Asserts that each of [texts] is already where it is a second later. */
    private fun assertInPlace(vararg texts: String) {
        val first = boundsOf(*texts)
        rule.mainClock.advanceTimeBy(1_000)
        assertEquals("nothing moves after its first frame", boundsOf(*texts), first)
    }

    @Test
    fun theBrowseListIsInPlaceOnItsFirstFrame() {
        showSearch()
        assertInPlace("Calendar", "Camera", "Chrome")
    }

    @Test
    fun matchesAreInPlaceOnTheirFirstFrame() {
        showSearch()
        rule.mainClock.advanceTimeBy(1_000)
        frameAfter { query = "c" }
        arrive("c", matches(chrome, calendar, camera))
        assertInPlace("Chrome", "Calendar", "Camera")
    }

    @Test
    fun aReRankPutsRowsStraightIntoTheirNewPlaces() {
        query = "c"
        shown = QuerySections("c", matches(chrome, calendar, camera))
        showSearch()
        rule.mainClock.advanceTimeBy(1_000)
        frameAfter { query = "ca" }
        arrive("ca", matches(camera, calendar))
        rule.onAllNodesWithText("Chrome").assertCountEquals(0)
        assertInPlace("Camera", "Calendar")
    }

    @Test
    fun anAnswerIsInPlaceOnItsFirstFrame() {
        query = "6*7"
        shown = QuerySections("6*7", listOf(ResultSection(ResultSectionKind.Answer, listOf(CommandResult(Calculation("6 × 7", "42"))))))
        showSearch()
        // The figure itself, not the card it is merged into.
        fun figure() = rule.onNodeWithText("42", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val first = figure()
        rule.mainClock.advanceTimeBy(1_000)
        assertEquals(figure(), first)
    }

    @Test
    fun clearingTheFieldPutsTheBrowseListBackInOneFrame() {
        query = "c"
        shown = QuerySections("c", matches(chrome))
        showSearch()
        rule.mainClock.advanceTimeBy(1_000)
        frameAfter { query = "" }
        arrive("", browse)
        assertInPlace("Calendar", "Camera", "Chrome")
    }

    @Test
    fun theEnterButtonTakesTheMenusPlaceInOneFrame() {
        showSearch()
        rule.onNodeWithContentDescription("More options").assertExists()
        frameAfter {
            query = "c"
            shown = QuerySections("c", matches(chrome))
        }
        rule.onNodeWithContentDescription("Open Chrome").assertExists()
        rule.onNodeWithContentDescription("More options").assertDoesNotExist()
    }

    @Test
    fun theAllAppsLayoutChangesInOneFrame() {
        var layout by mutableStateOf(AllAppsLayout.List)
        rule.mainClock.autoAdvance = false
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                AllAppsScreenV2(
                    apps = listOf(calendar, camera, chrome),
                    tags = emptyList(),
                    appTags = emptyMap(),
                    icons = icons,
                    iconStyleKey = 0,
                    badgeCount = { 0 },
                    onLaunch = {},
                    onShowActions = {},
                    onEditTags = {},
                    layout = layout,
                )
            }
        }
        rule.mainClock.advanceTimeByFrame()
        assertInPlace("Calendar", "Camera", "Chrome")
        frameAfter { layout = AllAppsLayout.Grid }
        rule.onAllNodesWithText("Calendar").assertCountEquals(1)
        assertInPlace("Calendar", "Camera", "Chrome")
    }
}
