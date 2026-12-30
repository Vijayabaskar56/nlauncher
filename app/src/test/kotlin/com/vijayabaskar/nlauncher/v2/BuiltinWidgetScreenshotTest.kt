package com.vijayabaskar.nlauncher.v2

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.calendar.AgendaDay
import com.vijayabaskar.nlauncher.calendar.CalendarEvent
import com.vijayabaskar.nlauncher.icons.IconStyle
import com.vijayabaskar.nlauncher.notifications.MediaControls
import com.vijayabaskar.nlauncher.settings.BuiltinWidgetKind
import com.vijayabaskar.nlauncher.settings.HomeLayout
import com.vijayabaskar.nlauncher.settings.IconSettings
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.settings.WidgetFace
import com.vijayabaskar.nlauncher.settings.WidgetShape
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.NLauncherHomeTheme
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.AppResult
import com.vijayabaskar.nlauncher.ui.LauncherResult
import com.vijayabaskar.nlauncher.ui.LocalPinnedNow
import com.vijayabaskar.nlauncher.ui.RowIcons
import com.vijayabaskar.nlauncher.ui.home.builtin.AgendaFormat
import com.vijayabaskar.nlauncher.ui.home.builtin.BuiltinWidget
import com.vijayabaskar.nlauncher.ui.home.builtin.BuiltinWidgetEnvironment
import com.vijayabaskar.nlauncher.ui.home.builtin.CalendarWidgetContent
import com.vijayabaskar.nlauncher.ui.home.builtin.CalendarWidgetState
import com.vijayabaskar.nlauncher.ui.home.builtin.FavoritesSource
import com.vijayabaskar.nlauncher.ui.home.builtin.FavoritesWidgetContent
import com.vijayabaskar.nlauncher.ui.home.builtin.LocalBuiltinWidgets
import com.vijayabaskar.nlauncher.ui.home.builtin.MusicTrack
import com.vijayabaskar.nlauncher.ui.home.builtin.MusicWidgetContent
import com.vijayabaskar.nlauncher.ui.home.builtin.MusicWidgetState
import com.vijayabaskar.nlauncher.ui.home.builtin.NotesWidgetPicture
import com.vijayabaskar.nlauncher.ui.home.builtin.WeatherActions
import com.vijayabaskar.nlauncher.ui.home.builtin.WeatherFormat
import com.vijayabaskar.nlauncher.ui.home.builtin.WeatherWidgetContent
import com.vijayabaskar.nlauncher.ui.home.MediaCard
import com.vijayabaskar.nlauncher.ui.home.clock.ClockModel
import com.vijayabaskar.nlauncher.ui.home.clock.HomeClockFace
import com.vijayabaskar.nlauncher.ui.settings.WidgetPickerSheet
import com.vijayabaskar.nlauncher.weather.HourForecast
import com.vijayabaskar.nlauncher.weather.TemperatureUnit
import com.vijayabaskar.nlauncher.weather.WeatherCell
import com.vijayabaskar.nlauncher.weather.WeatherCondition
import com.vijayabaskar.nlauncher.weather.WeatherGlyph
import com.vijayabaskar.nlauncher.weather.WeatherNow
import com.vijayabaskar.nlauncher.weather.WeatherReport
import com.vijayabaskar.nlauncher.weather.WeatherSymbol
import com.vijayabaskar.nlauncher.weather.WeatherWidgetState
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput

