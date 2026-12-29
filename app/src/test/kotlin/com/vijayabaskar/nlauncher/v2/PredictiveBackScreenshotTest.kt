package com.vijayabaskar.nlauncher.v2

import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.settings.SettingsScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * What a Back swipe shows half way through, before it is let go. `testDebugUnitTest` verifies the
 * baselines under `app/src/test/screenshots/v2/`; re-record with
 * `scripts/gate.sh :app:recordRoborazziDebug --tests '*PredictiveBackScreenshotTest*'`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class PredictiveBackScreenshotTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun settingsPageLight() = captureSettings("back-settings-page-light", ThemeMode.Light)

    @Test
    fun settingsPageDark() = captureSettings("back-settings-page-dark", ThemeMode.Dark)

    /** From the right edge, with the finger moved down: the card goes left and follows it. */
    @Test
    fun settingsPageFromTheRightLight() =
        captureSettings("back-settings-page-right-light", ThemeMode.Light, edge = BackEventCompat.EDGE_RIGHT, dragPx = 250f)

    @Test
    fun actionSheetLight() = captureSheet("back-action-sheet-light", ThemeMode.Light)

    @Test
    fun actionSheetDark() = captureSheet("back-action-sheet-dark", ThemeMode.Dark)

    /** The card is part of the way back to its tile, and what is behind it is lighter but still blurred. */
    @Test
    fun folderDark() = captureFolder("back-folder-dark") { ProductionFolderOpenFixture() }

    @Test
    fun largeFolderDark() = captureFolder("back-folder-large-dark", large = true) { ProductionLargeFolderFixture() }

    private fun captureFolder(screen: String, large: Boolean = false, content: @Composable () -> Unit) = V2Screenshot.capture(
        rule = composeRule,
        screen = screen,
        interact = {
            if (large) openLargeWorkFolder(this) else openWorkFolder(this)
            waitForIdle()
            holdBackSwipe()
        },
        content = content,
    )

    private fun captureSettings(screen: String, mode: ThemeMode, edge: Int = BackEventCompat.EDGE_LEFT, dragPx: Float = 0f) =
        V2Screenshot.capture(
            rule = composeRule,
            screen = screen,
            interact = {
                onNodeWithText("Gestures").performClick()
                waitForIdle()
                holdBackSwipe(edge, dragPx)
            },
        ) { SettingsBackFixture(mode) }

    private fun captureSheet(screen: String, mode: ThemeMode) = V2Screenshot.capture(
        rule = composeRule,
        screen = screen,
        wallpaper = true,
        blurredWallpaper = true,
        interact = { holdBackSwipe() },
    ) {
        CompositionLocalProvider(LocalFixtureThemeMode provides mode) { SearchActionSheetProductionFixture() }
    }

    private fun holdBackSwipe(edge: Int = BackEventCompat.EDGE_LEFT, dragPx: Float = 0f) {
        val dispatcher = composeRule.activity.onBackPressedDispatcher
        composeRule.runOnUiThread {
            dispatcher.dispatchOnBackStarted(BackEventCompat(touchX = 0f, touchY = 400f, progress = 0f, swipeEdge = edge))
            dispatcher.dispatchOnBackProgressed(BackEventCompat(touchX = 0f, touchY = 400f, progress = 0f, swipeEdge = edge))
            dispatcher.dispatchOnBackProgressed(BackEventCompat(touchX = 0f, touchY = 400f + dragPx, progress = 0.5f, swipeEdge = edge))
        }
        composeRule.waitForIdle()
    }
}

@Composable
private fun SettingsBackFixture(mode: ThemeMode) {
    val settings = LauncherSettings(theme = ThemeSettings(mode = mode))
    NLauncherTheme(settings.theme, surface = V2Surface.Page) {
        SettingsScreen(settings = settings, iconPacks = emptyList(), onSettingsChange = {}, onBack = {})
    }
}
