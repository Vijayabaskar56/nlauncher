package com.vijayabaskar.nlauncher.v2

import androidx.compose.ui.test.junit4.createComposeRule
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Opt-in screenshots of the online rows and the Search settings' online card, light and dark:
 * `./gradlew :app:recordRoborazziDebug --tests '*OnlineScreenshotTest*'`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class OnlineScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun requireRecording() {
        assumeTrue(
            "online screenshots record only through recordRoborazziDebug",
            System.getProperty("roborazzi.test.record") == "true",
        )
    }

    @Test
    fun wikipediaDark() = search("online-wikipedia-dark") { SearchWikipediaFixture(dark = true) }

    @Test
    fun wikipediaLight() = search("online-wikipedia-light") { SearchWikipediaFixture(dark = false) }

    @Test
    fun articleTopHitDark() = search("online-article-top-hit-dark") { SearchArticleTopHitFixture(dark = true) }

    @Test
    fun websiteDark() = search("online-website-dark") { SearchWebsiteFixture(dark = true) }

    @Test
    fun websiteLight() = search("online-website-light") { SearchWebsiteFixture(dark = false) }

    @Test
    fun currencyDark() = search("online-currency-dark") { SearchCurrencyFixture(dark = true) }

    @Test
    fun currencyLight() = search("online-currency-light") { SearchCurrencyFixture(dark = false) }

    @Test
    fun currencyStaleDark() = search("online-currency-stale-dark") { SearchCurrencyFixture(dark = true, staleDays = 9) }

    @Test
    @Config(qualifiers = TALL_SCREEN)
    fun settingsDark() {
        V2Screenshot.capture(rule = composeRule, screen = "online-settings-dark", heightDp = SETTINGS_HEIGHT_DP) {
            SettingsSearchOnlineFixture(dark = true)
        }
    }

    @Test
    @Config(qualifiers = TALL_SCREEN)
    fun settingsLight() {
        V2Screenshot.capture(rule = composeRule, screen = "online-settings-light", heightDp = SETTINGS_HEIGHT_DP) {
            SettingsSearchOnlineFixture(dark = false)
        }
    }

    @Test
    @Config(qualifiers = TALL_SCREEN)
    fun settingsOfflineLight() {
        V2Screenshot.capture(rule = composeRule, screen = "online-settings-off-light", heightDp = SETTINGS_HEIGHT_DP) {
            SettingsSearchOnlineFixture(dark = false, onlineResults = false, wikipediaUrl = "")
        }
    }

    @Test
    fun wikiDialogDark() = dialog("online-wiki-dialog-dark") { WikiAddressDialogFixture(dark = true, url = "https://wiki.example.org") }

    @Test
    fun wikiDialogLight() = dialog("online-wiki-dialog-light") { WikiAddressDialogFixture(dark = false, url = "") }

    /** A dialog is its own window, so it is captured with the whole screen rather than the root node. */
    private fun dialog(screen: String, content: @androidx.compose.runtime.Composable () -> Unit) {
        composeRule.setContent { content() }
        composeRule.waitForIdle()
        captureScreenRoboImage(filePath = V2Screenshot.outputFile(screen).path)
    }

    private fun search(screen: String, content: @androidx.compose.runtime.Composable () -> Unit) {
        V2Screenshot.capture(rule = composeRule, screen = screen, wallpaper = true, blurredWallpaper = true, content = content)
    }

    private companion object {
        const val SETTINGS_HEIGHT_DP = 1300
        const val TALL_SCREEN = "w412dp-h1300dp-mdpi"
    }
}
