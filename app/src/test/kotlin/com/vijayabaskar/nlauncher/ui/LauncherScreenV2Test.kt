package com.vijayabaskar.nlauncher.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import android.content.ComponentName
import android.os.UserHandle
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import com.vijayabaskar.nlauncher.search.ResultFilter
import com.vijayabaskar.nlauncher.search.SearchFilters
import com.vijayabaskar.nlauncher.search.ContactItem
import com.vijayabaskar.nlauncher.search.FileItem
import androidx.compose.ui.test.isSelected
import com.vijayabaskar.nlauncher.commands.QuickAction
import com.vijayabaskar.nlauncher.commands.WebSearch
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.click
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
                    onLaunch = { _, _ -> },
                    icons = emptyIcons,
                    iconStyleKey = 0,
                    onOpenSettings = {},
                    onShowActions = {},
                    onClose = {},
                )
            }
        }
        rule.onNodeWithText("C").assertExists()
        rule.onAllNodesWithText("Search or ask").assertCountEquals(0)
        rule.onNode(
            SemanticsMatcher("field has a search hint") { node ->
                node.config.contains(SemanticsProperties.HintText)
            },
        ).assertExists()
    }

    @Test
    fun aTagPinnedOverAnOpenListShowsWithItsItems() {
        val apps = (1..30).map { index -> chromeSetting.copy(setting = chromeSetting.setting.copy(id = "setting:$index", title = "App $index")) }
        var shelf by mutableStateOf(TagShelf())
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                LauncherScreen(
                    query = "",
                    sections = listOf(ResultSection(ResultSectionKind.Applications, apps)),
                    onQueryChange = {},
                    onLaunch = { _, _ -> },
                    icons = emptyIcons,
                    iconStyleKey = 0,
                    onOpenSettings = {},
                    onShowActions = {},
                    onClose = {},
                    tagShelf = shelf,
                )
            }
        }
        rule.waitForIdle()
        shelf = TagShelf(tags = listOf("quillwort"), items = mapOf("quillwort" to listOf(wifiSetting)))
        rule.waitForIdle()

        rule.onNodeWithText("quillwort").assertIsDisplayed()
        rule.onNodeWithText("Wi-Fi").assertIsDisplayed()
    }

    @Test
    fun aKeystrokeBeforeItsMatchesArriveKeepsTheListInsteadOfFlashingNoResults() {
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                LauncherScreen(
                    query = "c",
                    sections = listOf(ResultSection(ResultSectionKind.Applications, listOf(chromeSetting))),
                    onQueryChange = {},
                    onLaunch = { _, _ -> },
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
                    onLaunch = { _, _ -> },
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
                    sections = listOf(
                        ResultSection(if (query.isEmpty()) ResultSectionKind.Applications else ResultSectionKind.Results, listOf(chromeSetting)),
                    ),
                    onQueryChange = { query = it },
                    onLaunch = { _, _ -> },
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

    /** Search listing Chrome for "ma" with a map action, which "Apps only" and the other kinds filter out. */
    private fun showQueryWithAnAction() {
        rule.setContent {
            var query by remember { mutableStateOf("ma") }
            var filters by remember { mutableStateOf(SearchFilters.fromDefaults(emptySet())) }
            val sections = listOf(
                ResultSection(ResultSectionKind.Results, listOf(chromeSetting)),
                ResultSection(ResultSectionKind.QuickActions, listOf(QuickActionResult(QuickAction.ShowOnMap(query = query), display = query))),
            )
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                LauncherScreen(
                    query = query,
                    sections = filteredSections(sections, filters),
                    onQueryChange = { query = it },
                    onLaunch = { _, _ -> },
                    icons = emptyIcons,
                    iconStyleKey = 0,
                    onOpenSettings = {},
                    onShowActions = {},
                    onClose = {},
                    filters = filters,
                    filterActions = SearchFilterActions(
                        onToggle = { filters = filters.toggled(it) },
                        onToggleOnline = {},
                        onShowHidden = {},
                        onReset = {},
                    ),
                )
            }
        }
    }

    private fun assertLineShowsActions() {
        rule.onNodeWithContentDescription("Show on map").assertIsDisplayed()
        rule.onAllNodesWithText("Contacts").assertCountEquals(0)
    }

    private fun assertLineShowsFilters() {
        rule.onNodeWithText("Contacts").assertIsDisplayed()
        rule.onAllNodesWithContentDescription("Show on map").assertCountEquals(0)
    }

    @Test
    fun theFunnelSwapsTheActionsForTheFiltersAndBackWithoutMovingTheResults() {
        showQueryWithAnAction()
        assertLineShowsActions()
        val row = rule.onNodeWithText("Chrome").getUnclippedBoundsInRoot()

        rule.onNodeWithContentDescription("Show filters").performClick()
        assertLineShowsFilters()
        assertEquals(row, rule.onNodeWithText("Chrome").getUnclippedBoundsInRoot())

        rule.onNodeWithContentDescription("Show actions").performClick()
        assertLineShowsActions()
        assertEquals(row, rule.onNodeWithText("Chrome").getUnclippedBoundsInRoot())
    }

    @Test
    fun theNextKeystrokeBringsTheActionsBack() {
        showQueryWithAnAction()
        rule.onNodeWithContentDescription("Show filters").performClick()
        assertLineShowsFilters()

        rule.onNode(hasSetTextAction()).performTextReplacement("map")
        rule.waitForIdle()
        assertLineShowsActions()
    }

    @Test
    fun aTapOnAFilterKeepsTheFiltersEvenWhenItBringsTheActionsBack() {
        showQueryWithAnAction()
        rule.onNodeWithContentDescription("Show filters").performClick()
        // Settings only: no actions are left, so the funnel opens the sheet and says kinds are off.
        // The card over the result is called Settings too, but only the chip takes a tap.
        val settingsChip = hasText("Settings") and hasClickAction()
        rule.onNode(settingsChip).performScrollTo().performClick()
        rule.onNodeWithContentDescription("All filters, some kinds off").assertIsDisplayed()

        rule.onNode(settingsChip).performClick()
        rule.onNodeWithContentDescription("Show actions").assertIsDisplayed()
        rule.onAllNodesWithContentDescription("Show on map").assertCountEquals(0)
    }

    @Test
    fun theChipsEndWithOneThatOpensTheSheet() {
        showQueryWithAnAction()
        rule.onNodeWithContentDescription("Show filters").performClick()
        rule.onNodeWithText("All filters").performScrollTo().performClick()
        rule.onNodeWithText("Tap a kind to show only that; tap more to add them.").assertExists()
    }

    @Test
    fun thePillsFunnelSaysThatHiddenItemsShow() {
        val plain = SearchFilters.fromDefaults(emptySet())
        var filters by mutableStateOf(plain)
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                LauncherScreen(
                    query = "",
                    sections = listOf(ResultSection(ResultSectionKind.Applications, listOf(chromeSetting))),
                    onQueryChange = {},
                    onLaunch = { _, _ -> },
                    icons = emptyIcons,
                    iconStyleKey = 0,
                    onOpenSettings = {},
                    onShowActions = {},
                    onClose = {},
                    filters = filters,
                    filterActions = SearchFilterActions(onToggle = {}, onToggleOnline = {}, onShowHidden = {}, onReset = {}),
                )
            }
        }
        rule.onNodeWithContentDescription("Filters").assertIsDisplayed()

        filters = plain.withHiddenShown(true)
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Filters, hidden items shown").assertIsDisplayed()

        filters = plain.toggled(ResultFilter.Apps).withHiddenShown(true)
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Filters, some kinds off, hidden items shown").assertIsDisplayed()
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
                    onLaunch = { _, _ -> },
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
        rule.onNodeWithText("Nothing in files").assertIsDisplayed()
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
                    onLaunch = { _, _ -> },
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
                    onLaunch = { _, _ -> },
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
                    onLaunch = { _, _ -> },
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
        // The card says the kind once, over its rows.
        rule.onNodeWithText("Settings").assertIsDisplayed()
        rule.onAllNodesWithText("Setting").assertCountEquals(0)
    }

    @Test
    fun aLabelsCountSwitchesItsKindOnAndIsAFullTouchTargetOverAShortLabel() {
        val contacts = (1..5).map { index -> ContactResult(ContactItem("c$index", "content://contacts/c$index", "Person $index")) }
        val opened = mutableListOf<ResultFilter>()
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                LauncherScreen(
                    query = "p",
                    sections = listOf(ResultSection(ResultSectionKind.Contacts, contacts, total = 14)),
                    onQueryChange = {},
                    onLaunch = { _, _ -> },
                    icons = emptyIcons,
                    iconStyleKey = 0,
                    onOpenSettings = {},
                    onShowActions = {},
                    onClose = {},
                    filterActions = SearchFilterActions(onToggle = { opened += it }, onToggleOnline = {}, onShowHidden = {}, onReset = {}),
                )
            }
        }
        rule.onNodeWithText("Person 3").assertIsDisplayed()
        rule.onAllNodesWithText("Person 4").assertCountEquals(0)
        val more = rule.onNodeWithContentDescription("Show all 14 in Contacts")
        more.assertHeightIsAtLeast(48.dp)
        more.assertWidthIsAtLeast(48.dp)
        // Past the 30 dp label, over the row under it.
        more.performTouchInput { click(Offset(centerX, bottom - 2f)) }
        assertEquals(listOf(ResultFilter.Contacts), opened)
    }

    @Test
    fun onlyThePhotoEnterOpensIsLitAndTheLastSquareSharesMore() {
        val photos = (1..3).map { index -> FileResult(FileItem("content://media/$index", "Photo $index.jpg", "image/jpeg")) }
        var asked = 0
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                LauncherScreen(
                    query = "p",
                    sections = listOf(ResultSection(ResultSectionKind.Photos, photos)),
                    onQueryChange = {},
                    onLaunch = { _, _ -> },
                    icons = emptyIcons,
                    iconStyleKey = 0,
                    onOpenSettings = {},
                    onShowActions = {},
                    onClose = {},
                    onShareMorePhotos = { asked++ },
                )
            }
        }
        rule.onAllNodes(isSelected()).assertCountEquals(1)
        rule.onNodeWithContentDescription("Photo 1.jpg").assertIsSelected()
        rule.onNodeWithContentDescription("Choose more photos to share").performClick()
        assertEquals(1, asked)
    }

    @Test
    fun noMatchOffersOtherPlacesToSearchAndEnterSearchesTheWeb() {
        val web = CommandResult(WebSearch("Google", "zzz", "https://example.com/?q=zzz"))
        val maps = QuickActionResult(QuickAction.ShowOnMap("zzz"), "zzz")
        val launched = mutableListOf<LauncherResult>()
        var resets = 0
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                LauncherScreen(
                    query = "zzz",
                    sections = listOf(ResultSection(ResultSectionKind.Web, listOf(web, maps))),
                    onQueryChange = {},
                    onLaunch = { result, _ -> launched += result },
                    icons = emptyIcons,
                    iconStyleKey = 0,
                    onOpenSettings = {},
                    onShowActions = {},
                    onClose = {},
                    filters = SearchFilters.fromDefaults(emptySet()).toggled(ResultFilter.Files),
                    filterActions = SearchFilterActions(onToggle = {}, onToggleOnline = {}, onShowHidden = {}, onReset = { resets++ }),
                )
            }
        }
        rule.onNodeWithText("Web search").assertIsSelected()
        rule.onNodeWithText("Maps").assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Selected)).performClick()
        rule.onNodeWithContentDescription("Search Google for zzz").performClick()
        assertEquals(listOf<LauncherResult>(maps, web), launched)
        rule.onNodeWithText("Nothing in files").assertIsDisplayed()
        rule.onNodeWithText("Reset filters").performClick()
        assertEquals(1, resets)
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
                    onLaunch = { _, _ -> },
                    icons = emptyIcons,
                    iconStyleKey = 0,
                    onOpenSettings = {},
                    onShowActions = {},
                    onClose = {},
                    // Picked, so their cards hold every row and the list can be long.
                    filters = SearchFilters.fromDefaults(emptySet()).toggled(ResultFilter.Settings).toggled(ResultFilter.Contacts),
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
        val card = ResultSection(ResultSectionKind.Results, listOf(chromeSetting))
        val contacts = (1..30).map { index -> ContactResult(ContactItem("c$index", "content://contacts/c$index", "Person $index")) }
        var sections by mutableStateOf(listOf(ResultSection(ResultSectionKind.Contacts, contacts)))
        showTypedQuery { sections }
        rule.waitForIdle()

        sections = listOf(card) + sections
        rule.waitForIdle()

        assertFullyShown("Chrome")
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
