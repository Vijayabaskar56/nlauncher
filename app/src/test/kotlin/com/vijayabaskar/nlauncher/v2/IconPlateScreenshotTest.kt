package com.vijayabaskar.nlauncher.v2

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import com.vijayabaskar.nlauncher.settings.AllAppsLayout
import com.vijayabaskar.nlauncher.settings.HomeLayout
import com.vijayabaskar.nlauncher.theme.ThemeMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Themed app icons through the real painter wherever the launcher draws them: Home with its dock and
 * a folder, Search's list and typed results, and the app grid. The glyphs start at uneven sizes, as
 * a pack's do. Re-record with `./gradlew :app:recordRoborazziDebug --tests '*IconPlateScreenshotTest*'`.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class IconPlateScreenshotTest(private val theme: ThemeMode) {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun homeAndDock() = shot("home") { ProductionHome(layout = HomeLayout(columns = 4, rows = 5, showLabels = true)) }

    @Test
    fun openFolder() = shot("folder", interact = { openWorkFolder(composeRule) }) { ProductionFolderOpenFixture() }

    @Test
    fun searchList() = shot("search-list", blurredWallpaper = true) { SearchEmptyProductionFixture(themedIcons = true) }

    @Test
    fun searchResults() = shot("search-results", blurredWallpaper = true) { SearchResultsProductionFixture(themedIcons = true) }

    @Test
    fun appGrid() = shot("app-grid", blurredWallpaper = true) { AllAppsProductionFixture(AllAppsLayout.Grid, themedIcons = true) }

    private fun shot(name: String, blurredWallpaper: Boolean = false, interact: () -> Unit = {}, content: @Composable () -> Unit) {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "icon-plates-$name-${theme.name.lowercase()}",
            wallpaper = blurredWallpaper,
            blurredWallpaper = blurredWallpaper,
            interact = { interact() },
        ) {
            CompositionLocalProvider(LocalFixtureThemeMode provides theme) { content() }
        }
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun themes(): List<Array<Any>> = listOf(arrayOf(ThemeMode.Dark), arrayOf(ThemeMode.Light))
    }
}
