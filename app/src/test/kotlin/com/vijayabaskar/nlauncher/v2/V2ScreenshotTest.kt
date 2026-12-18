package com.vijayabaskar.nlauncher.v2

import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Opt-in v2 screenshot recording. The normal unit test gate skips these tests; run
 * `./gradlew :app:recordRoborazziDebug --tests '*V2ScreenshotTest*'` to write PNGs into
 * `app/build/outputs/roborazzi/v2/` and then `scripts/v2-diff.sh <screen>` to compare.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
@Suppress("DEPRECATION")
class V2ScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun requireRecording() {
        assumeTrue(
            "v2 screenshots record only through recordRoborazziDebug",
            System.getProperty("roborazzi.test.record") == "true",
        )
    }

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
}
