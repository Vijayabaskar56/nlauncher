package com.vijayabaskar.nlauncher.v2

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import com.vijayabaskar.nlauncher.icons.IconArt
import com.vijayabaskar.nlauncher.icons.IconPainter
import com.vijayabaskar.nlauncher.settings.BuiltinWidgetKind
import com.vijayabaskar.nlauncher.settings.ClockFace
import com.vijayabaskar.nlauncher.settings.HomeFolder
import com.vijayabaskar.nlauncher.settings.HomeLayout
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.settings.IconSettings
import com.vijayabaskar.nlauncher.settings.IconShape
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.settings.TileKind
import com.vijayabaskar.nlauncher.theme.FontChoice
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.LayoutDensity
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.LocalPinnedNow
import com.vijayabaskar.nlauncher.ui.home.HomeIcons
import com.vijayabaskar.nlauncher.ui.home.LocalPinnedClock
import com.vijayabaskar.nlauncher.ui.home.WallpaperLook
import com.vijayabaskar.nlauncher.ui.settings.HomePreviewSource
import com.vijayabaskar.nlauncher.ui.settings.SettingsAppearancePage
import com.vijayabaskar.nlauncher.ui.settings.SettingsHomeScreenPage
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The live previews at the top of Settings, Home screen and Appearance, in settings that differ in
 * everything the page can change. `testDebugUnitTest` verifies the baselines under
 * `app/src/test/screenshots/v2/`; re-record with
 * `./gradlew :app:recordRoborazziDebug --tests '*LivePreviewScreenshotTest*'`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xhdpi")
class LivePreviewScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun capture(screen: String, interact: androidx.compose.ui.test.junit4.ComposeContentTestRule.() -> Unit = {}, content: @Composable () -> Unit) =
        V2Screenshot.capture(rule = composeRule, screen = screen, density = 2f, interact = interact, content = content)

    @Test
    fun homeAsInstalledWithItsApps() = capture("settings-home-preview-default") {
        HomePage(home(HomeLayout()), ThemeSettings(mode = ThemeMode.Light))
    }

    @Test
    fun homeWithADenseGridLabelsAndTheMinimalClock() = capture("settings-home-preview-dense") {
        val layout = HomeLayout(columns = 6, rows = 7, iconScalePercent = 80, showLabels = true)
        val home = home(layout).copy(clockFace = ClockFace.Minimal, showBattery = true, hideStatusBar = true)
        HomePage(home, ThemeSettings(mode = ThemeMode.Dark), wallpaper = Color(0xFF6E1F1F))
    }

    @Test
    fun homeWithLargeIconsTheAnalogClockAndAWidget() = capture("settings-home-preview-large") {
        val home = home(HomeLayout(columns = 3, rows = 4, iconScalePercent = 120)).let { home ->
            home.copy(
                clockFace = ClockFace.DotAnalog,
                showNextAlarm = false,
                widgets = home.widgets + builtin(-2, BuiltinWidgetKind.Calendar, y = 2, spanX = 3, spanY = 2),
                tiles = home.tiles.orEmpty().filter { tile -> tile.page == HomeTile.DOCK_PAGE },
            )
        }
        HomePage(home, ThemeSettings(mode = ThemeMode.Light), wallpaper = Color(0xFFF1E3C8))
    }

    /** No tiles and no clock: empty slots still show the grid, and a faint clock its face. */
    @Test
    fun homeWithNothingOnIt() = capture("settings-home-preview-empty") {
        HomePage(HomeSettings(showClock = false, showMedia = false, layout = HomeLayout(showLabels = true)), ThemeSettings(mode = ThemeMode.Dark))
    }

    @Test
    fun appearanceAsInstalled() = capture("settings-appearance-preview-default") {
        AppearancePage(ThemeSettings(mode = ThemeMode.Light), IconSettings(shape = IconShape.Squircle))
    }

    @Test
    fun appearanceWithSquareCornersLargeSerifAndMonochromeIcons() = capture("settings-appearance-preview-changed") {
        AppearancePage(
            ThemeSettings(mode = ThemeMode.Dark, cornerRadiusDp = 4, font = FontChoice.Serif, textScale = 1.3f, density = LayoutDensity.Spacious),
            IconSettings(themedIcons = true),
            wallpaper = Color(0xFF23415E),
        )
    }

    @Test
    fun theAppearancePreviewStaysInSightDownThePage() = capture(
        screen = "settings-appearance-preview-pinned",
        interact = {
            onNodeWithText("Density").performScrollTo()
            waitForIdle()
            onNodeWithContentDescription(APPEARANCE_PREVIEW).assertIsDisplayed()
            onNodeWithText("Dim wallpaper").performScrollTo()
        },
    ) {
        AppearancePage(ThemeSettings(mode = ThemeMode.Light, font = FontChoice.Monospace), IconSettings(shape = IconShape.Square))
    }

    /** On its side a phone has no room to keep it. */
    @Test
    @Config(qualifiers = "w800dp-h360dp-xhdpi")
    fun onAShortPageThePreviewScrollsAway() {
        composeRule.setContent { AppearancePage(ThemeSettings(mode = ThemeMode.Light), IconSettings()) }
        composeRule.onNodeWithText("Dim wallpaper").performScrollTo()
        composeRule.waitForIdle()

        val bounds = composeRule.onNodeWithContentDescription(APPEARANCE_PREVIEW).getUnclippedBoundsInRoot()
        assertTrue("bottom is ${bounds.bottom}", bounds.bottom.value < 0f)
    }
}

