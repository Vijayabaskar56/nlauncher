package com.vijayabaskar.nlauncher.v2

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import com.vijayabaskar.nlauncher.settings.ClockFace
import com.vijayabaskar.nlauncher.settings.HomeLayout
import com.vijayabaskar.nlauncher.settings.ThemeMode
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Home's chrome in each app theme over a dark and a light wallpaper: every clock face, the dock,
 * an open folder, edit mode with the Undo pill and the widget resize frame. Opt-in like
 * [V2ScreenshotTest]: `./gradlew :app:recordRoborazziDebug --tests '*HomeChromeScreenshotTest*'`
 * writes `build/outputs/roborazzi/v2/home-chrome-<shot>-<theme>[-light-wallpaper].png`.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class HomeChromeScreenshotTest(private val theme: ThemeMode, private val lightWallpaper: Boolean) {
    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun requireRecording() {
        assumeTrue(
            "Home chrome screenshots record only through recordRoborazziDebug",
            System.getProperty("roborazzi.test.record") == "true",
        )
    }

    private fun shot(name: String, interact: ComposeContentTestRule.() -> Unit = {}, content: @Composable () -> Unit) {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "home-chrome-$name-${theme.name.lowercase()}",
            lightWallpaper = lightWallpaper,
            interact = interact,
        ) {
            CompositionLocalProvider(LocalFixtureThemeMode provides theme) { content() }
        }
    }

    @Test
    fun dotDigital() = shot("dot") { ProductionHomeFixture(ClockFace.DotDigital) }

    @Test
    fun dotAnalog() = shot("analog") { ProductionHomeFixture(ClockFace.DotAnalog) }

    @Test
    fun minimal() = shot("minimal") { ProductionHomeFixture(ClockFace.Minimal) }

    @Test
    fun folderOpen() = shot("folder", interact = { openWorkFolder(this) }) { ProductionFolderOpenFixture() }

    @Test
    fun editUndo() = shot("edit-undo", interact = { removeTileForUndo(this) }) { ProductionHomeEditFixture() }

    @Test
    fun editAnalog() = shot("edit-analog", interact = { enterEditMode(this) }) { ProductionHomeEditFixture(ClockFace.DotAnalog) }

    @Test
    fun editMinimal() = shot("edit-minimal", interact = { enterEditMode(this) }) { ProductionHomeEditFixture(ClockFace.Minimal) }

    @Test
    fun denseGrid() = shot("dense") {
        ProductionHomeFixture(ClockFace.DotDigital, HomeLayout(columns = 5, rows = 7, showLabels = true))
    }

    @Test
    fun widgetResize() = shot("resize", interact = { openWidgetResize(this) }) { ProductionHomeWidgetFixture() }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}-lightWallpaper={1}")
        fun parameters(): List<Array<Any>> = listOf(
            arrayOf(ThemeMode.Dark, false),
            arrayOf(ThemeMode.Dark, true),
            arrayOf(ThemeMode.Light, false),
            arrayOf(ThemeMode.Light, true),
        )
    }
}
