package com.vijayabaskar.nlauncher.ui.settings

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.TextLayoutResult
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.apps.LauncherProfile
import com.vijayabaskar.nlauncher.apps.ProfileKind
import com.vijayabaskar.nlauncher.backup.Backup
import com.vijayabaskar.nlauncher.backup.BackupCounts
import com.vijayabaskar.nlauncher.backup.BackupMessage
import com.vijayabaskar.nlauncher.backup.BackupRefusal
import com.vijayabaskar.nlauncher.backup.BackupUi
import com.vijayabaskar.nlauncher.backup.RestorePreview
import com.vijayabaskar.nlauncher.homegrid.HomeGrid
import com.vijayabaskar.nlauncher.homegrid.HomeResult
import com.vijayabaskar.nlauncher.icons.IconPack
import com.vijayabaskar.nlauncher.search.ProviderState
import com.vijayabaskar.nlauncher.search.RequiredAccess
import com.vijayabaskar.nlauncher.search.ResultFilter
import com.vijayabaskar.nlauncher.search.SearchProviderId
import com.vijayabaskar.nlauncher.settings.CustomPalette
import com.vijayabaskar.nlauncher.settings.HomeLayout
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.IconShape
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import com.vijayabaskar.nlauncher.settings.PaletteRole
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.settings.colorFor
import com.vijayabaskar.nlauncher.settings.withColor
import com.vijayabaskar.nlauncher.settingsearch.LauncherSettingsSection
import com.vijayabaskar.nlauncher.theme.BuiltInPalettes
import com.vijayabaskar.nlauncher.theme.FontChoice
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.V2Surface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** What the settings pages do with a tap: what they save, what they refuse and what they say. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class SettingsPagesTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val light = ThemeSettings(mode = ThemeMode.Light)

    private fun tap(text: String) {
        rule.onNodeWithText(text).performClick()
        rule.waitForIdle()
    }

    private fun setPage(content: @Composable () -> Unit) {
        rule.setContent { NLauncherTheme(light, surface = V2Surface.Page) { content() } }
        rule.waitForIdle()
    }

    /** One section on a scrolling page, with somewhere for its messages to go. */
    private fun setSection(content: @Composable ColumnScope.() -> Unit) = setPage {
        SettingsMessageHost(modifier = Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), content = content)
        }
    }

    private fun setScreen(
        start: LauncherSettings = LauncherSettings(theme = light),
        section: LauncherSettingsSection? = null,
        iconPacks: List<IconPack> = emptyList(),
        backup: () -> BackupUi = { BackupUi() },
    ): MutableState<LauncherSettings> {
        val settings = mutableStateOf(start)
        setPage {
            SettingsScreen(
                settings = settings.value,
                iconPacks = iconPacks,
                onSettingsChange = { transform -> settings.value = transform(settings.value) },
                onBack = {},
                initialSection = section,
                backup = backup(),
            )
        }
        return settings
    }

    // Appearance

    @Test
    fun aFontTileSavesItsFontAndIsTheOneChosen() {
        val settings = setScreen(section = LauncherSettingsSection.Appearance)

        for ((name, font) in listOf("Serif" to FontChoice.Serif, "Monospace" to FontChoice.Monospace)) {
            rule.onNodeWithText(name).performScrollTo().performClick()
            rule.waitForIdle()

            assertEquals(font, settings.value.theme.font)
            rule.onNodeWithText(name).assertIsSelected()
        }
    }

    @Test
    @Config(qualifiers = "w412dp-h500dp-mdpi")
    fun settingsSearchForTextOpensThePageAtTheFonts() {
        setScreen(section = LauncherSettingsSection.Text)

        val top = rule.onNodeWithText("Serif").getUnclippedBoundsInRoot().top.value
        assertTrue("the font tiles are in the upper half, not at $top", top in 0f..250f)
    }

    @Test
    fun textSizeIsShownAndSavedInPercent() {
        val settings = setScreen(section = LauncherSettingsSection.Appearance)
        val slider = rule.onNode(
            hasContentDescription("Text size", substring = true) and SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress),
        )
        slider.performScrollTo()
        rule.onNodeWithText("100%").assertExists()

        // 70 + 0.68 * 60 is 110.8, between two steps of 5.
        slider.performSemanticsAction(SemanticsActions.SetProgress) { setProgress -> setProgress(0.68f) }
        rule.waitForIdle()

        assertEquals(1.1f, settings.value.theme.textScale, 0f)
        assertEquals("110 percent", slider.fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription))
    }

    @Test
    fun anIconShapeIsPickedFromItsSheet() {
        val settings = setScreen(section = LauncherSettingsSection.Appearance)
        rule.onNodeWithText("Icon shape").performScrollTo().performClick()
        rule.waitForIdle()

        tap("Squircle")

        assertEquals(IconShape.Squircle, settings.value.icons.shape)
        // The sheet is gone and the row says what was picked.
        rule.onNodeWithText("Circle").assertDoesNotExist()
        rule.onNodeWithText("Squircle").assertExists()
    }

    @Test
    fun withNoIconPackInstalledTheRowSaysSoAndOpensNothing() {
        setScreen(section = LauncherSettingsSection.Icons)

        rule.onNodeWithText("Icon pack").performScrollTo().assertIsNotEnabled()
        rule.onNodeWithText("No icon pack is installed").assertExists()
    }

    @Test
    fun anUninstalledIconPackCanBeLeft() {
        val start = LauncherSettings(theme = light)
        val settings = setScreen(
            start = start.copy(icons = start.icons.copy(iconPackPackage = "com.example.gone")),
            section = LauncherSettingsSection.Icons,
        )
        rule.onNodeWithText("Not installed any more").assertExists()
        rule.onNodeWithText("Icon pack").performScrollTo().performClick()
        rule.waitForIdle()

        tap("App icons")

        assertEquals(null, settings.value.icons.iconPackPackage)
    }

    @Test
    fun themedIconsForEveryAppCanBeChosenBeforeMonochromeIcons() {
        val start = LauncherSettings(theme = light)
        val settings = setScreen(start = start.copy(icons = start.icons.copy(themedIcons = false)), section = LauncherSettingsSection.Appearance)

        val was = settings.value.icons.forceThemedIcons
        tap("Themed icons for every app")

        assertEquals(!was, settings.value.icons.forceThemedIcons)
    }

    // The colour picker

    @Test
    fun theOldColourStaysBesideTheNewOneAndTakesItBack() {
        val paper = CustomPalette(id = "custom:paper", name = "Paper", isDark = false, colors = BuiltInPalettes.Light.colors.copy(accent = 0xFF0A66D8.toInt()))
        val palette = mutableStateOf(paper)
        setPage {
            ColorEditorPage(
                palette = palette.value,
                role = PaletteRole.Accent,
                onColorChange = { argb -> palette.value = palette.value.copy(colors = palette.value.colors.withColor(PaletteRole.Accent, argb)) },
            )
        }

        rule.onNode(hasSetTextAction()).performTextReplacement("#112233")
        rule.waitForIdle()
        assertEquals(0xFF112233.toInt(), palette.value.colors.colorFor(PaletteRole.Accent))

        rule.onNodeWithContentDescription("Go back to #0A66D8").performClick()
        rule.waitForIdle()

        assertEquals(0xFF0A66D8.toInt(), palette.value.colors.colorFor(PaletteRole.Accent))
        rule.onNodeWithText("#0A66D8").assertExists()
    }

    // Search

    @Composable
    private fun Search(
        providers: List<Pair<SearchProviderId, ProviderState>> = emptyList(),
        filtersOff: Set<String>? = null,
        onProviderEnabledChange: (SearchProviderId, Boolean) -> Unit = { _, _ -> },
        onFiltersOffChange: (Set<String>) -> Unit = {},
        onAllowAccess: (RequiredAccess) -> Unit = {},
        onWikipediaUrlChange: (String) -> Unit = {},
        searchTile: (@Composable () -> Unit)? = null,
    ) = SearchSection(
        searchEngine = LauncherSettings().searchEngine,
        appListOrder = LauncherSettings().appListOrder,
        learnFromUsage = true,
        onSearchEngineChange = {},
        onAppListOrderChange = {},
        onLearnFromUsageChange = {},
        onClearUsageHistory = {},
        providers = providers,
        onProviderEnabledChange = onProviderEnabledChange,
        onAllowAccess = onAllowAccess,
        filtersOff = filtersOff,
        onFiltersOffChange = onFiltersOffChange,
        onWikipediaUrlChange = onWikipediaUrlChange,
        searchTile = searchTile,
    )

    @Test
    fun turningOffTheLastDefaultFilterIsRefusedAndSaysWhy() {
        val changes = mutableListOf<Set<String>>()
        val allButApps = ResultFilter.entries.filter { kind -> kind != ResultFilter.Apps }.map { kind -> kind.token }.toSet()
        setSection { Search(filtersOff = allButApps, onFiltersOffChange = { off -> changes += off }) }

        rule.onNodeWithText("Apps").performScrollTo().performClick()
        // Not idle: the message leaves on its own once its time is up.
        rule.mainClock.advanceTimeBy(500)

        assertEquals(emptyList<Set<String>>(), changes)
        rule.onNodeWithText("Search needs at least one kind").assertExists()
    }

    @Test
    fun aProviderWithoutAccessOffersAllowAndCanStillBeTurnedOff() {
        val asked = mutableListOf<RequiredAccess>()
        val switched = mutableListOf<Pair<SearchProviderId, Boolean>>()
        setSection {
            Search(
                providers = listOf(SearchProviderId.Contacts to ProviderState.NeedsAccess(RequiredAccess.Contacts)),
                onProviderEnabledChange = { id, isOn -> switched += id to isOn },
                onAllowAccess = { access -> asked += access },
            )
        }

        rule.onNodeWithContentDescription("Allow access to contacts").performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals(listOf(RequiredAccess.Contacts), asked)
        assertEquals("Allow is not the switch", emptyList<Any>(), switched)

        rule.onNodeWithText("Contacts").assertIsOn().performClick()
        rule.waitForIdle()
        assertEquals(listOf(SearchProviderId.Contacts to false), switched)
    }

    @Test
    fun anOnlineProviderSaysWhatItWaitsForAndCanStillBeChosen() {
        val switched = mutableListOf<Pair<SearchProviderId, Boolean>>()
        setSection {
            Search(
                providers = listOf(SearchProviderId.Currency to ProviderState.NeedsOnline),
                onProviderEnabledChange = { id, isOn -> switched += id to isOn },
            )
        }

        rule.onNodeWithText("Turn on online results to use it").performScrollTo().performClick()
        rule.waitForIdle()

        assertEquals(listOf(SearchProviderId.Currency to false), switched)
    }

    @Test
    fun clearingTheHistoryIsTheLastRowOfThePage() {
        setSection {
            Search(
                providers = listOf(SearchProviderId.Currency to ProviderState.Ready),
                searchTile = { SearchTileSection() },
            )
        }

        fun top(text: String) = rule.onNodeWithText(text).getUnclippedBoundsInRoot().top
        assertTrue(top("Clear learned history") > top("Search tile"))
    }

    @Test
    fun aGoodWikiAddressIsSavedOnTheTapAndABadOneKeepsTheDialogOpen() {
        val saved = mutableListOf<String>()
        setSection {
            Search(
                providers = listOf(SearchProviderId.Wikipedia to ProviderState.Ready),
                onWikipediaUrlChange = { url -> saved += url },
            )
        }
        rule.onNodeWithText("Wiki").performScrollTo().performClick()
        rule.waitForIdle()

        rule.onNode(hasSetTextAction()).performTextReplacement("not an address")
        tap("Save")
        rule.onNodeWithText("Use an https address, such as https://wiki.example.org").assertExists()
        assertEquals(emptyList<String>(), saved)

        rule.onNode(hasSetTextAction()).performTextReplacement("https://wiki.example.org")
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        rule.onNodeWithText("Save").performClick()
        assertEquals("before another frame", 1, saved.size)
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()

        assertEquals(1, saved.size)
        rule.onNodeWithText("Wiki to search").assertDoesNotExist()
    }

    // Home and weather

    @Test
    fun aGridWithNoRoomStaysAsItIsAndSaysWhy() {
        val empty = HomeSettings(tiles = emptyList(), layout = HomeLayout(columns = HomeLayout.MAX_COLUMNS, rows = HomeLayout.MAX_ROWS))
        val cells = HomeLayout.MAX_COLUMNS * HomeLayout.MAX_ROWS * HomeSettings.MAX_PAGES
        val crowded = (0 until cells).fold(empty) { current, index ->
            when (val placed = HomeGrid.addingApp(current, "app$index", preferredPage = 0)) {
                is HomeResult.Placed -> placed.home
                else -> current
            }
        }
        val home = mutableStateOf(crowded)
        setPage {
            SettingsMessageHost(modifier = Modifier.fillMaxSize()) {
                SettingsHomeScreenPage(home = home.value, theme = light, onHomeChange = { transform -> home.value = transform(home.value) }, onBack = {})
            }
        }

        // Columns come first on the page, and no row count is as low as this.
        rule.onNodeWithText(HomeLayout.MIN_COLUMNS.toString()).performScrollTo().performClick()
        rule.mainClock.advanceTimeBy(500)

        assertEquals(crowded, home.value)
        rule.onNodeWithText("Not enough room on ${HomeSettings.MAX_PAGES} pages. The grid stays as it is.").assertExists()
    }

    @Test
    fun homesSwitchesEachSaveTheirOwnSetting() {
        val home = mutableStateOf(HomeSettings())
        setPage {
            SettingsHomeScreenPage(home = home.value, theme = light, onHomeChange = { transform -> home.value = transform(home.value) }, onBack = {})
        }
        listOf("Battery", "Hide status bar", "Show all-day events").forEach { label ->
            rule.onNodeWithText(label).performScrollTo().performClick()
            rule.waitForIdle()
        }

        assertEquals(HomeSettings(showBattery = true, hideStatusBar = true, showAllDayEvents = false), home.value)
    }

    /** The weather widget opens this dialog too, and hides it in both callbacks. */
    @Test
    fun aCityHidesItsDialogAndIsUsedOnTheTap() {
        val calls = mutableListOf<String>()
        val open = mutableStateOf(true)
        setPage {
            if (open.value) {
                WeatherCityDialog(
                    searchReady = true,
                    search = { emptyList() },
                    onUse = { place -> calls += "use ${place.latitude}" },
                    onDismiss = {
                        calls += "dismiss"
                        open.value = false
                    },
                )
            }
        }
        rule.onNode(hasSetTextAction()).performTextReplacement("48.86, 2.35")
        rule.waitForIdle()

        rule.mainClock.autoAdvance = false
        rule.onNodeWithText("Search").performClick()
        assertEquals("before another frame", listOf("dismiss", "use 48.86"), calls)
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()

        assertEquals(listOf("dismiss", "use 48.86"), calls)
    }

    @Test
    fun theWeatherWidgetSaysItWaitsForOnlineResultsAndCanStillBeChosen() {
        val home = mutableStateOf(HomeSettings(tiles = emptyList()))
        setSection {
            WeatherSettingsSection(home = home.value, onlineResults = false, onHomeChange = { transform -> home.value = transform(home.value) })
        }
        val was = home.value.weather.enabled

        rule.onNodeWithText("Turn on online results in Search to use it").assertExists()
        tap("Weather widget")

        assertEquals(!was, home.value.weather.enabled)
    }

    // Backup and profiles

    @Test
    fun aConfirmedRestoreIsAppliedAndNotCancelledFirst() {
        val calls = mutableListOf<String>()
        val counts = BackupCounts(
            favorites = 1, hiddenItems = 0, taggedItems = 0, appOverrides = 0, customPalettes = 0, widgets = 0, changedGestures = 0,
        )
        val backup = Backup(settings = LauncherSettings(), createdAtMs = 0L, appVersion = "0.1.0", counts = counts, leftOutEntries = 0)
        val pending = mutableStateOf<RestorePreview?>(RestorePreview(backup, appsNotInstalled = 0, widgetsRemovedHere = 0))
        setScreen(section = LauncherSettingsSection.Backup) {
            BackupUi(
                pending = pending.value,
                onConfirmRestore = {
                    calls += "restore"
                    pending.value = null
                },
                onCancelRestore = {
                    calls += "cancel"
                    pending.value = null
                },
            )
        }

        tap("Replace")

        assertEquals(listOf("restore"), calls)
    }

    @Test
    fun aBackupMessageIsShownOnceAndHandedBack() {
        val message = mutableStateOf<BackupMessage?>(null)
        setScreen(section = LauncherSettingsSection.Backup) {
            BackupUi(message = message.value, onMessageShown = { message.value = null })
        }
        rule.runOnUiThread { message.value = BackupMessage.Restored(widgetsBack = 2, widgetsNotInstalled = 1, widgetsToAddAgain = 3) }
        rule.waitForIdle()

        rule.onNodeWithText("Settings restored. Add 3 widgets again. 1 widget is not on this phone").assertExists()
        assertEquals(null, message.value)
    }

    /** The pill holds two lines, so the longest things the pages say must fit in them. */
    @Test
    fun theLongestMessagesAreNotCutOff() {
        val resources = rule.activity.resources
        val texts = listOf(
            backupMessageText(resources, BackupMessage.Restored(widgetsBack = 0, widgetsNotInstalled = 12, widgetsToAddAgain = 12)),
            backupMessageText(resources, BackupMessage.Saved("nlauncher-backup-2026-12-23-2359.json")),
            backupMessageText(resources, BackupMessage.SaveFailed),
            backupMessageText(resources, BackupMessage.ReadFailed),
            *BackupRefusal.entries.map { reason -> backupMessageText(resources, BackupMessage.Refused(reason)) }.toTypedArray(),
            resources.getString(R.string.settings_home_grid_no_room, HomeSettings.MAX_PAGES),
            resources.getString(R.string.profiles_refused),
            resources.getString(R.string.search_tile_already_added),
        )
        val messages = SettingsMessages()
        setPage { SettingsMessageHost(modifier = Modifier.fillMaxSize(), messages = messages) {} }

        // Shows that the check below can fail.
        val tooLong = List(40) { "word" }.joinToString(" ")
        val cutOff = (texts + tooLong).filter { text ->
            rule.runOnUiThread { messages.show(text) }
            rule.waitForIdle()
            val layouts = mutableListOf<TextLayoutResult>()
            rule.onNodeWithText(text, useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { read -> read(layouts) }
            val layout = layouts.single()
            layout.isLineEllipsized(layout.lineCount - 1)
        }
        assertEquals("cut off", listOf(tooLong), cutOff)
    }

    @Test
    fun aProfileAndroidWillNotPauseSaysSo() {
        val work = LauncherProfile(serial = 10, kind = ProfileKind.Work, isLocked = false)
        setSection {
            ProfilesSection(
                profiles = ProfilesUi(profiles = listOf(work), onSetLocked = { _, _, onRefused -> onRefused() }),
                hiddenFromSearch = emptySet(),
                onShowInSearchChange = { _, _ -> },
            )
        }

        rule.onNodeWithContentDescription("Pause Work").performClick()
        rule.waitForIdle()

        rule.onNodeWithText("Android refused. Make NLauncher the Home app first.").assertExists()
    }
}
