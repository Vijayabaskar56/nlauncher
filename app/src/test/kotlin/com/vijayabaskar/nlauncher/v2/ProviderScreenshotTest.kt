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
 * Opt-in screenshots of the provider rows, the access row and the Search settings sources, like
 * [V2ScreenshotTest]: `./gradlew :app:recordRoborazziDebug --tests '*ProviderScreenshotTest*'`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class ProviderScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun requireRecording() {
        assumeTrue(
            "provider screenshots record only through recordRoborazziDebug",
            System.getProperty("roborazzi.test.record") == "true",
        )
    }

    @Test
    fun searchLocalProviders() {
        V2Screenshot.capture(rule = composeRule, screen = "search-providers-local", wallpaper = true, blurredWallpaper = true) {
            SearchLocalProvidersFixture()
        }
    }

    @Test
    fun searchLocalProvidersLight() {
        V2Screenshot.capture(rule = composeRule, screen = "search-providers-local-light", wallpaper = true, blurredWallpaper = true) {
            SearchLocalProvidersLightFixture()
        }
    }

    @Test
    fun contactActionPanel() {
        V2Screenshot.capture(rule = composeRule, screen = "search-contact-actions", wallpaper = true, blurredWallpaper = true) {
            ContactActionPanelFixture()
        }
    }

    @Test
    fun searchOnlineProviders() {
        V2Screenshot.capture(rule = composeRule, screen = "search-providers-online", wallpaper = true, blurredWallpaper = true) {
            SearchOnlineProvidersFixture()
        }
    }

    @Test
    fun searchAccessRow() {
        V2Screenshot.capture(rule = composeRule, screen = "search-access-row", wallpaper = true, blurredWallpaper = true) {
            SearchAccessRowFixture()
        }
    }

    @Test
    fun searchAccessRowLight() {
        V2Screenshot.capture(rule = composeRule, screen = "search-access-row-light", wallpaper = true, blurredWallpaper = true) {
            SearchAccessRowLightFixture()
        }
    }

    @Test
    @Config(qualifiers = TALL_SCREEN)
    fun settingsSearchRegistered() {
        V2Screenshot.capture(rule = composeRule, screen = "settings-search-registered", heightDp = SETTINGS_HEIGHT_DP) {
            V2SettingsSearchRegisteredLight()
        }
    }

    @Test
    @Config(qualifiers = TALL_SCREEN)
    fun settingsSearchRegisteredDark() {
        V2Screenshot.capture(rule = composeRule, screen = "settings-search-registered-dark", heightDp = SETTINGS_HEIGHT_DP) {
            V2SettingsSearchRegisteredDark()
        }
    }

    @Test
    @Config(qualifiers = TALL_SCREEN)
    fun settingsSearchProviders() {
        V2Screenshot.capture(rule = composeRule, screen = "settings-search-providers", heightDp = SETTINGS_HEIGHT_DP) {
            V2SettingsSearchProvidersLight()
        }
    }

    @Test
    @Config(qualifiers = TALL_SCREEN)
    fun settingsSearchProvidersDark() {
        V2Screenshot.capture(rule = composeRule, screen = "settings-search-providers-dark", heightDp = SETTINGS_HEIGHT_DP) {
            V2SettingsSearchProvidersDark()
        }
    }

    @Test
    @Config(qualifiers = TALL_SCREEN)
    fun settingsSearchProvidersOnlineDark() {
        V2Screenshot.capture(rule = composeRule, screen = "settings-search-providers-online-dark", heightDp = SETTINGS_HEIGHT_DP) {
            V2SettingsSearchProvidersOnlineDark()
        }
    }

    private companion object {
        /** Tall enough for the whole page, both source cards included, without scrolling. */
        const val SETTINGS_HEIGHT_DP = 1500
        const val TALL_SCREEN = "w412dp-h1500dp-mdpi"
    }
}
