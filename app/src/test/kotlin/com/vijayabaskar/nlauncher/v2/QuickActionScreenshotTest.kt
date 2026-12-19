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
 * Opt-in screenshots of Batch 4: the quick-action pills for a number, a time and plain text, the
 * single access row, and the Quick actions settings page:
 * `./gradlew :app:recordRoborazziDebug --tests '*QuickActionScreenshotTest*'`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class QuickActionScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun requireRecording() {
        assumeTrue(
            "quick-action screenshots record only through recordRoborazziDebug",
            System.getProperty("roborazzi.test.record") == "true",
        )
    }

    @Test
    fun pillsForANumber() {
        V2Screenshot.capture(rule = composeRule, screen = "search-quick-actions-number", wallpaper = true, blurredWallpaper = true) {
            QuickActionSearch(query = "+44 20 7946 0958")
        }
    }

    @Test
    fun pillsForATime() {
        V2Screenshot.capture(rule = composeRule, screen = "search-quick-actions-time", wallpaper = true, blurredWallpaper = true) {
            QuickActionSearch(query = "7:30am")
        }
    }

    @Test
    fun pillsForText() {
        V2Screenshot.capture(rule = composeRule, screen = "search-quick-actions-text", wallpaper = true, blurredWallpaper = true) {
            QuickActionSearch(query = "pizza near me")
        }
    }
}
