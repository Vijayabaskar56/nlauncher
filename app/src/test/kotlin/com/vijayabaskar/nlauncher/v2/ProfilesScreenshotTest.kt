package com.vijayabaskar.nlauncher.v2

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import com.vijayabaskar.nlauncher.pinning.PinKind
import com.vijayabaskar.nlauncher.settings.ThemeMode
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Opt-in screenshots of profiles, the pin confirm sheet and the Search tile row, light and dark:
 * `./gradlew :app:recordRoborazziDebug --tests '*ProfilesScreenshotTest*'`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class ProfilesScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun requireRecording() {
        assumeTrue(
            "profile screenshots record only through recordRoborazziDebug",
            System.getProperty("roborazzi.test.record") == "true",
        )
    }

    @Test
    fun profilesPageDark() = capture("profiles-page-dark") { ProfilesPageFixture(ThemeMode.Dark) }

    @Test
    fun profilesPageLight() = capture("profiles-page-light") { ProfilesPageFixture(ThemeMode.Light) }

    @Test
    fun profilesPagePrivateLockedDark() = capture("profiles-page-private-locked-dark") {
        ProfilesPageFixture(ThemeMode.Dark, privateLocked = true)
    }

    @Test
    fun pinShortcutSheetDark() = capture("pin-sheet-shortcut-dark", wallpaper = true) { PinSheetFixture(ThemeMode.Dark, PinKind.Shortcut) }

    @Test
    fun pinShortcutSheetLight() = capture("pin-sheet-shortcut-light", wallpaper = true) { PinSheetFixture(ThemeMode.Light, PinKind.Shortcut) }

    @Test
    fun pinWidgetSheetDark() = capture("pin-sheet-widget-dark", wallpaper = true) { PinSheetFixture(ThemeMode.Dark, PinKind.Widget) }

    @Test
    fun pinSheetAsShownDark() = capture("pin-sheet-real-dark", wallpaper = true) { RealPinSheetFixture(ThemeMode.Dark) }

    @Test
    fun workBadgedRowsDark() = capture("work-badged-rows-dark", wallpaper = true, blurred = true) { WorkBadgedRowFixture(ThemeMode.Dark) }

    @Test
    fun searchTileRowDark() = capture("search-tile-row-dark") { SearchTileRowFixture(ThemeMode.Dark) }

    private fun capture(screen: String, wallpaper: Boolean = false, blurred: Boolean = false, content: @Composable () -> Unit) {
        V2Screenshot.capture(rule = composeRule, screen = screen, wallpaper = wallpaper, blurredWallpaper = blurred, content = content)
    }
}
