package com.vijayabaskar.nlauncher.v2

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.vijayabaskar.nlauncher.apps.ProfileKind
import com.vijayabaskar.nlauncher.search.ResultFilter
import com.vijayabaskar.nlauncher.settings.AllAppsLayout
import com.vijayabaskar.nlauncher.theme.ThemeMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Screenshots of Batch 8: the browse view as a list and a grid, with and without profile
 * tabs, the filter sheet, the typed view with the chip line over the keyboard, and the default
 * filters. `testDebugUnitTest` verifies the baselines under `app/src/test/screenshots/v2/`;
 * re-record with `./gradlew :app:recordRoborazziDebug --tests '*FiltersScreenshotTest*'`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class FiltersScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun capture(screen: String, content: @androidx.compose.runtime.Composable () -> Unit) =
        V2Screenshot.capture(rule = composeRule, screen = screen, wallpaper = true, blurredWallpaper = true, content = content)

    /** A finger still on the edge dial, dragged onto [letter]. */
    private fun captureDial(screen: String, letter: Char, light: Boolean = false, content: @androidx.compose.runtime.Composable () -> Unit) =
        V2Screenshot.capture(
            rule = composeRule,
            screen = screen,
            wallpaper = true,
            blurredWallpaper = true,
            lightWallpaper = light,
            interact = {
                onNodeWithContentDescription("Jump to $letter").performTouchInput {
                    down(center + Offset(0f, 20f))
                    moveTo(center)
                }
            },
            content = content,
        )

    @Test
    fun browseList() = capture("filters-browse-list") { FilterBrowseFixture(AllAppsLayout.List) }

    @Test
    fun browseListWithRecents() = capture("filters-browse-list-recents") {
        FilterBrowseFixture(AllAppsLayout.List, withTabs = true, withRecents = true)
    }

    @Test
    fun browseListWorkTab() = capture("filters-browse-list-work") {
        FilterBrowseFixture(AllAppsLayout.List, withTabs = true, profileTab = ProfileKind.Work)
    }

    @Test
    fun dialInTheMiddle() = captureDial("filters-dial-dark", 'G') { FilterBrowseFixture(AllAppsLayout.List, withTabs = true) }

    @Test
    fun dialAtTheTopInLight() = captureDial("filters-dial-light", 'A', light = true) {
        FilterBrowseFixture(AllAppsLayout.List, withTabs = true, mode = ThemeMode.Light)
    }

    @Test
    fun dialWithTheKeyboardUp() = captureDial("filters-dial-keyboard", 'K') { FilterBrowseFixture(AllAppsLayout.List, keyboardUp = true) }

    @Test
    fun dialOverTheGrid() = captureDial("filters-dial-grid", 'C') { FilterBrowseFixture(AllAppsLayout.Grid) }

    @Test
    fun dialWithFewLetters() = captureDial("filters-dial-few", 'S') {
        FilterBrowseFixture(AllAppsLayout.List, withTabs = true, profileTab = ProfileKind.Work)
    }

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
    fun typedWithActionsOnTheLine() = capture("filters-typed-pills") { FilterTypedFixture(withPills = true) }

    @Test
    fun typedWithActionsSwappedForFilters() = V2Screenshot.capture(
        rule = composeRule,
        screen = "filters-typed-pills-swapped",
        wallpaper = true,
        blurredWallpaper = true,
        interact = { onNodeWithContentDescription("Show filters").performClick() },
    ) { FilterTypedFixture(withPills = true) }

    @Test
    fun countsInTheList() = capture("counts-list") {
        FilterBrowseFixture(AllAppsLayout.List, withTabs = true, counts = SomeCounts + ("Authenticator" to 128))
    }

    @Test
    fun countsInTheListInLight() = V2Screenshot.capture(
        rule = composeRule,
        screen = "counts-list",
        wallpaper = true,
        blurredWallpaper = true,
        lightWallpaper = true,
    ) { FilterBrowseFixture(AllAppsLayout.List, withTabs = true, mode = ThemeMode.Light, counts = SomeCounts) }

    @Test
    fun countsInTheGrid() = capture("counts-grid") { FilterBrowseFixture(AllAppsLayout.Grid, counts = SomeCounts) }

    /** The narrowest tiles with the widest count, on a line's last tile, where the list ends. */
    @Test
    fun countsInTheGridOfSix() = capture("counts-grid-6") {
        FilterBrowseFixture(AllAppsLayout.Grid, columns = 6, counts = SomeCounts + mapOf("BitChord" to 128, "Beeper" to 128))
    }

    @Test
    fun countsWhileTyping() = capture("counts-typed") { FilterTypedFixture(counts = mapOf("Maps" to 12, "Mail" to 4, "Messages" to 128)) }

    @Test
    fun browseKeyboardUp() = capture("filters-browse-keyboard") { FilterBrowseFixture(AllAppsLayout.Grid, keyboardUp = true) }

    @Test
    fun browseWithHiddenItemsShown()= capture("filters-browse-hidden") {
        FilterBrowseFixture(AllAppsLayout.List, filters = com.vijayabaskar.nlauncher.search.SearchFilters.fromDefaults(emptySet()).withHiddenShown(true))
    }

    @Test
    fun gridFourWithRecents() = capture("filters-browse-grid-4-recents") { FilterBrowseFixture(AllAppsLayout.Grid, columns = 4, withRecents = true) }

    @Test
    fun gridSixWithRecents() = capture("filters-browse-grid-6-recents") { FilterBrowseFixture(AllAppsLayout.Grid, columns = 6, withRecents = true) }

    @Test
    fun defaultFiltersSettings() = V2Screenshot.capture(rule = composeRule, screen = "filters-settings-defaults") { DefaultFiltersSettingsFixture() }

    private companion object {
        val SomeCounts = mapOf("Phone" to 2, "Beeper" to 1, "Calendar" to 1, "Chats" to 3, "Messages" to 12)
    }
}
