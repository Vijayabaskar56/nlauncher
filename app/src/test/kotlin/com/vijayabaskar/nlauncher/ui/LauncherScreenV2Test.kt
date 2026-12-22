package com.vijayabaskar.nlauncher.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import android.content.ComponentName
import android.os.UserHandle
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import com.vijayabaskar.nlauncher.search.ResultFilter
import com.vijayabaskar.nlauncher.search.SearchFilters
import com.vijayabaskar.nlauncher.search.WebsiteItem
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.apps.AppShortcut
import com.vijayabaskar.nlauncher.apps.InstalledApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import com.vijayabaskar.nlauncher.commands.CurrencyConversion
import java.time.LocalDate
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.settingsearch.LauncherSettingsSection
import com.vijayabaskar.nlauncher.settingsearch.SettingCategory
import com.vijayabaskar.nlauncher.settingsearch.SettingDestination
import com.vijayabaskar.nlauncher.settingsearch.SettingTarget
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Surface
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class LauncherScreenV2Test {
    @get:Rule
    val rule = createComposeRule()

    private val chromeSetting = SettingResult(
        SettingDestination(
            id = "setting:chrome",
            title = "Chrome",
            keywords = emptyList(),
            target = SettingTarget.Launcher(LauncherSettingsSection.Search),
            category = SettingCategory.System,
        ),
    )

    private val wifiSetting = SettingResult(
        SettingDestination(
            id = "setting:wifi",
            title = "Wi-Fi",
            keywords = emptyList(),
            target = SettingTarget.Launcher(LauncherSettingsSection.Search),
            category = SettingCategory.Network,
        ),
    )

    private val emptyIcons = RowIcons(cached = { _, _ -> null }, lastShown = { null }, load = { _, _ -> null })

    @Test
    fun blankSearchShowsApplicationsHeadingAndPlaceholderHint() {
        var query by mutableStateOf("")
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                LauncherScreen(
                    query = query,
                    sections = listOf(ResultSection(ResultSectionKind.Applications, listOf(chromeSetting))),
                    onQueryChange = { query = it },
                    onLaunch = {},
                    icons = emptyIcons,
                    iconStyleKey = 0,
                    onOpenSettings = {},
                    onShowActions = {},
                    onClose = {},
                )
            }
        }
        rule.onNodeWithText("Apps").assertExists()
        rule.onAllNodesWithText("Search or ask").assertCountEquals(0)
        rule.onNode(
            SemanticsMatcher("field has a search hint") { node ->
                node.config.contains(SemanticsProperties.HintText)
            },
        ).assertExists()
    }

    @Test
    fun aKeystrokeBeforeItsMatchesArriveKeepsTheListInsteadOfFlashingNoResults() {
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                LauncherScreen(
                    query = "c",
                    sections = listOf(ResultSection(ResultSectionKind.Applications, listOf(chromeSetting))),
                    onQueryChange = {},
                    onLaunch = {},
                    icons = emptyIcons,
                    iconStyleKey = 0,
                    onOpenSettings = {},
                    onShowActions = {},
                    onClose = {},
                )
            }
        }
        rule.onAllNodesWithText("Nothing matches “c”").assertCountEquals(0)
        rule.onNodeWithText("Chrome").assertExists()
    }

    @Test
    fun theBrowseListKeptWhileTypingShowsNothingAndComesBackOnClear() {
        var query by mutableStateOf("")
        val browse = listOf(ResultSection(ResultSectionKind.Applications, listOf(chromeSetting, wifiSetting)))
        val matches = listOf(ResultSection(ResultSectionKind.Results, listOf(chromeSetting)))
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                LauncherScreen(
                    query = query,
                    sections = if (query.isEmpty()) browse else matches,
                    onQueryChange = { query = it },
                    onLaunch = {},
                    icons = emptyIcons,
                    iconStyleKey = 0,
                    onOpenSettings = {},
                    onShowActions = {},
                    onClose = {},
                )
            }
        }
        rule.onNodeWithText("Wi-Fi").assertIsDisplayed()

        query = "chr"
        rule.waitForIdle()
        // The browse list stays composed behind the matches, but neither its rows nor its
        // heading reach TalkBack or UI tests.
        rule.onAllNodesWithText("Chrome").assertCountEquals(1)
        rule.onAllNodesWithText("Wi-Fi").assertCountEquals(0)
        rule.onAllNodesWithText("Apps").assertCountEquals(0)

        query = ""
        rule.waitForIdle()
        rule.onNodeWithText("Wi-Fi").assertIsDisplayed()
        rule.onAllNodesWithText("Chrome").assertCountEquals(1)
    }

    @Test
    fun theFilterChipsShowOnlyWhileSomethingIsTyped() {
        var query by mutableStateOf("")
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                LauncherScreen(
                    query = query,
                    sections = listOf(ResultSection(ResultSectionKind.Applications, listOf(chromeSetting))),
                    onQueryChange = { query = it },
                    onLaunch = {},
                    icons = emptyIcons,
                    iconStyleKey = 0,
                    onOpenSettings = {},
                    onShowActions = {},
                    onClose = {},
                    filterActions = SearchFilterActions(onToggle = {}, onToggleOnline = {}, onShowHidden = {}, onReset = {}),
                    onlineAvailable = true,
                )
            }
        }
        rule.onAllNodesWithText("Online").assertCountEquals(0)

        query = "c"
        rule.waitForIdle()
        rule.onNodeWithText("Online").assertIsDisplayed()

        query = ""
        rule.waitForIdle()
        rule.onAllNodesWithText("Online").assertCountEquals(0)
    }

    @Test
    fun aListTheFiltersEmptiedOffersToResetThemAndOneTheQueryEmptiedDoesNot() {
        var query by mutableStateOf("zzz")
        var filters by mutableStateOf(SearchFilters.fromDefaults(emptySet()).toggled(ResultFilter.Files))
        var resets = 0
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                LauncherScreen(
                    query = query,
                    sections = emptyList(),
                    onQueryChange = { query = it },
                    onLaunch = {},
                    icons = emptyIcons,
                    iconStyleKey = 0,
                    onOpenSettings = {},
                    onShowActions = {},
                    onClose = {},
                    filters = filters,
                    filterActions = SearchFilterActions(onToggle = {}, onToggleOnline = {}, onShowHidden = {}, onReset = { resets++ }),
                )
            }
        }
        rule.onNodeWithText("Nothing matches “zzz” with these filters").assertIsDisplayed()
        rule.onNodeWithText("Reset filters").performClick()
        assertEquals(1, resets)

        query = ""
        rule.waitForIdle()
        rule.onNodeWithText("Nothing to show with these filters").assertIsDisplayed()
        rule.onNodeWithText("Reset filters").performClick()
        assertEquals(2, resets)

        query = "zzz"
        filters = SearchFilters.fromDefaults(emptySet())
        rule.waitForIdle()
        rule.onNodeWithText("Nothing matches “zzz”").assertIsDisplayed()
        rule.onAllNodesWithText("Reset filters").assertCountEquals(0)
    }

    @Test
    fun theOverflowMenuOffersSettingsAndAllAppsAndTheLeadingMarkIsDecorative() {
        var settingsOpened = false
        var allAppsOpened = false
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                LauncherScreen(
                    query = "",
                    sections = emptyList(),
                    onQueryChange = {},
                    onLaunch = {},
                    icons = emptyIcons,
                    iconStyleKey = 0,
                    onOpenSettings = { settingsOpened = true },
                    onShowActions = {},
                    onClose = {},
                    onOpenAllApps = { allAppsOpened = true },
                )
            }
        }
        rule.onAllNodesWithContentDescription("Assistant mark").assertCountEquals(0)
        rule.onAllNodesWithContentDescription("Settings").assertCountEquals(0)
        rule.onNodeWithContentDescription("More options").performClick()
        rule.onNodeWithContentDescription("Settings").performClick()
        assertTrue(settingsOpened)

        rule.onNodeWithContentDescription("More options").performClick()
        rule.onNodeWithContentDescription("All apps").performClick()
        assertTrue(allAppsOpened)
    }

    @Test
    fun aRowKindJoinsItsSubtitleOnTheSecondLine() {
        val app = InstalledApp(
            component = ComponentName("com.example.chrome", "com.example.chrome.MainActivity"),
            user = UserHandle.getUserHandleForUid(0),
            userSerial = 0L,
            label = "Chrome",
        )
        val shortcut = AppShortcut(
            packageName = app.component.packageName,
            shortcutId = "incognito",
            user = app.user,
            userSerial = app.userSerial,
            label = "New incognito tab",
            activity = app.component,
        )
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                LauncherScreen(
                    query = "",
                    sections = listOf(ResultSection(ResultSectionKind.Applications, listOf(ShortcutResult(shortcut, app)))),
                    onQueryChange = {},
                    onLaunch = {},
                    icons = emptyIcons,
                    iconStyleKey = 0,
                    onOpenSettings = {},
                    onShowActions = {},
                    onClose = {},
                )
            }
        }
        rule.onNodeWithText("Shortcut").assertIsDisplayed()
        rule.onNodeWithText("Chrome").assertIsDisplayed()
        // The kind starts under the title, not at the trailing edge.
        assertTrue(rule.onNodeWithText("Shortcut").getUnclippedBoundsInRoot().left < 150.dp)
    }

    @Test
    fun typedQueryShowsEnterButtonWithTopResultDescription() {
        var query by mutableStateOf("ch")
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                LauncherScreen(
                    query = query,
                    sections = listOf(ResultSection(ResultSectionKind.Results, listOf(chromeSetting, wifiSetting))),
                    onQueryChange = { query = it },
                    onLaunch = {},
                    icons = emptyIcons,
                    iconStyleKey = 0,
                    onOpenSettings = {},
                    onShowActions = {},
                    onClose = {},
                )
            }
        }
        rule.onNodeWithContentDescription("Open Chrome").assertExists()
        rule.onNodeWithText("Chrome").assertExists()
        // The best match draws a keycap instead of its kind, but still says it to screen readers.
        rule.onAllNodesWithText("Setting").assertCountEquals(2)
    }

    private val currencyAnswer = ResultSection(
        ResultSectionKind.Answer,
        listOf(CommandResult(CurrencyConversion("100 USD", "93.42 EUR", "1 USD = 0.9342 EUR", LocalDate.of(2026, 12, 21)))),
    )

    private fun settingRows(count: Int): List<LauncherResult> = List(count) { index ->
        SettingResult(
            SettingDestination(
                id = "setting:row$index",
                title = "Setting row $index",
                keywords = emptyList(),
                target = SettingTarget.Launcher(LauncherSettingsSection.Search),
                category = SettingCategory.System,
            ),
        )
    }

    private fun showTypedQuery(sections: () -> List<ResultSection>) {
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                LauncherScreen(
                    query = "100 usd in eur",
                    sections = sections(),
                    onQueryChange = {},
                    onLaunch = {},
                    icons = emptyIcons,
                    iconStyleKey = 0,
                    onOpenSettings = {},
                    onShowActions = {},
                    onClose = {},
                )
            }
        }
    }

    private fun assertFullyShown(text: String) {
        val node = rule.onNodeWithText(text)
        node.assertIsDisplayed()
        val shown = node.fetchSemanticsNode().boundsInRoot
        val whole = node.getUnclippedBoundsInRoot()
        with(rule.density) {
            assertEquals("$text is cut off: shown $shown of $whole", (whole.bottom - whole.top).toPx(), shown.height, 1f)
        }
    }

    @Test
    fun anAnswerThatArrivesAfterTheListSettledShowsWholeAboveTheField() {
        var sections by mutableStateOf(listOf(ResultSection(ResultSectionKind.Results, settingRows(3))))
        showTypedQuery { sections }
        rule.waitForIdle()

        sections = listOf(currencyAnswer) + sections
        rule.waitForIdle()

        assertFullyShown("93.42 EUR")
    }

    @Test
    fun anAnswerThatArrivesAfterALongListSettledShowsWholeAboveTheField() {
        var sections by mutableStateOf(listOf(ResultSection(ResultSectionKind.Results, settingRows(30))))
        showTypedQuery { sections }
        rule.waitForIdle()

        sections = listOf(currencyAnswer) + sections
        rule.waitForIdle()

        assertFullyShown("93.42 EUR")
    }

    @Test
    fun anAnswerThatTipsAFullListOverTheFoldShowsWholeAboveTheField() {
        // Grow the rows (they join at the top) until the list scrolls, then take one off: the rows
        // just fit, so the list could not scroll before the answer came.
        val rows = settingRows(40)
        var count by mutableStateOf(1)
        var withAnswer by mutableStateOf(false)
        showTypedQuery {
            val matches = ResultSection(ResultSectionKind.Results, rows.take(count))
            if (withAnswer) listOf(currencyAnswer, matches) else listOf(matches)
        }
        val scrollable = SemanticsMatcher("scrolls") { node ->
            node.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange)?.let { range -> range.maxValue() > 0f } == true
        }
        while (rule.onAllNodes(scrollable).fetchSemanticsNodes().isEmpty()) {
            count++
            rule.waitForIdle()
        }
        count--
        rule.waitForIdle()
        rule.onAllNodes(scrollable).assertCountEquals(0)

        withAnswer = true
        rule.waitForIdle()

        assertFullyShown("93.42 EUR")
    }

    @Test
    fun aCardThatArrivesLateUnderTheRowsShowsWhole() {
        val card = ResultSection(ResultSectionKind.Websites, listOf(WebsiteResult(WebsiteItem("https://example.com", "Example site"))))
        var sections by mutableStateOf(listOf(ResultSection(ResultSectionKind.Web, settingRows(30))))
        showTypedQuery { sections }
        rule.waitForIdle()

        sections = listOf(card) + sections
        rule.waitForIdle()

        assertFullyShown("Example site")
    }

    @Test
    fun aListTheUserScrolledAwayFromStaysPutWhenAnAnswerArrives() {
        var sections by mutableStateOf(listOf(ResultSection(ResultSectionKind.Results, settingRows(30))))
        showTypedQuery { sections }
        rule.waitForIdle()
        rule.onNodeWithText("Setting row 3").performTouchInput { swipeDown() }
        rule.waitForIdle()
        val before = rule.onNodeWithText("Setting row 12").getUnclippedBoundsInRoot()

        sections = listOf(currencyAnswer) + sections
        rule.waitForIdle()

        rule.onAllNodesWithText("93.42 EUR").assertCountEquals(0)
        assertEquals(before, rule.onNodeWithText("Setting row 12").getUnclippedBoundsInRoot())
    }
}
