package com.vijayabaskar.nlauncher.v2

import com.vijayabaskar.nlauncher.ui.components.samples.V2AZRailSample
import com.vijayabaskar.nlauncher.ui.components.samples.V2AtomStatesSample
import com.vijayabaskar.nlauncher.ui.components.samples.V2ComponentSheet
import com.vijayabaskar.nlauncher.ui.components.samples.V2HomeTilesSample
import com.vijayabaskar.nlauncher.ui.components.samples.V2LauncherComponentsSample
import com.vijayabaskar.nlauncher.ui.components.samples.V2PageComponentsSample
import com.vijayabaskar.nlauncher.ui.components.samples.V2RowStatesSample
import com.vijayabaskar.nlauncher.ui.components.samples.V2SheetPartsSample
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import com.vijayabaskar.nlauncher.theme.ThemeMode
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.hasImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.test.performClick
import org.junit.Ignore
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * v2 screen screenshots. `testDebugUnitTest` verifies the baselines under
 * `app/src/test/screenshots/v2/`; re-record with
 * `./gradlew :app:recordRoborazziDebug --tests '*V2ScreenshotTest*'`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
@Suppress("DEPRECATION")
class V2ScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun home() {
        V2Screenshot.capture(rule = composeRule, screen = "home") { V2HomeFixture() }
    }

    @Test
    fun homeClock() {
        V2Screenshot.capture(rule = composeRule, screen = "home-clock") { V2HomeClockFixture() }
    }

    @Test
    fun homeEdit() {
        V2Screenshot.capture(rule = composeRule, screen = "home-edit") { V2HomeEditFixture() }
    }

    @Test
    fun homeLongPress() {
        V2Screenshot.capture(rule = composeRule, screen = "home-long-press") { V2HomeLongPressFixture() }
    }

    @Test
    fun folderOpen() {
        V2Screenshot.capture(rule = composeRule, screen = "folder-open") { V2FolderOpenFixture() }
    }

    @Test
    fun productionHome() {
        V2Screenshot.capture(rule = composeRule, screen = "home-prod") { ProductionHomeFixture() }
    }

    /** Mid-drag: the page card shrunk, a neighbour peeking, and the other items reflowed around the held widget. */
    @Test
    fun productionHomeDragReflow() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "home-drag-reflow-prod",
            interact = { holdWidgetDrag(this, "Widget", "Chrome") },
        ) { ProductionHomeDragFixture() }
    }

    @Test
    fun productionHomeClockMoved() {
        V2Screenshot.capture(rule = composeRule, screen = "home-clock-moved") { ProductionHomeClockAtFixture(x = 0, y = 4, spanX = 4, spanY = 1) }
    }

    @Test
    fun productionHomeClockResized() {
        V2Screenshot.capture(rule = composeRule, screen = "home-clock-resized") { ProductionHomeClockAtFixture(x = 2, y = 3, spanX = 2, spanY = 2) }
    }

    @Test
    fun productionHomeBadges() {
        V2Screenshot.capture(rule = composeRule, screen = "home-badges-prod") { ProductionHomeBadgesFixture() }
    }

    @Test
    fun productionHomeBadgesLightWallpaper() {
        V2Screenshot.capture(rule = composeRule, screen = "home-badges-prod", lightWallpaper = true) { ProductionHomeBadgesFixture() }
    }

    @Test
    fun productionHomeEdit() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "home-edit-prod",
            interact = { openEditMode(this) },
        ) { ProductionHomeEditFixture() }
    }

    @Test
    fun productionHomeLightWallpaper() {
        V2Screenshot.capture(rule = composeRule, screen = "home-prod", lightWallpaper = true) { ProductionHomeFixture() }
    }

    /** A light dim: the pale wallpaper still reads light, so Home keeps its dark ink. */
    @Test
    fun productionHomeLightDimLightWallpaper() {
        V2Screenshot.capture(rule = composeRule, screen = "home-prod-dim-25", lightWallpaper = true) {
            CompositionLocalProvider(LocalFixtureWallpaperDim provides 25) { ProductionHomeFixture() }
        }
    }

    /** Just past where the dim turns the pale wallpaper dark (about 38%): the light ink's worst case. */
    @Test
    fun productionHomeFlipDimLightWallpaper() {
        V2Screenshot.capture(rule = composeRule, screen = "home-prod-dim-40", lightWallpaper = true) {
            CompositionLocalProvider(LocalFixtureWallpaperDim provides 40) { ProductionHomeFixture() }
        }
    }

    /** A strong dim turns the pale wallpaper dark, so Home switches to its light ink. */
    @Test
    fun productionHomeStrongDimLightWallpaper() {
        V2Screenshot.capture(rule = composeRule, screen = "home-prod-dim-60", lightWallpaper = true) {
            CompositionLocalProvider(LocalFixtureWallpaperDim provides 60) { ProductionHomeFixture() }
        }
    }

    @Test
    fun productionHomeEditLightWallpaper() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "home-edit-prod",
            lightWallpaper = true,
            interact = { openEditMode(this) },
        ) { ProductionHomeEditFixture() }
    }

    @Test
    fun productionHomeLongPress() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "home-long-press-prod",
            interact = { openTileMenu(this) },
        ) { ProductionHomeLongPressFixture() }
    }

    @Test
    fun homePillOverflowProduction() {
        V2Screenshot.capture(rule = composeRule, screen = "home-pill-overflow-production") {
            ProductionHomeFixture()
        }
    }

    @Test
    fun homeOverflowMenuProduction() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "home-overflow-menu-production",
            interact = {
                onNodeWithContentDescription("More options").performClick()
            },
        ) { ProductionHomeFixture() }
    }

    /**
     * Home's overlays at API 30, where nothing blurs, so Home stays sharp behind each overlay and its
     * own surface can be judged against it.
     */
    @Test
    @Config(sdk = [30])
    fun homeMenuProduction() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "home-menu-production",
            interact = { openHomeMenu(this) },
        ) { ProductionHomeFixture() }
    }

    @Test
    @Config(sdk = [30])
    fun homeMenuCornerProduction() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "home-menu-corner-production",
            interact = { openHomeMenu(this, androidx.compose.ui.geometry.Offset(380f, 640f)) },
        ) { ProductionHomeFixture() }
    }

    @Test
    @Config(sdk = [30])
    fun folderOpenFallbackProduction() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "folder-open-fallback-production",
            interact = { openWorkFolder(this) },
        ) { ProductionFolderOpenFixture() }
    }

    @Test
    @Config(sdk = [30])
    fun homeOverflowMenuFallbackProduction() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "home-overflow-menu-fallback-production",
            interact = { onNodeWithContentDescription("More options").performClick() },
        ) { ProductionHomeFixture() }
    }

    @Test
    @Config(sdk = [30])
    fun homeLongPressFallbackProduction() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "home-long-press-fallback-production",
            interact = { openTileMenu(this) },
        ) { ProductionHomeLongPressFixture() }
    }

    @Test
    fun homeLongPressShortcutsProduction() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "home-long-press-shortcuts-production",
            interact = { openTileMenu(this) },
        ) { ProductionHomeShortcutsFixture() }
    }

    @Test
    fun homeLongPressShortcutsLight() {
        captureLightHome("home-long-press-shortcuts-light", { openTileMenu(this) }) { ProductionHomeShortcutsFixture() }
    }

    @Test
    fun homeMenuLight() {
        captureLightHome("home-menu-light", { openHomeMenu(this) }) { ProductionHomeFixture() }
    }

    @Test
    fun homeOverflowMenuLight() {
        captureLightHome("home-overflow-menu-light", { onNodeWithContentDescription("More options").performClick() }) {
            ProductionHomeFixture()
        }
    }

    @Test
    fun folderMemberLongPressProduction() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "folder-member-long-press-production",
            interact = {
                openWorkFolder(this)
                openTileMenu(this, "Mail")
            },
        ) { ProductionFolderOpenFixture() }
    }

    @Test
    fun homeWidgetLongPressLight() {
        captureLightHome("home-widget-long-press-light", { openWidgetMenu(this) }) { ProductionHomeWidgetFixture() }
    }

    private fun captureLightHome(
        screen: String,
        interact: ComposeContentTestRule.() -> Unit,
        content: @Composable () -> Unit,
    ) {
        V2Screenshot.capture(rule = composeRule, screen = screen, lightWallpaper = true, interact = interact) {
            CompositionLocalProvider(LocalFixtureThemeMode provides ThemeMode.Light, content = content)
        }
    }

    @Test
    fun homeWidgetLongPressProduction() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "home-widget-long-press-production",
            interact = { openWidgetMenu(this) },
        ) { ProductionHomeWidgetFixture() }
    }

    @Test
    fun homeWidgetResizeProduction() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "home-widget-resize-prod",
            interact = { openWidgetResize(this) },
        ) { ProductionHomeWidgetFixture() }
    }

    /** The clock has no plate, so its frame stands off it: no line through the date or the dots. */
    @Test
    fun homeClockResizeProduction() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "home-clock-resize-prod",
            interact = { openClockResize(this) },
        ) { ProductionHomeClockAtFixture(x = 0, y = 4, spanX = 4, spanY = 1) }
    }

    @Test
    fun homeWidgetResizeProductionLightWallpaper() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "home-widget-resize-prod",
            lightWallpaper = true,
            interact = { openWidgetResize(this) },
        ) { ProductionHomeWidgetFixture() }
    }

    @Test
    fun productionFolderOpenLightWallpaper() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "folder-open-prod",
            lightWallpaper = true,
            interact = { openWorkFolder(this) },
        ) { ProductionFolderOpenFixture() }
    }

    @Test
    fun productionFolderOpen() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "folder-open-prod",
            interact = { openWorkFolder(this) },
        ) { ProductionFolderOpenFixture() }
    }

    /** The card on its way out of a large folder's tile: every icon between its slot and its place. */
    @Test
    fun largeFolderOpening() = largeFolder("folder-large-opening-prod") { openLargeWorkFolderPartWay(this, ms = 120) }

    @Test
    fun smallFolderOpening() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "folder-opening-prod",
            interact = { openWorkFolderPartWay(this, ms = 120) },
        ) { ProductionFolderOpenFixture() }
    }

    @Test
    fun largeFolderResize() = largeFolder("folder-large-resize-prod") { openFolderResize(this) }

    private fun largeFolder(screen: String, interact: ComposeContentTestRule.() -> Unit) {
        V2Screenshot.capture(rule = composeRule, screen = screen, interact = interact) { ProductionLargeFolderFixture() }
    }

    /** The page dots show only while the pages move. */
    @Test
    fun homeBetweenPages() {
        V2Screenshot.capture(rule = composeRule, screen = "home-between-pages-prod", interact = { holdBetweenPages(this) }) {
            ProductionHomeFixture()
        }
    }

    @Test
    @Config(qualifiers = "w1700dp-h937dp-mdpi")
    fun componentSheet() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "components-v2",
            widthDp = 1700,
            heightDp = 937,
        ) {
            V2ComponentSheet()
        }
    }

    @Test
    fun launcherComponents() {
        V2Screenshot.capture(rule = composeRule, screen = "v2-launcher-components") {
            V2LauncherComponentsSample()
        }
    }

    @Test
    fun homeTiles() {
        V2Screenshot.capture(rule = composeRule, screen = "v2-home-tiles") {
            V2HomeTilesSample()
        }
    }

    @Test
    fun pageComponents() {
        V2Screenshot.capture(rule = composeRule, screen = "v2-page-components") {
            V2PageComponentsSample()
        }
    }

    @Test
    fun atomStates() {
        V2Screenshot.capture(rule = composeRule, screen = "v2-atom-states") { V2AtomStatesSample(ThemeMode.Dark) }
    }

    @Test
    fun atomStatesLight() {
        V2Screenshot.capture(rule = composeRule, screen = "v2-atom-states-light") { V2AtomStatesSample(ThemeMode.Light) }
    }

    @Test
    fun rowStates() {
        V2Screenshot.capture(rule = composeRule, screen = "v2-row-states") { V2RowStatesSample(ThemeMode.Dark) }
    }

    @Test
    fun rowStatesLight() {
        V2Screenshot.capture(rule = composeRule, screen = "v2-row-states-light") { V2RowStatesSample(ThemeMode.Light) }
    }

    @Test
    fun sheetParts() {
        V2Screenshot.capture(rule = composeRule, screen = "v2-sheet-parts") { V2SheetPartsSample(ThemeMode.Dark) }
    }

    @Test
    fun sheetPartsLight() {
        V2Screenshot.capture(rule = composeRule, screen = "v2-sheet-parts-light") { V2SheetPartsSample(ThemeMode.Light) }
    }

    @Test
    fun wallpaperHarness() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "v2-wallpaper-harness",
            wallpaper = true,
        ) {}
    }

    @Test
    fun searchEmpty() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "search-empty",
            wallpaper = true,
            blurredWallpaper = true,
        ) {
            SearchEmptyFixture()
        }
    }

    @Test
    fun searchResults() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "search-results",
            wallpaper = true,
            blurredWallpaper = true,
        ) {
            SearchResultsFixture()
        }
    }

    @Test
    fun searchCalculator() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "search-calculator",
            wallpaper = true,
            blurredWallpaper = true,
        ) {
            SearchCalculatorFixture()
        }
    }

    @Test
    fun searchAction() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "search-action",
            wallpaper = true,
            blurredWallpaper = true,
        ) {
            SearchActionFixture()
        }
    }

    @Test
    fun searchTags() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "search-tags",
            wallpaper = true,
            blurredWallpaper = true,
        ) {
            SearchTagsFixture()
        }
    }

    @Test
    fun allAppsAToZ() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "all-apps-a-to-z",
            wallpaper = true,
            blurredWallpaper = true,
        ) {
            AllAppsFixture()
        }
    }

    @Test
    @Config(qualifiers = "w200dp-h500dp-mdpi")
    fun azRail() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "v2-az-rail",
            widthDp = 200,
            heightDp = 500,
        ) {
            V2AZRailSample()
        }
    }
    /** Search in the light theme, over [lightWallpaper] or the dark default. */
    private fun lightSearch(screen: String, lightWallpaper: Boolean = false, content: @Composable () -> Unit) {
        V2Screenshot.capture(
            rule = composeRule,
            screen = screen,
            wallpaper = true,
            blurredWallpaper = true,
            lightWallpaper = lightWallpaper,
        ) {
            CompositionLocalProvider(LocalFixtureThemeMode provides ThemeMode.Light, content = content)
        }
    }

    @Test
    fun searchEmptyProductionLightTheme() = lightSearch("search-empty-production-light-theme") { SearchEmptyProductionFixture() }

    @Test
    fun searchEmptyProductionLightThemeLightWallpaper() =
        lightSearch("search-empty-production-light-theme", lightWallpaper = true) { SearchEmptyProductionFixture() }

    @Test
    fun searchResultsProductionLightTheme() = lightSearch("search-results-production-light-theme") { SearchResultsProductionFixture() }

    @Test
    fun searchResultsProductionLightThemeLightWallpaper() =
        lightSearch("search-results-production-light-theme", lightWallpaper = true) { SearchResultsProductionFixture() }

    @Test
    fun searchCalculatorProductionLightTheme() = lightSearch("search-calculator-production-light-theme") { SearchCalculatorProductionFixture() }

    @Test
    fun searchEmptyProduction() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "search-empty-production",
            wallpaper = true,
            blurredWallpaper = true,
        ) {
            SearchEmptyProductionFixture()
        }
    }

    @Test
    fun searchActionSheetProduction() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "search-action-sheet-production",
            wallpaper = true,
            blurredWallpaper = true,
        ) {
            SearchActionSheetProductionFixture()
        }
    }

    /**
     * The tag editor over typed Search results, with the keyboard's band reserved. API 30 draws
     * the scrim fallback instead of the blur, so anything that bled through the sheet would show
     * sharp rather than smeared.
     */
    @Test
    @Ignore("Stale fixture: its action sheet no longer offers Edit tags after the tags rework; rebuild the fixture, then re-record")
    @Config(sdk = [30])
    fun searchTagEditorProduction() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "search-tag-editor-production",
            wallpaper = true,
            blurredWallpaper = true,
            interact = { openTagEditor(this) },
        ) {
            SearchTagEditorProductionFixture()
        }
    }

    @Test
    @Ignore("Stale fixture: its action sheet no longer offers Edit tags after the tags rework; rebuild the fixture, then re-record")
    @Config(sdk = [30])
    fun searchTagEditorTypedProduction() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "search-tag-editor-typed-production",
            wallpaper = true,
            blurredWallpaper = true,
            interact = {
                openTagEditor(this)
                onNode(hasImeAction(ImeAction.Done)).performTextInput("maths, numbers, sum")
            },
        ) {
            SearchTagEditorProductionFixture()
        }
    }

    @Test
    @Config(sdk = [30])
    fun searchActionSheetFallbackProduction() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "search-action-sheet-fallback-production",
            wallpaper = true,
            blurredWallpaper = true,
        ) {
            SearchTagEditorProductionFixture()
        }
    }

    @Test
    fun searchResultsProductionLightWallpaper() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "search-results-production",
            wallpaper = true,
            blurredWallpaper = true,
            lightWallpaper = true,
        ) {
            SearchResultsProductionFixture()
        }
    }

    @Test
    fun searchOneResultProduction() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "search-one-result-production",
            wallpaper = true,
            blurredWallpaper = true,
        ) {
            SearchResultsProductionFixture(resultCount = 1)
        }
    }

    @Test
    fun searchOneResultProductionLightWallpaper() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "search-one-result-production",
            wallpaper = true,
            blurredWallpaper = true,
            lightWallpaper = true,
        ) {
            SearchResultsProductionFixture(resultCount = 1)
        }
    }

    @Test
    fun searchResultsProduction() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "search-results-production",
            wallpaper = true,
            blurredWallpaper = true,
        ) {
            SearchResultsProductionFixture()
        }
    }

    @Test
    fun searchOverflowMenuProduction() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "search-overflow-menu-production",
            wallpaper = true,
            blurredWallpaper = true,
            interact = {
                onNodeWithContentDescription("More options").performClick()
            },
        ) {
            SearchEmptyProductionFixture()
        }
    }

    @Test
    fun searchRowsKindSubtitlesProduction() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "search-rows-kind-subtitles-production",
            wallpaper = true,
            blurredWallpaper = true,
        ) {
            SearchResultsProductionFixture()
        }
    }

    @Test
    fun searchCalculatorProduction() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "search-calculator-production",
            wallpaper = true,
            blurredWallpaper = true,
        ) {
            SearchCalculatorProductionFixture()
        }
    }

    @Test
    fun searchActionProduction() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "search-action-production",
            wallpaper = true,
            blurredWallpaper = true,
        ) {
            SearchActionProductionFixture()
        }
    }

    @Test
    fun searchTagsProduction() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "search-tags-production",
            wallpaper = true,
            blurredWallpaper = true,
        ) {
            SearchTagsProductionFixture()
        }
    }

    @Test
    fun allAppsProduction() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "all-apps-a-to-z-production",
            wallpaper = true,
            blurredWallpaper = true,
        ) {
            AllAppsProductionFixture()
        }
    }

    @Test
    fun allAppsListProduction() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "all-apps-list-production",
            wallpaper = true,
            blurredWallpaper = true,
        ) {
            AllAppsProductionFixture()
        }
    }

    @Test
    fun allAppsGridProduction() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "all-apps-grid-production",
            wallpaper = true,
            blurredWallpaper = true,
        ) {
            AllAppsGridProductionFixture()
        }
    }

    @Test
    fun settingsMain() {
        V2Screenshot.capture(rule = composeRule, screen = "settings") {
            V2SettingsMainSample()
        }
    }

    @Test
    fun settingsAppearance() {
        V2Screenshot.capture(rule = composeRule, screen = "settings-appearance") {
            V2SettingsAppearanceSample()
        }
    }

    @Test
    fun settingsHomeScreen() {
        V2Screenshot.capture(rule = composeRule, screen = "settings-home-screen") {
            V2SettingsHomeScreenSample()
        }
    }

    @Test
    fun settingsProduction() {
        V2Screenshot.capture(rule = composeRule, screen = "settings-production") {
            V2SettingsProductionMainLight()
        }
    }

    @Test
    fun settingsProductionDark() {
        V2Screenshot.capture(rule = composeRule, screen = "settings-production-dark") {
            V2SettingsProductionMainDark()
        }
    }

    @Test
    fun settingsOverflowMenuLight() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "settings-overflow-menu-light",
            interact = { onNodeWithContentDescription("More options").performClick() },
        ) { V2SettingsProductionMainLight() }
    }

    @Test
    fun settingsOverflowMenuDark() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "settings-overflow-menu-dark",
            interact = { onNodeWithContentDescription("More options").performClick() },
        ) { V2SettingsProductionMainDark() }
    }

    @Test
    fun settingsAppearanceProduction() {
        V2Screenshot.capture(rule = composeRule, screen = "settings-appearance-production") {
            V2SettingsProductionAppearanceLight()
        }
    }

    @Test
    fun settingsAppearanceProductionDark() {
        V2Screenshot.capture(rule = composeRule, screen = "settings-appearance-production-dark") {
            V2SettingsProductionAppearanceDark()
        }
    }

    /** The Appearance page scrolled to its palette rows, each with its own glyph. */
    @Test
    fun settingsAppearancePalettesDark() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "settings-appearance-palettes-dark",
            interact = { onNodeWithText("Palette for light").performScrollTo() },
        ) { V2SettingsProductionAppearanceDark() }
    }

    @Test
    fun settingsHomeScreenProduction() {
        V2Screenshot.capture(rule = composeRule, screen = "settings-home-screen-production") {
            V2SettingsProductionHomeScreenLight()
        }
    }

    @Test
    fun settingsHomeScreenProductionDark() {
        V2Screenshot.capture(rule = composeRule, screen = "settings-home-screen-production-dark") {
            V2SettingsProductionHomeScreenDark()
        }
    }

    /** Tall enough for the clock, status bar, calendar and weather rows, which sit below the fold. */
    @Test
    @Config(qualifiers = "w412dp-h1700dp-mdpi")
    fun settingsHomeScreenWhole() {
        V2Screenshot.capture(rule = composeRule, screen = "settings-home-screen-whole", heightDp = 1700) {
            V2SettingsProductionHomeScreenLight()
        }
    }

    @Test
    fun settingsGestures() {
        V2Screenshot.capture(rule = composeRule, screen = "settings-gestures") { V2SettingsGesturesLight() }
    }

    @Test
    fun settingsGesturesDark() {
        V2Screenshot.capture(rule = composeRule, screen = "settings-gestures-dark") { V2SettingsGesturesDark() }
    }

    @Test
    fun settingsSearch() {
        V2Screenshot.capture(rule = composeRule, screen = "settings-search") { V2SettingsSearchLight() }
    }

    @Test
    fun settingsSearchDark() {
        V2Screenshot.capture(rule = composeRule, screen = "settings-search-dark") { V2SettingsSearchDark() }
    }

    @Test
    fun settingsWidgets() {
        V2Screenshot.capture(rule = composeRule, screen = "settings-widgets") { V2SettingsWidgetsLight() }
    }

    @Test
    fun settingsWidgetsGlass() {
        V2Screenshot.capture(rule = composeRule, screen = "settings-widgets-glass") { V2SettingsWidgetsGlassLight() }
    }

    @Test
    fun settingsWidgetsPlaced() {
        V2Screenshot.capture(rule = composeRule, screen = "settings-widgets-placed") { V2SettingsWidgetsPlacedLight() }
    }

    @Test
    fun settingsWidgetsPlacedDark() {
        V2Screenshot.capture(rule = composeRule, screen = "settings-widgets-placed-dark") { V2SettingsWidgetsPlacedDark() }
    }

    @Test
    fun settingsWidgetsDark() {
        V2Screenshot.capture(rule = composeRule, screen = "settings-widgets-dark") { V2SettingsWidgetsDark() }
    }

    @Test
    fun settingsNotifications() {
        V2Screenshot.capture(rule = composeRule, screen = "settings-notifications") { V2SettingsNotificationsLight() }
    }

    @Test
    fun settingsNotificationsDark() {
        V2Screenshot.capture(rule = composeRule, screen = "settings-notifications-dark") { V2SettingsNotificationsDark() }
    }

    @Test
    fun settingsBackup() {
        V2Screenshot.capture(rule = composeRule, screen = "settings-backup") { V2SettingsBackupLight() }
    }

    @Test
    fun settingsBackupDark() {
        V2Screenshot.capture(rule = composeRule, screen = "settings-backup-dark") { V2SettingsBackupDark() }
    }

    @Test
    fun settingsAbout() {
        V2Screenshot.capture(rule = composeRule, screen = "settings-about") { V2SettingsAboutLight() }
    }

    @Test
    fun settingsAboutDark() {
        V2Screenshot.capture(rule = composeRule, screen = "settings-about-dark") { V2SettingsAboutDark() }
    }

    @Test
    fun settingsHiddenApps() {
        V2Screenshot.capture(rule = composeRule, screen = "settings-hidden-apps") { V2SettingsHiddenAppsLight() }
    }

    @Test
    fun settingsHiddenAppsDark() {
        V2Screenshot.capture(rule = composeRule, screen = "settings-hidden-apps-dark") { V2SettingsHiddenAppsDark() }
    }

    @Test
    fun settingsPaletteEditor() {
        V2Screenshot.capture(rule = composeRule, screen = "settings-palette-editor") { V2SettingsPaletteEditorLight() }
    }

    @Test
    fun settingsPaletteEditorDark() {
        V2Screenshot.capture(rule = composeRule, screen = "settings-palette-editor-dark") { V2SettingsPaletteEditorDark() }
    }

    @Test
    fun settingsColorEditor() {
        V2Screenshot.capture(rule = composeRule, screen = "settings-color-editor") { V2SettingsColorEditorLight() }
    }

    @Test
    fun settingsColorEditorDark() {
        V2Screenshot.capture(rule = composeRule, screen = "settings-color-editor-dark") { V2SettingsColorEditorDark() }
    }

    /** Taps the action sheet's Edit tags row to switch it to the tag editor. */
    private fun openTagEditor(rule: androidx.compose.ui.test.junit4.ComposeContentTestRule) {
        rule.onNodeWithText("Edit tags").performClick()
        rule.waitForIdle()
    }
}
