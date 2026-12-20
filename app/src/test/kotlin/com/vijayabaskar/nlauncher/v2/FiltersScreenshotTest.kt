package com.vijayabaskar.nlauncher.v2

import androidx.compose.ui.test.junit4.createComposeRule
import com.vijayabaskar.nlauncher.apps.ProfileKind
import com.vijayabaskar.nlauncher.search.ResultFilter
import com.vijayabaskar.nlauncher.settings.AllAppsLayout
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Opt-in screenshots of Batch 8: the browse view as a list and a grid, with and without profile
 * tabs, the filter sheet, the typed view with the chip line over the keyboard, and the default
 * filters: `./gradlew :app:recordRoborazziDebug --tests '*FiltersScreenshotTest*'`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class FiltersScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun requireRecording() {
        assumeTrue(
            "filter screenshots record only through recordRoborazziDebug",
            System.getProperty("roborazzi.test.record") == "true",
        )
    }

    private fun capture(screen: String, content: @androidx.compose.runtime.Composable () -> Unit) =
        V2Screenshot.capture(rule = composeRule, screen = screen, wallpaper = true, blurredWallpaper = true, content = content)

    @Test
    fun browseList() = capture("filters-browse-list") { FilterBrowseFixture(AllAppsLayout.List) }

    @Test
    fun browseGrid() = capture("filters-browse-grid") { FilterBrowseFixture(AllAppsLayout.Grid) }

    @Test
    fun browseGridSixColumns() = capture("filters-browse-grid-6") { FilterBrowseFixture(AllAppsLayout.Grid, columns = 6) }

    @Test
    fun browseListWithTabs() = capture("filters-browse-list-tabs") { FilterBrowseFixture(AllAppsLayout.List, withTabs = true) }

    @Test
    fun browseGridWithTabs() = capture("filters-browse-grid-tabs") { FilterBrowseFixture(AllAppsLayout.Grid, withTabs = true) }

    @Test
    fun browseGridWorkTab() = capture("filters-browse-grid-work") { FilterBrowseFixture(AllAppsLayout.Grid, withTabs = true, profileTab = ProfileKind.Work) }

    @Test
    fun browsePrivateLocked() = capture("filters-browse-private-locked") { FilterBrowseFixture(AllAppsLayout.Grid, withTabs = true, profileTab = ProfileKind.Private) }

    @Test
    fun filterSheet() = capture("filters-sheet") {
        FilterBrowseFixture(AllAppsLayout.Grid, filters = AppsOnly.toggled(ResultFilter.Contacts), sheetOpen = true)
    }

    @Test
    fun typedWithChips() = capture("filters-typed") { FilterTypedFixture() }

    @Test
    fun typedAppsOnly() = capture("filters-typed-apps-only") { FilterTypedFixture(AppsOnly) }

    @Test
    fun typedWithPillsAndChips() = capture("filters-typed-pills") { FilterTypedFixture(withPills = true) }

    @Test
    fun browseKeyboardUp() = capture("filters-browse-keyboard") { FilterBrowseFixture(AllAppsLayout.Grid, keyboardUp = true) }

    @Test
    fun browseEyeShowsHidden() = capture("filters-browse-hidden") {
        FilterBrowseFixture(AllAppsLayout.List, filters = com.vijayabaskar.nlauncher.search.SearchFilters.fromDefaults(emptySet()).withHiddenShown(true))
    }

    @Test
    fun gridFourWithRecents() = capture("filters-browse-grid-4-recents") { FilterBrowseFixture(AllAppsLayout.Grid, columns = 4, withRecents = true) }

    @Test
    fun gridSixWithRecents() = capture("filters-browse-grid-6-recents") { FilterBrowseFixture(AllAppsLayout.Grid, columns = 6, withRecents = true) }

    @Test
    fun defaultFiltersSettings() = V2Screenshot.capture(rule = composeRule, screen = "filters-settings-defaults") { DefaultFiltersSettingsFixture() }
}
