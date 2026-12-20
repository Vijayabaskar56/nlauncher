package com.vijayabaskar.nlauncher.v2

import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.os.UserHandle
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.commands.WebSearch
import com.vijayabaskar.nlauncher.online.places.DistanceSystem
import com.vijayabaskar.nlauncher.online.places.formatDistance
import com.vijayabaskar.nlauncher.search.PlaceItem
import com.vijayabaskar.nlauncher.settings.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.AddToHomeOutcome
import com.vijayabaskar.nlauncher.ui.AppResult
import com.vijayabaskar.nlauncher.ui.CommandResult
import com.vijayabaskar.nlauncher.ui.LauncherScreen
import com.vijayabaskar.nlauncher.ui.PlaceResult
import com.vijayabaskar.nlauncher.ui.ResultActionPanel
import com.vijayabaskar.nlauncher.ui.ResultSection
import com.vijayabaskar.nlauncher.ui.ResultSectionKind
import com.vijayabaskar.nlauncher.ui.RowIcons
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.Locale

/**
 * Places rows under an app match, and a place's long press, in each theme. Opt-in:
 * `./gradlew :app:recordRoborazziDebug --tests '*PlacesScreenshotTest*'`.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class PlacesScreenshotTest(private val theme: ThemeMode) {
    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun requireRecording() {
        assumeTrue(
            "places screenshots record only through recordRoborazziDebug",
            System.getProperty("roborazzi.test.record") == "true",
        )
    }

    private val suffix = theme.name.lowercase()

    @Test
    fun placesRows() {
        V2Screenshot.capture(rule = composeRule, screen = "search-places-$suffix", wallpaper = true, blurredWallpaper = true) {
            PlacesSearch(theme)
        }
    }

    @Test
    fun placeActions() {
        V2Screenshot.capture(rule = composeRule, screen = "search-place-actions-$suffix", wallpaper = true, blurredWallpaper = true) {
            PlacesSearch(theme) {
                ResultActionPanel(
                    result = places.first(),
                    isFavorite = false,
                    isOnHome = false,
                    tags = emptyList(),
                    loadSystemFlags = { null },
                    icons = icons,
                    iconStyleKey = 0,
                    onOpen = {},
                    onSetFavorite = { _, _ -> },
                    onAddToHome = { AddToHomeOutcome.Added },
                    onSaveTags = { _, _ -> },
                    onCustomize = {},
                    onHide = {},
                    onAppInfo = { true },
                    onUninstall = { true },
                    onDismiss = {},
                )
            }
        }
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun themes(): List<Array<Any>> = listOf(arrayOf(ThemeMode.Dark), arrayOf(ThemeMode.Light))
    }
}

private fun distance(meters: Double) = formatDistance(meters, DistanceSystem.Metric, Locale.UK)

private val places = listOf(
    PlaceResult(PlaceItem("osm:node/1", "Caffè Nero", 51.5101, -0.1302, "Cafe · ${distance(17.0)}"), titleHighlights = listOf(0..2)),
    PlaceResult(PlaceItem("osm:way/2", "Café in the Crypt", 51.5087, -0.1268, "Cafe · ${distance(265.0)}"), titleHighlights = listOf(0..2)),
    PlaceResult(PlaceItem("osm:way/3", "Covent Garden Cafe Market", 51.5121, -0.1223, "Marketplace · ${distance(1_440.0)}")),
)

private val camera = AppResult(
    InstalledApp(component = ComponentName("com.example.camera", ".Main"), user = UserHandle.getUserHandleForUid(0), userSerial = 0L, label = "Camera"),
    titleHighlights = listOf(0..1),
)

private val cameraIcon = Bitmap.createBitmap(24, 24, Bitmap.Config.ARGB_8888).also { bitmap ->
    Canvas(bitmap).drawCircle(12f, 12f, 11f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF5F6368.toInt() })
}.asImageBitmap()

private val icons = RowIcons(cached = { result, _ -> if (result.id == camera.id) cameraIcon else null }, lastShown = { null }, load = { _, _ -> null })

@Composable
private fun PlacesSearch(theme: ThemeMode, overlay: @Composable () -> Unit = {}) {
    NLauncherTheme(ThemeSettings(mode = theme), surface = V2Surface.Launcher) {
        LauncherScreen(
            query = "caf",
            sections = listOf(
                ResultSection(ResultSectionKind.Results, listOf(camera)),
                ResultSection(ResultSectionKind.Places, places),
                ResultSection(ResultSectionKind.Web, listOf(CommandResult(WebSearch("Google", "caf", "https://www.google.com/search?q=caf")))),
            ),
            onQueryChange = {},
            onLaunch = {},
            icons = icons,
            iconStyleKey = 0,
            onOpenSettings = {},
            onShowActions = {},
            onClose = {},
            statusBarInset = 36.dp,
            navigationBarInset = 26.dp,
            imeInset = 0.dp,
        )
        overlay()
    }
}
