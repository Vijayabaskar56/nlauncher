package com.vijayabaskar.nlauncher.v2

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.settings.ClockFace
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.NLauncherHomeTheme
import com.vijayabaskar.nlauncher.ui.home.EditCardScale
import com.vijayabaskar.nlauncher.ui.home.HomeEditHeading
import com.vijayabaskar.nlauncher.ui.home.clock.ClockBattery
import com.vijayabaskar.nlauncher.ui.home.clock.HomeClockFace
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The editing heading, then every clock face at rest and in edit mode (zoomed into the edit card), over the top of each
 * wallpaper, at 3x so the 11 sp date line and the halos can be judged. `testDebugUnitTest` verifies
 * the baselines under `app/src/test/screenshots/v2/`; re-record with
 * `./gradlew :app:recordRoborazziDebug --tests '*HomeClockScreenshotTest*'`.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xxhdpi")
class HomeClockScreenshotTest(
    private val theme: ThemeMode,
    private val lightWallpaper: Boolean,
    private val mixedWallpaper: MixedWallpaper?,
) {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun faces() = sheet("home-clock-${theme.name.lowercase()}", SheetHeight) {
        EditHeadingRow()
        for (face in ClockFace.entries) {
            ClockRow(face, editing = false)
            ClockRow(face, editing = true)
        }
    }

    /** Every face with the battery beside the alarm: on battery, then charging and full, the widest it gets. */
    @Test
    fun battery() {
        assumeTrue(mixedWallpaper == null)
        sheet("home-clock-battery-${theme.name.lowercase()}", BatterySheetHeight) {
            for (face in ClockFace.entries) {
                ClockRow(face, editing = false, battery = ClockBattery(percent = 82, charging = false))
                ClockRow(face, editing = false, battery = ClockBattery(percent = 100, charging = true))
            }
        }
    }

    /**
     * Each face at the sizes the widget can take on a 4×5 grid, and at the smallest of all, 2×1 on a 6×7
     * grid, with the alarm and the battery on. The frames mark the widget's bounds, which clip here.
     */
    @Test
    @Config(qualifiers = "w1048dp-h768dp-xhdpi")
    fun sizes() {
        assumeTrue(theme == ThemeMode.Dark && mixedWallpaper == null)
        V2Screenshot.capture(rule = composeRule, screen = "home-clock-sizes", widthDp = 1048, heightDp = 768, density = 2f) {
            NLauncherHomeTheme(ThemeSettings(mode = theme), fixtureTone(lightWallpaper, mixedWallpaper)) {
                Column(Modifier.fillMaxSize().background(Color.Black).padding(12.dp), Arrangement.spacedBy(12.dp)) {
                    for (face in ClockFace.entries) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                SizedClock(face, 176.dp, 112.dp)
                                SizedClock(face, 112.dp, 72.dp)
                            }
                            SizedClock(face, 176.dp, 236.dp)
                            SizedClock(face, 270.dp, 236.dp)
                            SizedClock(face, 364.dp, 236.dp)
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun SizedClock(face: ClockFace, width: Dp, height: Dp) {
        Box(Modifier.size(width, height).border(1.dp, Color.DarkGray).clipToBounds()) {
            HomeClockFace(
                face = face,
                model = FixtureClock.copy(battery = ClockBattery(percent = 82, charging = true)),
                rowHeight = height,
                editFraction = { 0f },
            )
        }
    }

    private fun sheet(screen: String, heightDp: Int, content: @Composable () -> Unit) {
        V2Screenshot.capture(
            rule = composeRule,
            screen = screen,
            heightDp = heightDp,
            lightWallpaper = lightWallpaper,
            mixedWallpaper = mixedWallpaper,
            density = Density,
        ) {
            NLauncherHomeTheme(ThemeSettings(mode = theme), fixtureTone(lightWallpaper, mixedWallpaper)) {
                Column(Modifier.fillMaxSize()) { content() }
            }
        }
    }

    @Composable
    private fun ClockRow(face: ClockFace, editing: Boolean, battery: ClockBattery? = null) {
        val clock = if (face == ClockFace.DotAnalog) FixtureClock.copy(time = "10:10", hour = 10, minute = 10) else FixtureClock
        val model = clock.copy(battery = battery)
        Box(Modifier.fillMaxWidth().height(RowHeight).clipToBounds()) {
            WallpaperTop()
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val scale = if (editing) EditCardScale else 1f
                        scaleX = scale
                        scaleY = scale
                    }
                    .padding(horizontal = 24.dp, vertical = 10.dp),
            ) {
                HomeClockFace(face = face, model = model, rowHeight = 120.dp, editFraction = { if (editing) 1f else 0f })
            }
        }
    }

    /** The editing heading as Home draws it in the margin above the zoomed card, on the wallpaper's top. */
    @Composable
    private fun EditHeadingRow() {
        Box(Modifier.fillMaxWidth().height(HeadingRowHeight).clipToBounds()) {
            WallpaperTop()
            HomeEditHeading(
                text = stringResource(R.string.home_edit_heading),
                fraction = { 1f },
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight(align = Alignment.Top, unbounded = true)
                    .height(HeadingPageHeight),
            )
        }
    }

    /** The wallpaper's top, where the clock sits, at the width a phone shows it. */
    @Composable
    private fun WallpaperTop() {
        val bitmap = remember(lightWallpaper, mixedWallpaper) { fixtureWallpaper(lightWallpaper, mixedWallpaper)?.asImageBitmap() }
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.FillWidth,
                alignment = Alignment.TopCenter,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(Modifier.fillMaxSize().background(LauncherTheme.colors.wallpaperDim))
    }

    companion object {
        private const val Density = 3f
        private val RowHeight = 140.dp
        private val HeadingRowHeight = 48.dp

        /** A phone's page area, whose zoom margin the heading centres in. */
        private val HeadingPageHeight = 640.dp
        private const val BatterySheetHeight = 6 * 140
        private const val SheetHeight = BatterySheetHeight + 48

        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}-light={1}-mixed={2}")
        fun parameters(): List<Array<Any?>> = listOf(
            arrayOf(ThemeMode.Dark, false, null),
            arrayOf(ThemeMode.Light, true, null),
            arrayOf(ThemeMode.Dark, false, MixedWallpaper.LightTop),
            arrayOf(ThemeMode.Light, false, MixedWallpaper.DarkTop),
        )
    }
}
