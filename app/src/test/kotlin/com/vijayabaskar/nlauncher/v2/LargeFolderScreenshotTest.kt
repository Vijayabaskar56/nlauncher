package com.vijayabaskar.nlauncher.v2

import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * A large 2x2 folder with four, nine and fourteen apps, and the same folder's open card.
 * `testDebugUnitTest` verifies the baselines under `app/src/test/screenshots/v2/`; re-record with
 * `scripts/gate.sh :app:recordRoborazziDebug --tests '*LargeFolderScreenshotTest*'`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class LargeFolderScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun fourApps() {
        V2Screenshot.capture(rule = composeRule, screen = "folder-large-4-prod") { ProductionLargeFolderAppsFixture(count = 4) }
    }

    @Test
    fun nineApps() {
        V2Screenshot.capture(rule = composeRule, screen = "folder-large-9-prod") { ProductionLargeFolderAppsFixture(count = 9) }
    }

    @Test
    fun fourteenApps() {
        V2Screenshot.capture(rule = composeRule, screen = "folder-large-14-prod") { ProductionLargeFolderAppsFixture(count = 14) }
    }

    @Test
    fun fourteenAppsOpen() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "folder-large-14-open-prod",
            interact = { openLargeFolder(this, "Google") },
        ) { ProductionLargeFolderAppsFixture(count = 14) }
    }
}
