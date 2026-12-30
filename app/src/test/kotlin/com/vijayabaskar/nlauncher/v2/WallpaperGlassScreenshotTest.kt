package com.vijayabaskar.nlauncher.v2

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.icons.IconStyle
import com.vijayabaskar.nlauncher.notifications.MediaControls
import com.vijayabaskar.nlauncher.settings.BuiltinWidgetKind
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.LocalWallpaperGlass
import com.vijayabaskar.nlauncher.theme.NLauncherHomeTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.wallpaperGlassFrom
import com.vijayabaskar.nlauncher.ui.AppResult
import com.vijayabaskar.nlauncher.ui.LocalPinnedNow
import com.vijayabaskar.nlauncher.ui.RowIcons
import com.vijayabaskar.nlauncher.ui.home.MediaCard
import com.vijayabaskar.nlauncher.ui.home.builtin.BuiltinWidgetEnvironment
import com.vijayabaskar.nlauncher.ui.home.builtin.BuiltinWidgetPreview
import com.vijayabaskar.nlauncher.ui.home.builtin.FavoritesSource
import com.vijayabaskar.nlauncher.ui.home.builtin.LocalBuiltinWidgets
import com.vijayabaskar.nlauncher.widgets.WidgetCells
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The media card and every built-in widget as frosted glass, in each app theme over a dark and a
 * light wallpaper. Each plate must show the part of the wallpaper it covers, so its colours run on
 * from those around it, and all of its text must read.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class WallpaperGlassScreenshotTest(private val theme: ThemeMode, private val lightWallpaper: Boolean) {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun widgets() = V2Screenshot.capture(
        rule = composeRule,
        screen = "wallpaper-glass-${theme.name.lowercase()}",
        lightWallpaper = lightWallpaper,
    ) {
        val glass = remember { wallpaperGlassFrom(requireNotNull(fixtureWallpaper(lightWallpaper))).copy(dim = FixtureDim) }
        NLauncherHomeTheme(ThemeSettings(mode = theme), fixtureTone(lightWallpaper, mixed = null)) {
            val style = fixtureIconStyle(onCard = true)
            val environment = remember(style) { favourites(style) }
            CompositionLocalProvider(
                LocalWallpaperGlass provides glass,
                LocalBuiltinWidgets provides environment,
                LocalPinnedNow provides FixtureNow,
            ) {
                Box(Modifier.fillMaxSize()) {
                    FixtureWallpaper()
                    Column(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 40.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        MediaCard("Slow Light", "The Dot Matrix", null, true, MediaControls(true, true, true), "Open Player", {}, {})
                        Row(Modifier.height(TwoRows), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Widget(BuiltinWidgetKind.Calendar, WidgetCells(2, 2), TwoRows, Modifier.weight(1f))
                            Widget(BuiltinWidgetKind.Weather, WidgetCells(2, 2), TwoRows, Modifier.weight(1f))
                        }
                        Widget(BuiltinWidgetKind.Music, WidgetCells(4, 2), TwoRows)
                        Widget(BuiltinWidgetKind.Favorites, WidgetCells(4, 1), OneRow)
                        Widget(BuiltinWidgetKind.Weather, WidgetCells(4, 1), OneRow)
                    }
                }
            }
        }
    }

    @Composable
    private fun Widget(kind: BuiltinWidgetKind, cells: WidgetCells, height: Dp, modifier: Modifier = Modifier.fillMaxWidth()) {
        Box(modifier.height(height)) { BuiltinWidgetPreview(kind, cells) }
    }

    private fun favourites(style: IconStyle): BuiltinWidgetEnvironment {
        val apps = ProdApps.values.sortedBy { app -> app.label }.take(5).map { app -> AppResult(app) }
        val icons = RowIcons(cached = { result, sizePx -> prodIcon(result.title, style, sizePx) }, lastShown = { null }, load = { _, _ -> null })
        return BuiltinWidgetEnvironment(FavoritesSource(rows = { apps }, icons = icons, iconStyleKey = style, onLaunch = { _, _ -> }), calendar = null)
    }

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

/** The alpha of v2-wallpaper-dim, which the fixture lays over its wallpaper. */
private const val FixtureDim = 0x0D / 255f

private val OneRow = 104.dp
private val TwoRows = 220.dp