/**
 * The built-in widgets at their minimum and default spans, on the usual 4-column grid and the
 * densest 6 x 7 one, in each app theme over a dark and a light wallpaper; the picker; and Home
 * with built-ins placed through the real grid. `testDebugUnitTest` verifies the baselines under
 * `app/src/test/screenshots/v2/`; re-record with
 * `./gradlew :app:recordRoborazziDebug --tests '*BuiltinWidgetScreenshotTest*'`.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
// Taller than a phone, so a whole sheet of widgets fits one capture; Home shots stay phone-sized.
@Config(sdk = [35], qualifiers = "w412dp-h1640dp-mdpi")
class BuiltinWidgetScreenshotTest(private val theme: ThemeMode, private val lightWallpaper: Boolean) {
    @get:Rule
    val composeRule = createComposeRule()

    private fun shot(
        name: String,
        heightDp: Int = V2Screenshot.SCREEN_HEIGHT_DP,
        interact: ComposeContentTestRule.() -> Unit = {},
        content: @Composable () -> Unit,
    ) {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "builtin-$name-${theme.name.lowercase()}",
            heightDp = heightDp,
            lightWallpaper = lightWallpaper,
            interact = interact,
        ) {
            CompositionLocalProvider(LocalFixtureThemeMode provides theme) { content() }
        }
    }

    @Test
    fun music() = shot("music", heightDp = SheetHeight) {
        WidgetSheet {
            Labelled("2 × 1 · 4 × 1") {
                Row(horizontalArrangement = Arrangement.spacedBy(Grid4.gap)) {
                    Cells(Grid4, 2, 1) { MusicWidgetContent(MusicWidgetState.Playing(track(artwork = null)), {}, {}, {}) }
                    Cells(Grid4, 2, 1) { MusicWidgetContent(MusicWidgetState.NoAccess, {}, {}, {}) }
                }
            }
            Cells(Grid4, 4, 1) { MusicWidgetContent(MusicWidgetState.Playing(track(artwork = artwork())), {}, {}, {}) }
            Labelled("4 × 2") {
                Cells(Grid4, 4, 2) { MusicWidgetContent(MusicWidgetState.Playing(track(artwork = artwork())), {}, {}, {}) }
            }
            Cells(Grid4, 4, 2) { MusicWidgetContent(MusicWidgetState.Playing(track(artwork = null, long = true)), {}, {}, {}) }
            Row(horizontalArrangement = Arrangement.spacedBy(Grid4.gap)) {
                Cells(Grid4, 2, 2) { MusicWidgetContent(MusicWidgetState.NoAccess, {}, {}, {}) }
                Cells(Grid4, 2, 2) { MusicWidgetContent(MusicWidgetState.Idle, {}, {}, {}) }
            }
            Labelled("6 × 7 grid, 2 × 1") {
                Row(horizontalArrangement = Arrangement.spacedBy(Dense.gap)) {
                    Cells(Dense, 2, 1) { MusicWidgetContent(MusicWidgetState.Playing(track(artwork = null)), {}, {}, {}) }
                    Cells(Dense, 2, 1) { MusicWidgetContent(MusicWidgetState.NoAccess, {}, {}, {}) }
                    Cells(Dense, 2, 1) { MusicWidgetContent(MusicWidgetState.Idle, {}, {}, {}) }
                }
            }
        }
    }

    /**
     * Playing at the tall, narrow spans: artwork, words and controls one under the other. Then Home's
     * media card over the one-row widget, which must read as the same thing.
     */
    @Test
    fun musicTall() = shot("music-tall", heightDp = SheetHeight) {
        WidgetSheet {
            Labelled("2 × 2") {
                Row(horizontalArrangement = Arrangement.spacedBy(Grid4.gap)) {
                    Cells(Grid4, 2, 2) { MusicWidgetContent(MusicWidgetState.Playing(track(artwork = artwork())), {}, {}, {}) }
                    Cells(Grid4, 2, 2) { MusicWidgetContent(MusicWidgetState.Playing(track(artwork = null, long = true)), {}, {}, {}) }
                }
            }
            Labelled("2 × 3") {
                Row(horizontalArrangement = Arrangement.spacedBy(Grid4.gap)) {
                    Cells(Grid4, 2, 3) { MusicWidgetContent(MusicWidgetState.Playing(track(artwork = artwork())), {}, {}, {}) }
                    Cells(Grid4, 2, 3) { MusicWidgetContent(MusicWidgetState.Playing(track(artwork = null, long = true)), {}, {}, {}) }
                }
            }
            Labelled("6 × 7 grid, 2 × 2 · 2 × 3") {
                Row(horizontalArrangement = Arrangement.spacedBy(Dense.gap)) {
                    Cells(Dense, 2, 2) { MusicWidgetContent(MusicWidgetState.Playing(track(artwork = artwork())), {}, {}, {}) }
                    Cells(Dense, 2, 3) { MusicWidgetContent(MusicWidgetState.Playing(track(artwork = null)), {}, {}, {}) }
                }
            }
            Labelled("Media card · 4 × 1") {
                val playing = track(artwork = artwork())
                MediaCard(playing.title, playing.subtitle, playing.artwork, playing.isPlaying, playing.controls, "Open Player", {}, {})
            }
            Cells(Grid4, 4, 1) { MusicWidgetContent(MusicWidgetState.Playing(track(artwork = artwork())), {}, {}, {}) }
        }
    }

    @Test
    fun calendar() = shot("calendar", heightDp = SheetHeight) {
        WidgetSheet {
            Labelled("2 × 2 · 4 × 2") {
                Row(horizontalArrangement = Arrangement.spacedBy(Grid4.gap)) {
                    Cells(Grid4, 2, 2) { CalendarWidgetContent(CalendarWidgetState.Ready(agenda()), Format, {}, {}) }
                    Cells(Grid4, 2, 2) { CalendarWidgetContent(CalendarWidgetState.NoAccess, Format, {}, {}) }
                }
            }
            Cells(Grid4, 4, 2) { CalendarWidgetContent(CalendarWidgetState.Ready(agenda()), Format, {}, {}) }
            Row(horizontalArrangement = Arrangement.spacedBy(Grid4.gap)) {
                Cells(Grid4, 2, 2) { CalendarWidgetContent(CalendarWidgetState.Ready(emptyList()), Format, {}, {}) }
                Cells(Grid4, 2, 2) { CalendarWidgetContent(CalendarWidgetState.Ready(agenda()), Format, {}, {}) }
            }
            Labelled("6 × 7 grid, 2 × 2 · 4 × 3") {
                Row(horizontalArrangement = Arrangement.spacedBy(Dense.gap)) {
                    Cells(Dense, 2, 2) { CalendarWidgetContent(CalendarWidgetState.Ready(agenda()), Format, {}, {}) }
                    Cells(Dense, 4, 3) { CalendarWidgetContent(CalendarWidgetState.Ready(agenda()), Format, {}, {}) }
                }
            }
        }
    }

    @Test
    fun favorites() = shot("favorites", heightDp = SheetHeight) {
        val style = plateIconStyle(theme)
        val icons = remember(style) { fixtureRowIcons(style) }
        WidgetSheet {
            Labelled("2 × 1 · 4 × 1") {
                Row(horizontalArrangement = Arrangement.spacedBy(Grid4.gap)) {
                    Cells(Grid4, 2, 1) { FavoritesWidgetContent(Favorites, icons, style, { _, _ -> }) }
                    Cells(Grid4, 2, 1) { FavoritesWidgetContent(emptyList(), icons, style, { _, _ -> }) }
                }
            }
            Cells(Grid4, 4, 1) { FavoritesWidgetContent(Favorites, icons, style, { _, _ -> }) }
            Labelled("4 × 2") {
                Cells(Grid4, 4, 2) { FavoritesWidgetContent(Favorites, icons, style, { _, _ -> }) }
            }
            Cells(Grid4, 4, 1) { FavoritesWidgetContent(emptyList(), icons, style, { _, _ -> }) }
            Labelled("6 × 7 grid, 2 × 1 · 4 × 2") {
                Row(horizontalArrangement = Arrangement.spacedBy(Dense.gap)) {
                    Cells(Dense, 2, 1) { FavoritesWidgetContent(Favorites, icons, style, { _, _ -> }) }
                    Cells(Dense, 4, 2) { FavoritesWidgetContent(Favorites, icons, style, { _, _ -> }) }
                }
            }
        }
    }

    @Test
    fun musicFacesAndShapes() = shot("music-looks", heightDp = SheetHeight) {
        WidgetSheet {
            Labelled("2 × 2 · circle · player / album art") {
                Row(horizontalArrangement = Arrangement.spacedBy(Grid4.gap)) {
                    Cells(Grid4, 2, 2) { MusicWidgetContent(MusicWidgetState.Playing(track(artwork = artwork())), {}, {}, {}, shape = WidgetShape.Circle, face = WidgetFace.MusicPlayer) }
                    Cells(Grid4, 2, 2) { MusicWidgetContent(MusicWidgetState.Playing(track(artwork = artwork())), {}, {}, {}, shape = WidgetShape.Circle, face = WidgetFace.MusicArtwork) }
                }
            }
            Labelled("2 × 2 · rounded square · player / album art") {
                Row(horizontalArrangement = Arrangement.spacedBy(Grid4.gap)) {
                    Cells(Grid4, 2, 2) { MusicWidgetContent(MusicWidgetState.Playing(track(artwork = artwork())), {}, {}, {}, shape = WidgetShape.RoundedSquare, face = WidgetFace.MusicPlayer) }
                    Cells(Grid4, 2, 2) { MusicWidgetContent(MusicWidgetState.Playing(track(artwork = artwork())), {}, {}, {}, shape = WidgetShape.RoundedSquare, face = WidgetFace.MusicArtwork) }
                }
            }
            Labelled("4 × 1 · pill · player / album art") {
                Cells(Grid4, 4, 1) { MusicWidgetContent(MusicWidgetState.Playing(track(artwork = artwork())), {}, {}, {}, shape = WidgetShape.Pill, face = WidgetFace.MusicPlayer) }
                Spacer(Modifier.height(Grid4.gap))
                Cells(Grid4, 4, 1) { MusicWidgetContent(MusicWidgetState.Playing(track(artwork = artwork())), {}, {}, {}, shape = WidgetShape.Pill, face = WidgetFace.MusicArtwork) }
            }
            Labelled("2 × 2 · circle · album art without a picture") {
                Cells(Grid4, 2, 2) { MusicWidgetContent(MusicWidgetState.Playing(track(artwork = null)), {}, {}, {}, shape = WidgetShape.Circle, face = WidgetFace.MusicArtwork) }
            }
        }
    }

    @Test
    fun calendarFacesAndShapes() = shot("calendar-looks", heightDp = SheetHeight) {
        WidgetSheet {
            Labelled("2 × 2 · rounded square · agenda / big date") {
                Row(horizontalArrangement = Arrangement.spacedBy(Grid4.gap)) {
                    Cells(Grid4, 2, 2) { CalendarWidgetContent(CalendarWidgetState.Ready(agenda()), Format, {}, {}, shape = WidgetShape.RoundedSquare, face = WidgetFace.CalendarAgenda) }
                    Cells(Grid4, 2, 2) { CalendarWidgetContent(CalendarWidgetState.Ready(agenda()), Format, {}, {}, shape = WidgetShape.RoundedSquare, face = WidgetFace.CalendarDate) }
                }
            }
            Labelled("2 × 2 · circle · agenda / big date") {
                Row(horizontalArrangement = Arrangement.spacedBy(Grid4.gap)) {
                    Cells(Grid4, 2, 2) { CalendarWidgetContent(CalendarWidgetState.Ready(agenda()), Format, {}, {}, shape = WidgetShape.Circle, face = WidgetFace.CalendarAgenda) }
                    Cells(Grid4, 2, 2) { CalendarWidgetContent(CalendarWidgetState.Ready(agenda()), Format, {}, {}, shape = WidgetShape.Circle, face = WidgetFace.CalendarDate) }
                }
            }
            Labelled("4 × 2 · rounded square · big date") {
                Cells(Grid4, 4, 2) { CalendarWidgetContent(CalendarWidgetState.Ready(agenda()), Format, {}, {}, shape = WidgetShape.RoundedSquare, face = WidgetFace.CalendarDate) }
            }
        }
    }

    @Test
    fun weatherFacesAndShapes() = shot("weather-looks", heightDp = SheetHeight) {
        val state = sheetWeather()
        val format = WeatherFormat(Locale.UK, Zone, is24Hour = true)
        WidgetSheet {
            Labelled("2 × 2 · circle · now / next hours") {
                Row(horizontalArrangement = Arrangement.spacedBy(Grid4.gap)) {
                    WeatherLook(Grid4, 2, 2, WidgetShape.Circle, WidgetFace.WeatherNow, state, format)
                    WeatherLook(Grid4, 2, 2, WidgetShape.Circle, WidgetFace.WeatherHours, state, format)
                }
            }
            Labelled("2 × 2 · rounded square · now / next hours") {
                Row(horizontalArrangement = Arrangement.spacedBy(Grid4.gap)) {
                    WeatherLook(Grid4, 2, 2, WidgetShape.RoundedSquare, WidgetFace.WeatherNow, state, format)
                    WeatherLook(Grid4, 2, 2, WidgetShape.RoundedSquare, WidgetFace.WeatherHours, state, format)
                }
            }
            Labelled("4 × 1 · pill · now / next hours") {
                WeatherLook(Grid4, 4, 1, WidgetShape.Pill, WidgetFace.WeatherNow, state, format)
                Spacer(Modifier.height(Grid4.gap))
                WeatherLook(Grid4, 4, 1, WidgetShape.Pill, WidgetFace.WeatherHours, state, format)
            }
        }
    }

    @Test
    fun clockFacesAndShapes() = shot("clock-looks", heightDp = SheetHeight + 240) {
        val model = ClockModel(
            time = "10:10",
            hour = 10,
            minute = 10,
            shortDate = "SUN 20 DEC",
            weekday = "Sunday",
            dayMonth = "20 December",
            alarm = null,
            description = "10:10, Sunday 20 December",
        )
        WidgetSheet {
            Labelled("2 × 2 · circle · analog / dot") {
                Row(horizontalArrangement = Arrangement.spacedBy(Grid4.gap)) {
                    ClockLook(Grid4, 2, 2, WidgetShape.Circle, WidgetFace.ClockDotAnalog, model)
                    ClockLook(Grid4, 2, 2, WidgetShape.Circle, WidgetFace.ClockDotDigital, model)
                }
            }
            Labelled("2 × 2 · circle · minimal") {
                ClockLook(Grid4, 2, 2, WidgetShape.Circle, WidgetFace.ClockMinimal, model)
            }
            Labelled("2 × 2 · rounded square · analog / minimal") {
                Row(horizontalArrangement = Arrangement.spacedBy(Grid4.gap)) {
                    ClockLook(Grid4, 2, 2, WidgetShape.RoundedSquare, WidgetFace.ClockDotAnalog, model)
                    ClockLook(Grid4, 2, 2, WidgetShape.RoundedSquare, WidgetFace.ClockMinimal, model)
                }
            }
            Labelled("2 × 1 · smallest rounded square · dot / minimal") {
                Row(horizontalArrangement = Arrangement.spacedBy(Grid4.gap)) {
                    ClockLook(Grid4, 2, 1, WidgetShape.RoundedSquare, WidgetFace.ClockDotDigital, model)
                    ClockLook(Grid4, 2, 1, WidgetShape.RoundedSquare, WidgetFace.ClockMinimal, model)
                }
            }
            Labelled("2 × 1 · smallest pill · dot / minimal") {
                Row(horizontalArrangement = Arrangement.spacedBy(Grid4.gap)) {
                    ClockLook(Grid4, 2, 1, WidgetShape.Pill, WidgetFace.ClockDotDigital, model)
                    ClockLook(Grid4, 2, 1, WidgetShape.Pill, WidgetFace.ClockMinimal, model)
                }
            }
            Labelled("4 × 1 · pill · dot / minimal") {
                ClockLook(Grid4, 4, 1, WidgetShape.Pill, WidgetFace.ClockDotDigital, model)
                Spacer(Modifier.height(Grid4.gap))
                ClockLook(Grid4, 4, 1, WidgetShape.Pill, WidgetFace.ClockMinimal, model)
            }
        }
    }

    @Test
    fun favoritesAndNotesShapes() = shot("favorites-notes-looks", heightDp = SheetHeight) {
        val style = plateIconStyle(theme)
        val icons = remember(style) { fixtureRowIcons(style) }
        WidgetSheet {
            Labelled("Favourites · 2 × 2 circle / 2 × 1 pill") {
                Row(horizontalArrangement = Arrangement.spacedBy(Grid4.gap)) {
                    Cells(Grid4, 2, 2) { FavoritesWidgetContent(Favorites, icons, style, { _, _ -> }, shape = WidgetShape.Circle) }
                    Cells(Grid4, 2, 1) { FavoritesWidgetContent(Favorites, icons, style, { _, _ -> }, shape = WidgetShape.Pill) }
                }
            }
            Labelled("Favourites · 4 × 1 pill") {
                Cells(Grid4, 4, 1) { FavoritesWidgetContent(Favorites, icons, style, { _, _ -> }, shape = WidgetShape.Pill) }
            }
            Labelled("Notes · 2 × 2 circle / 4 × 3 rounded square") {
                Row(horizontalArrangement = Arrangement.spacedBy(Grid4.gap)) {
                    Cells(Grid4, 2, 2) { NotesWidgetPicture(shape = WidgetShape.Circle) }
                }
                Cells(Grid4, 4, 3) { NotesWidgetPicture(shape = WidgetShape.RoundedSquare) }
            }
        }
    }

    @Test
    @Config(qualifiers = PhoneQualifiers)
    fun home() = shot("home") {
        val style = plateIconStyle(theme)
        val environment = remember(style) { fixtureEnvironment(style) }
        CompositionLocalProvider(LocalBuiltinWidgets provides environment) {
            ProductionHome(widgets = HomeBuiltins)
        }
    }

    @Test
    @Config(qualifiers = PhoneQualifiers)
    fun homeDense() = shot("home-dense") {
        val style = plateIconStyle(theme)
        val environment = remember(style) { fixtureEnvironment(style) }
        CompositionLocalProvider(LocalBuiltinWidgets provides environment) {
            ProductionHome(widgets = HomeBuiltins, layout = HomeLayout(columns = 6, rows = 7))
        }
    }

    /** The resize frame on a built-in: handles only on the axes its kind can grow or shrink. */
    @Test
    @Config(qualifiers = PhoneQualifiers)
    fun resize() = shot(
        "resize",
        interact = {
            onNodeWithContentDescription("Music").performTouchInput { longClick() }
            waitForIdle()
            onNodeWithText("Resize").performClick()
        },
    ) {
        val style = plateIconStyle(theme)
        val environment = remember(style) { fixtureEnvironment(style) }
        CompositionLocalProvider(LocalBuiltinWidgets provides environment) {
            ProductionHome(widgets = listOf(HomeBuiltins[1].copy(x = 0, spanX = 4, spanY = 2)))
        }
    }

    @Test
    @Config(qualifiers = PhoneQualifiers)
    fun picker() = shot("picker") {
        val style = plateIconStyle(theme)
        val environment = remember(style) { fixtureEnvironment(style) }
        CompositionLocalProvider(LocalBuiltinWidgets provides environment, LocalPinnedNow provides FixtureNow) {
            ProductionHome()
            NLauncherTheme(ThemeSettings(mode = theme), surface = V2Surface.Page) {
                WidgetPickerSheet(host = null, pageCount = 3, initialPage = 1, columns = 4, onPick = { _, _ -> }, onPickBuiltin = { _, _ -> }, onDismiss = {})
            }
        }
    }

    /** The picker scrolled to its last built-in card and the apps below. */
    @Test
    @Config(qualifiers = PhoneQualifiers)
    fun pickerScrolled() = shot(
        "picker-scrolled",
        interact = {
            // The sheet's list, not the pager or the page chips, which scroll sideways.
            onNode(hasScrollAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
                .performScrollToNode(hasContentDescription("Weather", substring = true))
        },
    ) {
        val style = plateIconStyle(theme)
        val environment = remember(style) { fixtureEnvironment(style) }
        CompositionLocalProvider(LocalBuiltinWidgets provides environment, LocalPinnedNow provides FixtureNow) {
            ProductionHome()
            NLauncherTheme(ThemeSettings(mode = theme), surface = V2Surface.Page) {
                WidgetPickerSheet(host = null, pageCount = 3, initialPage = 1, columns = 4, onPick = { _, _ -> }, onPickBuiltin = { _, _ -> }, onDismiss = {})
            }
        }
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

/** A phone's window, for shots whose layout reads the window: Home and the sheet's height cap. */
private const val PhoneQualifiers = "w412dp-h915dp-mdpi"

/** Tall enough for every row of a widget sheet. */
private const val SheetHeight = 1240

/** The text ink on a widget plate in [theme], for the fixture's glyph icons. */
private fun plateIconStyle(theme: ThemeMode): IconStyle = IconStyle(
    settings = IconSettings(themedIcons = true),
    themedBackgroundArgb = if (theme == ThemeMode.Light) 0xFFEAEAEA.toInt() else 0xFF303030.toInt(),
    themedForegroundArgb = if (theme == ThemeMode.Light) 0xFF1B1B1B.toInt() else 0xFFF1F1F1.toInt(),
)

/** One grid's cell size in dp: the usual 4 x 5 and the densest 6 x 7 on a 412 dp phone. */
private data class GridCells(val width: Float, val height: Float, val gap: androidx.compose.ui.unit.Dp)

private val Grid4 = GridCells(width = 82f, height = 104f, gap = 12.dp)
private val Dense = GridCells(width = 50.7f, height = 71f, gap = 12.dp)

@Composable
private fun Cells(grid: GridCells, spanX: Int, spanY: Int, content: @Composable () -> Unit) {
    val width = grid.width * spanX + grid.gap.value * (spanX - 1)
    val height = grid.height * spanY + grid.gap.value * (spanY - 1)
    Box(Modifier.size(width.dp, height.dp)) { content() }
}

@Composable
private fun WeatherLook(
    grid: GridCells,
    spanX: Int,
    spanY: Int,
    shape: WidgetShape,
    face: WidgetFace,
    state: WeatherWidgetState,
    format: WeatherFormat,
) {
    Cells(grid, spanX, spanY) {
        WeatherWidgetContent(
            state = state,
            unit = TemperatureUnit.Celsius,
            spanW = spanX,
            spanH = spanY,
            format = format,
            actions = WeatherActions(),
            face = face,
            shape = shape,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun ClockLook(
    grid: GridCells,
    spanX: Int,
    spanY: Int,
    shape: WidgetShape,
    face: WidgetFace,
    model: ClockModel,
) {
    Cells(grid, spanX, spanY) {
        BuiltinWidget(
            widget = PlacedWidget(
                appWidgetId = -1,
                provider = PlacedWidget.builtinProvider(BuiltinWidgetKind.Clock),
                spanX = spanX,
                spanY = spanY,
                shape = shape,
                face = face,
            ),
            modifier = Modifier.fillMaxSize(),
            clock = { clockFace, fitToPlate, _ ->
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    HomeClockFace(face = clockFace, model = model, rowHeight = maxHeight, fitToPlate = fitToPlate)
                }
            },
        )
    }
}

private fun sheetWeather(): WeatherWidgetState.Ready {
    val now = ZonedDateTime.of(Today.atTime(10, 0), Zone).toInstant()
    val partly = WeatherSymbol(WeatherCondition.PartlyCloudy, WeatherGlyph.PartSun)
    val clear = WeatherSymbol(WeatherCondition.Clear, WeatherGlyph.Sun)
    val report = WeatherReport(
        now = WeatherNow(now, 21.0, partly),
        todayHighC = 24.0,
        todayLowC = 16.0,
        hours = (1..5).map { step -> HourForecast(now.plusSeconds(step * 3600L), 20.0 - step, if (step % 2 == 0) clear else partly) },
        days = emptyList(),
    )
    return WeatherWidgetState.Ready(report, WeatherCell.of(51.51, -0.13), placeName = null, age = null)
}

@Composable
private fun Labelled(label: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = LauncherTheme.typography.caption, color = LauncherTheme.homeInk.ink2)
        content()
    }
}

/** Home's theme and the fixture wallpaper, with widgets stacked down the page. */
@Composable
private fun WidgetSheet(content: @Composable () -> Unit) {
    val tone = fixtureTone(LocalLightWallpaper.current, LocalMixedWallpaper.current)
    NLauncherHomeTheme(ThemeSettings(mode = LocalFixtureThemeMode.current), tone) {
        Box(Modifier.fillMaxSize()) {
            FixtureWallpaper()
            Column(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) { content() }
        }
    }
}

private val Zone: ZoneId = ZoneId.of("Asia/Kolkata")
private val Today: LocalDate = LocalDate.of(2026, 12, 20)
private val Format = AgendaFormat(zone = Zone, locale = Locale.UK, is24Hour = true, now = ZonedDateTime.of(Today.atTime(9, 20), Zone).toInstant())

private fun event(id: Long, day: LocalDate, time: LocalTime?, title: String): CalendarEvent {
    val begin = if (time == null) day.atStartOfDay(java.time.ZoneOffset.UTC).toInstant() else ZonedDateTime.of(day, time, Zone).toInstant()
    return CalendarEvent(
        eventId = id,
        calendarId = 1,
        title = title,
        location = null,
        description = null,
        begin = begin,
        end = if (time == null) begin.plusSeconds(86_400) else begin.plusSeconds(3_600),
        isAllDay = time == null,
        color = null,
    )
}

/** Invented events: an all-day one, a long title, and three days. */
private fun agenda(): List<AgendaDay> = listOf(
    AgendaDay(
        Today,
        listOf(
            event(1, Today, null, "Mum's birthday"),
            event(2, Today, LocalTime.of(10, 0), "Design review: widget picker and the Home grid rules"),
            event(3, Today, LocalTime.of(13, 30), "Lunch"),
        ),
    ),
    AgendaDay(Today.plusDays(1), listOf(event(4, Today.plusDays(1), LocalTime.of(7, 30), "Run"))),
    AgendaDay(Today.plusDays(3), listOf(event(5, Today.plusDays(3), LocalTime.of(18, 0), "Flight to Chennai"))),
)

private fun track(artwork: ImageBitmap?, long: Boolean = false) = MusicTrack(
    title = if (long) "An Extremely Long Track Title That Will Not Fit On One Line At All" else "Slow Light",
    subtitle = if (long) "Somebody With A Very Long Artist Name And Friends" else "The Dot Matrix",
    source = "Music",
    artwork = artwork,
    isPlaying = true,
    controls = MediaControls(previous = true, playPause = true, next = true),
    progress = { 0.38f },
)

/** Invented artwork: a plain two-tone gradient, nothing anyone owns. */
private fun artwork(): ImageBitmap {
    val size = 120
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val paint = Paint().apply {
        shader = LinearGradient(0f, 0f, size.toFloat(), size.toFloat(), 0xFF3A4A6B.toInt(), 0xFFB8C4D9.toInt(), Shader.TileMode.CLAMP)
    }
    Canvas(bitmap).drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)
    return bitmap.asImageBitmap()
}

private val Favorites: List<LauncherResult> = ProdApps.values.sortedBy { app -> app.label }.take(10).map { app -> AppResult(app) }

private fun fixtureRowIcons(style: IconStyle) = RowIcons(
    cached = { result, sizePx -> prodIcon(result.title, style, sizePx) },
    lastShown = { null },
    load = { _, _ -> null },
)

private fun fixtureEnvironment(style: IconStyle) = BuiltinWidgetEnvironment(
    favorites = FavoritesSource(rows = { Favorites }, icons = fixtureRowIcons(style), iconStyleKey = style, onLaunch = { _, _ -> }),
    calendar = null,
)

/** Page 0 below the clock and media rows: a calendar and the two one-row widgets at their minimum. */
private val HomeBuiltins = listOf(
    PlacedWidget(appWidgetId = -1, provider = PlacedWidget.builtinProvider(BuiltinWidgetKind.Calendar), page = 0, x = 0, y = 3, spanX = 2, spanY = 2),
    PlacedWidget(appWidgetId = -2, provider = PlacedWidget.builtinProvider(BuiltinWidgetKind.Music), page = 0, x = 2, y = 3, spanX = 2, spanY = 1),
    PlacedWidget(appWidgetId = -3, provider = PlacedWidget.builtinProvider(BuiltinWidgetKind.Favorites), page = 0, x = 2, y = 4, spanX = 2, spanY = 1),
)