private const val APPEARANCE_PREVIEW = "Preview of icons and text"

/** The moment [FixtureClock] shows, for the Calendar widget, which reads the date itself. */
private val FixtureClockNow: Instant = ZonedDateTime.of(2026, 12, 17, 12, 45, 0, 0, ZoneId.systemDefault()).toInstant()

private fun builtin(id: Int, kind: BuiltinWidgetKind, y: Int, spanX: Int, spanY: Int) =
    PlacedWidget(id, PlacedWidget.builtinProvider(kind), page = 0, x = 0, y = y, spanX = spanX, spanY = spanY)

private fun appId(label: String): String = ProdApps.values.first { app -> app.label == label }.id

private fun tile(label: String, page: Int, x: Int, y: Int = 0) = HomeTile(TileKind.App, page, x, y, appId = appId(label))

private fun home(layout: HomeLayout) = HomeSettings(
    showClock = false,
    mediaRow = 1,
    pageCount = 2,
    layout = layout,
    widgets = listOf(builtin(-1, BuiltinWidgetKind.Clock, y = 0, spanX = layout.columns, spanY = 1)),
    tiles = listOf(
        HomeTile(TileKind.Folder, 0, 0, 2, folder = HomeFolder("work", "Work", listOf("Mail", "Docs", "Drive", "Slack", "Zoom").map(::appId))),
        tile("Chrome", 0, 1, 2),
        tile("Files", 0, 2, 2),
        tile("Messages", 0, 0, 3),
        tile("Maps", HomeTile.DOCK_PAGE, 0),
        tile("Phone", HomeTile.DOCK_PAGE, 1),
        tile("Camera", HomeTile.DOCK_PAGE, 2),
    ),
)

/** [prodIcon]s in one tone when [settings] ask for it, else white on a colour of the app's own in the chosen shape. */
@Composable
private fun source(settings: IconSettings, wallpaper: Color?): HomePreviewSource {
    val ink = LauncherTheme.colors.text.toArgb()
    fun icon(label: String): ImageBitmap = if (settings.themedIcons) prodIcon(label, ink) else colourIcon(label, settings.shape)
    return HomePreviewSource(
        apps = ProdApps,
        hiddenApps = emptySet(),
        icons = HomeIcons(cached = { app, _ -> icon(app.label) }, lastShown = { null }, load = { _, _ -> null }),
        iconStyleKey = settings to ink,
        wallpaper = wallpaper?.let { color -> WallpaperLook(hints = null, primary = color) },
    )
}

private val AppColours = listOf(0xFF1A73E8, 0xFFD93025, 0xFF188038, 0xFFE37400, 0xFF9334E6).map(Long::toInt)

private const val ICON_PX = 96

private fun colourIcon(label: String, shape: IconShape): ImageBitmap {
    val layer = Bitmap.createBitmap(ICON_PX * 3 / 2, ICON_PX * 3 / 2, Bitmap.Config.ARGB_8888)
    val inset = ICON_PX * 7 / 16
    Canvas(layer).drawBitmap(prodIcon(label, Color.White.toArgb()).asAndroidBitmap(), null, Rect(inset, inset, layer.width - inset, layer.height - inset), Paint(Paint.FILTER_BITMAP_FLAG))
    val background = ColorDrawable(AppColours[label.length % AppColours.size])
    val art = IconArt.Adaptive(AdaptiveIconDrawable(background, BitmapDrawable(null, layer)))
    return IconPainter.render(art, ICON_PX, shape).asImageBitmap()
}

@Composable
private fun Page(theme: ThemeSettings, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalPinnedClock provides FixtureClock, LocalPinnedNow provides FixtureClockNow) {
        NLauncherTheme(theme, surface = V2Surface.Page) {
            Box(Modifier.fillMaxSize().background(LauncherTheme.colors.bg)) { content() }
        }
    }
}

@Composable
private fun HomePage(home: HomeSettings, theme: ThemeSettings, wallpaper: Color? = null) = Page(theme) {
    SettingsHomeScreenPage(
        home = home,
        theme = theme,
        onHomeChange = {},
        onBack = {},
        preview = source(IconSettings(themedIcons = true), wallpaper),
    )
}

@Composable
private fun AppearancePage(theme: ThemeSettings, icons: IconSettings, wallpaper: Color? = null) = Page(theme) {
    SettingsAppearancePage(
        settings = LauncherSettings(theme = theme, icons = icons, home = home(HomeLayout())),
        iconPacks = emptyList(),
        onThemeChange = {},
        onIconsChange = {},
        onDuplicatePalette = { _, _ -> },
        onOpenPalette = {},
        onImportPalette = {},
        onBack = {},
        preview = source(icons, wallpaper),
    )
}
