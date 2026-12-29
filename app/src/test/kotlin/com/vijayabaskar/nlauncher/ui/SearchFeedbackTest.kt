package com.vijayabaskar.nlauncher.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.commands.Calculation
import com.vijayabaskar.nlauncher.search.ResultFilter
import com.vijayabaskar.nlauncher.search.SearchFilters
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.settingsearch.LauncherSettingsSection
import com.vijayabaskar.nlauncher.settingsearch.SettingCategory
import com.vijayabaskar.nlauncher.settingsearch.SettingDestination
import com.vijayabaskar.nlauncher.settingsearch.SettingTarget
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.components.V2MessageWindowMs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** What Search says back after an act: Copied, Hidden with Undo, and the filter controls' state. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class SearchFeedbackTest {
    @get:Rule
    val rule = createComposeRule()

    private val wifi = SettingResult(
        SettingDestination(
            id = "setting:wifi",
            title = "Wi-Fi",
            keywords = emptyList(),
            target = SettingTarget.Launcher(LauncherSettingsSection.Search),
            category = SettingCategory.Network,
        ),
    )
    private val icons = RowIcons(cached = { _, _ -> null }, lastShown = { null }, load = { _, _ -> null })

    private var query by mutableStateOf("")
    private var sections by mutableStateOf(listOf(ResultSection(ResultSectionKind.Applications, listOf(wifi))))
    private val notices = SearchNotices()
    private val launched = mutableListOf<LauncherResult>()

    private fun showSearch() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                LauncherScreen(
                    query = query,
                    sections = sections,
                    onQueryChange = { query = it },
                    onLaunch = { result, _ -> launched += result },
                    icons = icons,
                    iconStyleKey = 0,
                    onOpenSettings = {},
                    onShowActions = {},
                    onClose = {},
                    focusReady = false,
                    notices = notices,
                )
            }
        }
        rule.mainClock.advanceTimeByFrame()
    }

    private fun answer(value: String) = listOf(
        ResultSection(ResultSectionKind.Answer, listOf(CommandResult(Calculation(expression = "6 × 7", answer = value)))),
    )

    private fun assertNoText(text: String) = rule.onAllNodesWithText(text).assertCountEquals(0)

    /** One keystroke and one frame. Idling first only delivers the write; the clock stands still. */
    private fun type(text: String) {
        rule.runOnUiThread { query = text }
        rule.waitForIdle()
        rule.mainClock.advanceTimeByFrame()
    }

    private fun hideWifi(undo: () -> Unit = {}) {
        rule.runOnUiThread { notices.hidden("Wi-Fi", query, undo) }
        // Idling delivers the write; the clock stands still until it is stepped.
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(400)
    }

    @Test
    fun copySaysCopiedForAMomentAndThenOffersToCopyAgain() {
        query = "6*7"
        sections = answer("42")
        showSearch()
        rule.onNodeWithText("Copy").performClick()
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeByFrame()
        assertEquals(1, launched.size)
        rule.onNodeWithText("Copied").assertExists()

        rule.mainClock.advanceTimeBy(1_300)
        assertNoText("Copied")
        rule.onNodeWithText("Copy").assertExists()
    }

    @Test
    fun aNewAnswerIsNotCopiedYet() {
        query = "6*7"
        sections = answer("42")
        showSearch()
        rule.onNodeWithText("Copy").performClick()
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeByFrame()
        rule.runOnUiThread {
            query = "6*71"
            sections = answer("426")
        }
        rule.waitForIdle()
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeByFrame()
        assertNoText("Copied")
    }

    @Test
    fun hidingAResultOffersUndoForAFewSeconds() {
        showSearch()
        var undone = 0
        hideWifi { undone++ }
        rule.onNodeWithText("Hidden Wi-Fi").assertIsDisplayed()
        rule.onNodeWithText("Undo").performClick()
        rule.mainClock.advanceTimeBy(400)
        assertEquals(1, undone)
        assertNoText("Hidden Wi-Fi")

        hideWifi()
        rule.mainClock.advanceTimeBy(V2MessageWindowMs + 400)
        assertNoText("Hidden Wi-Fi")
    }

    @Test
    fun theNextKeystrokeTakesTheHiddenPillAwayAtOnceAndForGood() {
        showSearch()
        hideWifi()
        rule.onNodeWithText("Hidden Wi-Fi").assertExists()
        type("w")
        assertNoText("Hidden Wi-Fi")
        assertFalse(notices.hasPill)
        type("")
        assertNoText("Hidden Wi-Fi")
    }

    @Test
    fun aResultHiddenWhileAQueryShowsOffersUndoOverThatQuery() {
        query = "wi"
        sections = listOf(ResultSection(ResultSectionKind.Results, listOf(wifi)))
        showSearch()
        hideWifi()
        val pill = rule.onNodeWithText("Hidden Wi-Fi").fetchSemanticsNode().boundsInRoot
        val bestMatch = rule.onNodeWithText("Wi-Fi").fetchSemanticsNode().boundsInRoot
        assertTrue("the pill must not cover the best match", pill.bottom < bestMatch.top)
        type("wif")
        assertNoText("Hidden Wi-Fi")
    }

    @Test
    fun aNewerNoticeOutlivesTheOldOnesTime() {
        notices.hidden("Chrome", "") {}
        val first = checkNotNull(notices.current)
        notices.hidden("Maps", "") {}
        notices.expire(first)
        assertEquals("Maps", notices.current?.name)
        assertTrue(notices.showsOver(""))
        assertFalse(notices.showsOver("m"))
    }

    @Test
    fun resetComesWithTheFirstFilterAndGoesWhenItIsUsed() {
        val plain = SearchFilters.fromDefaults(emptySet())
        var filters by mutableStateOf(plain)
        rule.mainClock.autoAdvance = false
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                FilterSheetContent(
                    filters = filters,
                    onlineAvailable = false,
                    onToggle = { kind -> filters = filters.toggled(kind) },
                    onToggleOnline = {},
                    onShowHidden = {},
                    onReset = { filters = plain },
                )
            }
        }
        rule.mainClock.advanceTimeByFrame()
        assertNoText("Reset")
        val chipTop = rule.onNodeWithText("Contacts").fetchSemanticsNode().boundsInRoot.top
        rule.onNodeWithText("Contacts").performClick()
        rule.mainClock.advanceTimeBy(600)
        assertTrue(filters.picks(ResultFilter.Contacts))
        assertEquals("Reset must not push the chips", chipTop, rule.onNodeWithText("Contacts").fetchSemanticsNode().boundsInRoot.top, 0.5f)
        rule.onNodeWithText("Reset").performClick()
        rule.mainClock.advanceTimeBy(600)
        assertNoText("Reset")
    }

    @Test
    fun thePillHasOnlyTheFunnelBesideTheMenu() {
        val filters = SearchFilters.fromDefaults(emptySet())
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                Column {
                    LauncherScreen(
                        query = "",
                        sections = sections,
                        onQueryChange = {},
                        onLaunch = { _, _ -> },
                        icons = icons,
                        iconStyleKey = 0,
                        onOpenSettings = {},
                        onShowActions = {},
                        onClose = {},
                        focusReady = false,
                        filters = filters,
                        filterActions = SearchFilterActions({}, {}, {}, {}),
                        imeInset = 300.dp,
                    )
                }
            }
        }
        rule.waitForIdle()
        fun centre(label: String): Float = rule.onNodeWithContentDescription(label).fetchSemanticsNode().boundsInRoot.center.x
        // Both are touch targets of the same width, side by side with no gap.
        assertEquals(V2Spacing.touchTarget.value, centre("More options") - centre("Filters"), 0.6f)
        rule.onAllNodesWithContentDescription("hidden items", substring = true).assertCountEquals(0)
    }

    @Test
    fun anOldRatesAgeStandsOutFromItsNote() {
        val note = staleNote("1 USD = 0.9 EUR · ECB rate, 9 Dec · 9 days old", "9 days old", Color.White)
        val span = note.spanStyles.single()
        assertEquals("9 days old", note.text.substring(span.start, span.end))
        assertEquals(Color.White, span.item.color)
    }

    @Test
    fun addToHomeAnswersInTheSamePillWithNothingToUndo() {
        showSearch()
        rule.runOnUiThread { notices.addedToHome(AddToHomeOutcome.Added, query) }
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(400)
        rule.onNodeWithText("Added to Home").assertExists()
        assertNoText("Undo")

        hideWifi()
        rule.onNodeWithText("Undo").assertExists()
        assertNoText("Added to Home")
    }
}
