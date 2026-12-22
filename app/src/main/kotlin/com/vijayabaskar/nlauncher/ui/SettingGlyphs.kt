package com.vijayabaskar.nlauncher.ui

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import com.vijayabaskar.nlauncher.settingsearch.SettingCategory
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.v2Glyph
import com.vijayabaskar.nlauncher.ui.settings.ThermometerGlyph
import kotlin.math.cos
import kotlin.math.sin

/**
 * One line glyph per [SettingCategory], drawn in the palette's stroke like [LauncherGlyphs], so a
 * setting's row shows what kind of page it opens without loading the Settings app's icons.
 */
internal object SettingGlyphs {
    /** A globe: the internet and the networks that reach it. */
    val Network: ImageVector = glyph("setting_network") {
        moveTo(12f, 4f)
        arcToRelative(8f, 8f, 0f, true, true, 0f, 16f)
        arcToRelative(8f, 8f, 0f, true, true, 0f, -16f)
        moveTo(4f, 12f)
        lineTo(20f, 12f)
        moveTo(12f, 4f)
        arcToRelative(3.5f, 8f, 0f, false, false, 0f, 16f)
        arcToRelative(3.5f, 8f, 0f, false, false, 0f, -16f)
    }

    /** The Bluetooth rune: nearby devices and short-range links. */
    val Connections: ImageVector = glyph("setting_connections") {
        moveTo(7f, 7.5f)
        lineTo(16.5f, 16f)
        lineTo(12f, 20f)
        lineTo(12f, 4f)
        lineTo(16.5f, 8f)
        lineTo(7f, 16.5f)
    }

    /** A sun, as on a brightness slider. */
    val Display: ImageVector = glyph("setting_display") {
        moveTo(12f, 8.5f)
        arcToRelative(3.5f, 3.5f, 0f, true, true, 0f, 7f)
        arcToRelative(3.5f, 3.5f, 0f, true, true, 0f, -7f)
        moveTo(12f, 3.5f)
        lineTo(12f, 5.5f)
        moveTo(12f, 18.5f)
        lineTo(12f, 20.5f)
        moveTo(3.5f, 12f)
        lineTo(5.5f, 12f)
        moveTo(18.5f, 12f)
        lineTo(20.5f, 12f)
        moveTo(16.6f, 7.4f)
        lineTo(18f, 6f)
        moveTo(6f, 18f)
        lineTo(7.4f, 16.6f)
        moveTo(6f, 6f)
        lineTo(7.4f, 7.4f)
        moveTo(16.6f, 16.6f)
        lineTo(18f, 18f)
    }

    /** A speaker with two sound waves. */
    val Sound: ImageVector = glyph("setting_sound") {
        moveTo(4f, 9.5f)
        lineTo(7.5f, 9.5f)
        lineTo(12f, 5.5f)
        lineTo(12f, 18.5f)
        lineTo(7.5f, 14.5f)
        lineTo(4f, 14.5f)
        close()
        moveTo(15.5f, 9f)
        arcToRelative(4f, 4f, 0f, false, true, 0f, 6f)
        moveTo(18f, 6.5f)
        arcToRelative(7.5f, 7.5f, 0f, false, true, 0f, 11f)
    }

    /** A battery on its side, part charged. */
    val Battery: ImageVector = glyph("setting_battery") {
        roundedRect(left = 3f, top = 7.5f, width = 16f, height = 9f, radius = 2f)
        moveTo(21.5f, 10.5f)
        lineTo(21.5f, 13.5f)
        moveTo(6.5f, 12f)
        lineTo(11f, 12f)
    }

    /** A disk stack, the usual sign for stored data. */
    val Storage: ImageVector = glyph("setting_storage") {
        moveTo(5f, 6f)
        arcToRelative(7f, 2.5f, 0f, true, true, 14f, 0f)
        arcToRelative(7f, 2.5f, 0f, true, true, -14f, 0f)
        moveTo(5f, 6f)
        lineTo(5f, 18f)
        arcToRelative(7f, 2.5f, 0f, false, false, 14f, 0f)
        lineTo(19f, 6f)
        moveTo(5f, 12f)
        arcToRelative(7f, 2.5f, 0f, false, false, 14f, 0f)
    }

    /** Four tiles, like an app grid. */
    val Apps: ImageVector = glyph("setting_apps") {
        roundedRect(left = 4f, top = 4f, width = 6f, height = 6f, radius = 1.5f)
        roundedRect(left = 14f, top = 4f, width = 6f, height = 6f, radius = 1.5f)
        roundedRect(left = 4f, top = 14f, width = 6f, height = 6f, radius = 1.5f)
        roundedRect(left = 14f, top = 14f, width = 6f, height = 6f, radius = 1.5f)
    }

    /** A shield with a tick: security, privacy, location and accounts. */
    val Privacy: ImageVector = glyph("setting_privacy") {
        moveTo(12f, 3.5f)
        lineTo(19f, 6.5f)
        lineTo(19f, 11.5f)
        curveTo(19f, 16f, 16f, 19f, 12f, 20.5f)
        curveTo(8f, 19f, 5f, 16f, 5f, 11.5f)
        lineTo(5f, 6.5f)
        close()
        moveTo(9f, 12f)
        lineTo(11.2f, 14.2f)
        lineTo(15f, 10.2f)
    }

    /** A phone: pages about the device itself, its language, input and time. */
    val System: ImageVector = glyph("setting_system") {
        roundedRect(left = 7f, top = 3f, width = 10f, height = 18f, radius = 2f)
        moveTo(11f, 17.5f)
        lineTo(13f, 17.5f)
    }

    /** A prompt in a window: this launcher, which is typed into. */
    val Launcher: ImageVector = glyph("setting_launcher") {
        roundedRect(left = 3f, top = 5f, width = 18f, height = 14f, radius = 2.5f)
        moveTo(7f, 10f)
        lineTo(9.5f, 12f)
        lineTo(7f, 14f)
        moveTo(12f, 14f)
        lineTo(16f, 14f)
    }

    fun forCategory(category: SettingCategory): ImageVector = when (category) {
        SettingCategory.Network -> Network
        SettingCategory.Connections -> Connections
        SettingCategory.Display -> Display
        SettingCategory.Sound -> Sound
        SettingCategory.Battery -> Battery
        SettingCategory.Storage -> Storage
        SettingCategory.Apps -> Apps
        SettingCategory.Privacy -> Privacy
        SettingCategory.System -> System
        SettingCategory.Launcher -> Launcher
    }
}

/** The launcher settings pages whose rows show a glyph. */
internal enum class SettingsGlyphPage { Main, Appearance, HomeScreen, Search, Gestures, Widgets, Notifications, Backup, About, PaletteEditor, Tags, Tag }

/**
 * Every launcher settings row that shows a glyph, with the page it sits on. [SettingRowGlyphs]
 * draws each one, and no two rows on one page share a glyph. Rows that repeat one per item, such
 * as a placed widget, are not listed.
 */
internal enum class SettingRow(val page: SettingsGlyphPage) {
    Appearance(SettingsGlyphPage.Main),
    HomeScreen(SettingsGlyphPage.Main),
    Search(SettingsGlyphPage.Main),
    Gestures(SettingsGlyphPage.Main),
    Widgets(SettingsGlyphPage.Main),
    Notifications(SettingsGlyphPage.Main),
    Backup(SettingsGlyphPage.Main),
    About(SettingsGlyphPage.Main),
    HiddenApps(SettingsGlyphPage.Main),
    Tags(SettingsGlyphPage.Main),
    Profiles(SettingsGlyphPage.Main),

    Accent(SettingsGlyphPage.Appearance),
    ThemedIcons(SettingsGlyphPage.Appearance),
    CornerRadius(SettingsGlyphPage.Appearance),
    IconShape(SettingsGlyphPage.Appearance),
    TextSize(SettingsGlyphPage.Appearance),
    ImportPalette(SettingsGlyphPage.Appearance),
    BackgroundOpacity(SettingsGlyphPage.Appearance),
    WallpaperBlur(SettingsGlyphPage.Appearance),
    WallpaperDim(SettingsGlyphPage.Appearance),
    Density(SettingsGlyphPage.Appearance),
    Font(SettingsGlyphPage.Appearance),
    IconPack(SettingsGlyphPage.Appearance),
    PaletteDark(SettingsGlyphPage.Appearance),
    PaletteLight(SettingsGlyphPage.Appearance),
    ForceThemedIcons(SettingsGlyphPage.Appearance),
    LiveIcons(SettingsGlyphPage.Appearance),
    LegacyIconInset(SettingsGlyphPage.Appearance),

    AppLabels(SettingsGlyphPage.HomeScreen),
    Clock(SettingsGlyphPage.HomeScreen),
    ClockFace(SettingsGlyphPage.HomeScreen),
    NextAlarm(SettingsGlyphPage.HomeScreen),
    Columns(SettingsGlyphPage.HomeScreen),
    Rows(SettingsGlyphPage.HomeScreen),
    IconSize(SettingsGlyphPage.HomeScreen),
    Weather(SettingsGlyphPage.HomeScreen),
    WeatherLocation(SettingsGlyphPage.HomeScreen),
    WeatherCity(SettingsGlyphPage.HomeScreen),
    WeatherUnits(SettingsGlyphPage.HomeScreen),

    SearchEngine(SettingsGlyphPage.Search),
    AppOrder(SettingsGlyphPage.Search),
    AllAppsLayout(SettingsGlyphPage.Search),
    LearnFromUsage(SettingsGlyphPage.Search),
    ClearUsage(SettingsGlyphPage.Search),
    ContactsSearch(SettingsGlyphPage.Search),
    CalendarSearch(SettingsGlyphPage.Search),
    FilesSearch(SettingsGlyphPage.Search),
    QuickActions(SettingsGlyphPage.Search),
    OnlineResults(SettingsGlyphPage.Search),
    WikipediaSearch(SettingsGlyphPage.Search),
    WikiAddress(SettingsGlyphPage.Search),
    WebsitePreviews(SettingsGlyphPage.Search),
    CurrencyRates(SettingsGlyphPage.Search),
    SearchAccessRow(SettingsGlyphPage.Search),
    SearchTile(SettingsGlyphPage.Search),
    SearchKeyboard(SettingsGlyphPage.Search),

    LockScreenAccess(SettingsGlyphPage.Gestures),
    PullDown(SettingsGlyphPage.Gestures),
    SwipeUp(SettingsGlyphPage.Gestures),
    DoubleTap(SettingsGlyphPage.Gestures),
    LongPress(SettingsGlyphPage.Gestures),
    EdgeSwipeLeft(SettingsGlyphPage.Gestures),
    EdgeSwipeRight(SettingsGlyphPage.Gestures),
    HomeButton(SettingsGlyphPage.Gestures),

    AddWidget(SettingsGlyphPage.Widgets),

    NotificationAccess(SettingsGlyphPage.Notifications),
    Badges(SettingsGlyphPage.Notifications),
    MediaCard(SettingsGlyphPage.Notifications),

    SaveBackup(SettingsGlyphPage.Backup),
    RestoreBackup(SettingsGlyphPage.Backup),

    Version(SettingsGlyphPage.About),
    ResetAppearance(SettingsGlyphPage.About),
    ResetIcons(SettingsGlyphPage.About),

    UsePalette(SettingsGlyphPage.PaletteEditor),
    SharePalette(SettingsGlyphPage.PaletteEditor),
    DeletePalette(SettingsGlyphPage.PaletteEditor),

    TagFavourites(SettingsGlyphPage.Tags),
    NewTag(SettingsGlyphPage.Tags),

    RenameTag(SettingsGlyphPage.Tag),
    PinTag(SettingsGlyphPage.Tag),
    MoveTagUp(SettingsGlyphPage.Tag),
    MoveTagDown(SettingsGlyphPage.Tag),
    AddTagItems(SettingsGlyphPage.Tag),
    DeleteTag(SettingsGlyphPage.Tag),
}

/**
 * The line glyphs launcher settings rows draw, in the v2 stroke so they sit with [V2Glyphs].
 * Each glyph reads at 22 dp without a container, like the system settings it echoes.
 */
internal object SettingRowGlyphs {
    /** An eye with a slash: apps kept out of the list and search. */
    val Hidden: ImageVector = v2Glyph("setting_hidden") {
        moveTo(3f, 12f)
        curveTo(5.5f, 7.5f, 8.5f, 5.5f, 12f, 5.5f)
        curveTo(15.5f, 5.5f, 18.5f, 7.5f, 21f, 12f)
        curveTo(18.5f, 16.5f, 15.5f, 18.5f, 12f, 18.5f)
        curveTo(8.5f, 18.5f, 5.5f, 16.5f, 3f, 12f)
        close()
        circle(12f, 12f, 3f)
        moveTo(4.5f, 4.5f)
        lineTo(19.5f, 19.5f)
    }

    /** A crescent moon: the palette used in dark appearance. */
    val Moon: ImageVector = v2Glyph("setting_moon") {
        moveTo(19.5f, 14.5f)
        curveTo(18.4f, 17.7f, 15.4f, 20f, 11.8f, 20f)
        curveTo(7.3f, 20f, 3.8f, 16.4f, 3.8f, 12f)
        curveTo(3.8f, 8.4f, 6.1f, 5.4f, 9.3f, 4.3f)
        curveTo(8.6f, 5.4f, 8.2f, 6.7f, 8.2f, 8.1f)
        curveTo(8.2f, 12f, 11.4f, 15.2f, 15.3f, 15.2f)
        curveTo(16.8f, 15.2f, 18.2f, 14.9f, 19.5f, 14.5f)
        close()
    }

    /**
     * A sun, a disc with short rays: the palette used in light appearance. Rays rather than dots,
     * so it does not read as [Blur]'s ring of dots on the same page.
     */
    val Sun: ImageVector = v2Glyph("setting_sun") {
        circle(12f, 12f, SUN_DISC_RADIUS)
        repeat(SUN_RAYS) { index ->
            val angle = index * 2 * Math.PI / SUN_RAYS
            val dx = cos(angle).toFloat()
            val dy = sin(angle).toFloat()
            moveTo(12f + SUN_RAY_START * dx, 12f + SUN_RAY_START * dy)
            lineTo(12f + SUN_RAY_END * dx, 12f + SUN_RAY_END * dy)
        }
    }

    /** A drop of colour: the accent. */
    val Accent: ImageVector = v2Glyph("setting_accent") {
        moveTo(12f, 3.5f)
        curveTo(9f, 7.5f, 6.5f, 10.8f, 6.5f, 14.2f)
        arcToRelative(5.5f, 5.5f, 0f, false, false, 11f, 0f)
        curveTo(17.5f, 10.8f, 15f, 7.5f, 12f, 3.5f)
        close()
    }

    /** A clipboard: a palette pasted in from text. */
    val Paste: ImageVector = v2Glyph("setting_paste") {
        roundedRect(left = 5.5f, top = 5f, width = 13f, height = 16f, radius = 2f)
        moveTo(9.5f, 3.5f)
        lineTo(14.5f, 3.5f)
        lineTo(14.5f, 6.5f)
        lineTo(9.5f, 6.5f)
        close()
        moveTo(9f, 11f)
        lineTo(15f, 11f)
        moveTo(9f, 15f)
        lineTo(13f, 15f)
    }

    /** A circle, one half hatched: how much of the panel shows through. */
    val Opacity: ImageVector = v2Glyph("setting_opacity") {
        circle(12f, 12f, 8f)
        moveTo(12f, 4f)
        lineTo(12f, 20f)
        moveTo(12f, 10f)
        lineTo(17.5f, 7f)
        moveTo(12f, 14.5f)
        lineTo(19.6f, 10.6f)
        moveTo(12f, 19f)
        lineTo(18.8f, 15.2f)
    }

    /** A dot inside a ring of dots: the wallpaper softened behind the panel. */
    val Blur: ImageVector = v2Glyph("setting_blur") {
        circle(12f, 12f, 3f)
        repeat(BLUR_DOTS) { index ->
            val angle = index * 2 * Math.PI / BLUR_DOTS
            val x = 12f + BLUR_RING_RADIUS * cos(angle).toFloat()
            val y = 12f + BLUR_RING_RADIUS * sin(angle).toFloat()
            dot(x, y)
        }
    }

    /** A picture of hills with the light going down behind them: the wallpaper turned darker. */
    val Dim: ImageVector = v2Glyph("setting_dim") {
        roundedRect(left = 3.5f, top = 5f, width = 17f, height = 14f, radius = 2f)
        moveTo(3.5f, 16f)
        lineTo(9f, 11f)
        lineTo(13f, 15f)
        lineTo(15.5f, 12.5f)
        lineTo(20.5f, 17f)
        moveTo(14f, 9.5f)
        arcToRelative(2f, 2f, 0f, false, true, 4f, 0f)
    }

    /** Two rules with a double arrow between them: the space between rows. */
    val Density: ImageVector = v2Glyph("setting_density") {
        moveTo(4f, 4.5f)
        lineTo(20f, 4.5f)
        moveTo(4f, 19.5f)
        lineTo(20f, 19.5f)
        moveTo(12f, 8f)
        lineTo(12f, 16f)
        moveTo(9.5f, 10.5f)
        lineTo(12f, 8f)
        lineTo(14.5f, 10.5f)
        moveTo(9.5f, 13.5f)
        lineTo(12f, 16f)
        lineTo(14.5f, 13.5f)
    }

    /** A capital A: the typeface. */
    val Font: ImageVector = v2Glyph("setting_font") {
        moveTo(5f, 19.5f)
        lineTo(12f, 4.5f)
        lineTo(19f, 19.5f)
        moveTo(7.7f, 14f)
        lineTo(16.3f, 14f)
    }

    /** Two overlapping tiles: a set of icons from another app. */
    val IconPack: ImageVector = v2Glyph("setting_icon_pack") {
        roundedRect(left = 4f, top = 4f, width = 10f, height = 10f, radius = 2.5f)
        roundedRect(left = 10f, top = 10f, width = 10f, height = 10f, radius = 2.5f)
    }

    /** A tile with a line under it: the name below each Home icon. */
    val Caption: ImageVector = v2Glyph("setting_caption") {
        roundedRect(left = 7f, top = 3.5f, width = 10f, height = 10f, radius = 2.5f)
        moveTo(6f, 18f)
        lineTo(18f, 18f)
        moveTo(8.5f, 21f)
        lineTo(15.5f, 21f)
    }

    /** A frame split into three columns. */
    val Columns: ImageVector = v2Glyph("setting_columns") {
        roundedRect(left = 4f, top = 4f, width = 16f, height = 16f, radius = 2f)
        moveTo(9.33f, 4f)
        lineTo(9.33f, 20f)
        moveTo(14.67f, 4f)
        lineTo(14.67f, 20f)
    }

    /** A frame split into three rows. */
    val Rows: ImageVector = v2Glyph("setting_rows") {
        roundedRect(left = 4f, top = 4f, width = 16f, height = 16f, radius = 2f)
        moveTo(4f, 9.33f)
        lineTo(20f, 9.33f)
        moveTo(4f, 14.67f)
        lineTo(20f, 14.67f)
    }

    /** Shortening lines beside a down arrow: the order of the app list. */
    /** A keyboard: its outline, two rows of keys and the space bar. */
    val Keyboard: ImageVector = v2Glyph("setting_keyboard") {
        moveTo(5f, 6f)
        lineTo(19f, 6f)
        arcToRelative(2f, 2f, 0f, false, true, 2f, 2f)
        lineTo(21f, 16f)
        arcToRelative(2f, 2f, 0f, false, true, -2f, 2f)
        lineTo(5f, 18f)
        arcToRelative(2f, 2f, 0f, false, true, -2f, -2f)
        lineTo(3f, 8f)
        arcToRelative(2f, 2f, 0f, false, true, 2f, -2f)
        close()
        for (x in listOf(7f, 10f, 13f, 16f)) {
            moveTo(x, 10f)
            lineTo(x + 1f, 10f)
        }
        moveTo(8f, 14.5f)
        lineTo(16f, 14.5f)
    }

    val Sort: ImageVector = v2Glyph("setting_sort") {
        moveTo(4f, 6f)
        lineTo(14f, 6f)
        moveTo(4f, 12f)
        lineTo(11f, 12f)
        moveTo(4f, 18f)
        lineTo(8f, 18f)
        moveTo(18f, 5f)
        lineTo(18f, 19f)
        moveTo(15.5f, 16.5f)
        lineTo(18f, 19f)
        lineTo(20.5f, 16.5f)
    }

    /** Two rows, each an icon and a line: how All apps lays out. */
    val AppsLayout: ImageVector = v2Glyph("setting_apps_layout") {
        roundedRect(left = 4f, top = 4.5f, width = 5f, height = 5f, radius = 1.2f)
        roundedRect(left = 4f, top = 14.5f, width = 5f, height = 5f, radius = 1.2f)
        moveTo(12f, 7f)
        lineTo(20f, 7f)
        moveTo(12f, 17f)
        lineTo(20f, 17f)
    }

    /** A bin: something is wiped for good. */
    /** A push pin: a tag kept as a chip on the empty Search screen. */
    val Pin: ImageVector = v2Glyph("setting_pin") {
        moveTo(9f, 4f)
        lineTo(15f, 4f)
        moveTo(10f, 4f)
        lineTo(10f, 9.5f)
        lineTo(7f, 13f)
        lineTo(17f, 13f)
        lineTo(14f, 9.5f)
        lineTo(14f, 4f)
        moveTo(12f, 13f)
        lineTo(12f, 20f)
    }

    /** An arrow rising to a bar: earlier in the order. */
    val MoveUp: ImageVector = v2Glyph("setting_move_up") {
        moveTo(6f, 4.5f)
        lineTo(18f, 4.5f)
        moveTo(12f, 19.5f)
        lineTo(12f, 9f)
        moveTo(7.5f, 13.5f)
        lineTo(12f, 9f)
        lineTo(16.5f, 13.5f)
    }

    /** An arrow falling to a bar: later in the order. */
    val MoveDown: ImageVector = v2Glyph("setting_move_down") {
        moveTo(6f, 19.5f)
        lineTo(18f, 19.5f)
        moveTo(12f, 4.5f)
        lineTo(12f, 15f)
        moveTo(7.5f, 10.5f)
        lineTo(12f, 15f)
        lineTo(16.5f, 10.5f)
    }

    val Trash: ImageVector = v2Glyph("setting_trash") {
        moveTo(4.5f, 7f)
        lineTo(19.5f, 7f)
        moveTo(9.5f, 7f)
        lineTo(9.5f, 4.5f)
        lineTo(14.5f, 4.5f)
        lineTo(14.5f, 7f)
        moveTo(6.5f, 7f)
        lineTo(7.5f, 20f)
        lineTo(16.5f, 20f)
        lineTo(17.5f, 7f)
        moveTo(10.5f, 11f)
        lineTo(10.5f, 16f)
        moveTo(13.5f, 11f)
        lineTo(13.5f, 16f)
    }

    /** A padlock: the screen-lock permission. */
    val Lock: ImageVector = v2Glyph("setting_lock") {
        roundedRect(left = 5f, top = 10.5f, width = 14f, height = 10f, radius = 2f)
        moveTo(8f, 10.5f)
        lineTo(8f, 8f)
        arcToRelative(4f, 4f, 0f, false, true, 8f, 0f)
        lineTo(16f, 10.5f)
        moveTo(12f, 14.5f)
        lineTo(12f, 16.5f)
    }

    /** A fingertip drawn down the screen. */
    val SwipeDown: ImageVector = v2Glyph("setting_swipe_down") {
        circle(12f, 6.5f, 2.5f)
        moveTo(12f, 9f)
        lineTo(12f, 20f)
        moveTo(8.5f, 16.5f)
        lineTo(12f, 20f)
        lineTo(15.5f, 16.5f)
    }

    /** A fingertip drawn up the screen. */
    val SwipeUp: ImageVector = v2Glyph("setting_swipe_up") {
        circle(12f, 17.5f, 2.5f)
        moveTo(12f, 15f)
        lineTo(12f, 4f)
        moveTo(8.5f, 7.5f)
        lineTo(12f, 4f)
        lineTo(15.5f, 7.5f)
    }

    /** A fingertip drawn to the left. */
    val SwipeLeft: ImageVector = v2Glyph("setting_swipe_left") {
        circle(17.5f, 12f, 2.5f)
        moveTo(15f, 12f)
        lineTo(4f, 12f)
        moveTo(7.5f, 8.5f)
        lineTo(4f, 12f)
        lineTo(7.5f, 15.5f)
    }

    /** A fingertip drawn to the right. */
    val SwipeRight: ImageVector = v2Glyph("setting_swipe_right") {
        circle(6.5f, 12f, 2.5f)
        moveTo(9f, 12f)
        lineTo(20f, 12f)
        moveTo(16.5f, 8.5f)
        lineTo(20f, 12f)
        lineTo(16.5f, 15.5f)
    }

    /** A pill-shaped button with a dot: the Home button. */
    val HomeButton: ImageVector = v2Glyph("setting_home_button") {
        roundedRect(left = 3.5f, top = 8f, width = 17f, height = 8f, radius = 4f)
        circle(12f, 12f, 1.5f)
    }

    /** A lightning bolt: something done straight from what was typed. */
    val Bolt: ImageVector = v2Glyph("setting_bolt") {
        moveTo(13.5f, 3f)
        lineTo(6f, 13.5f)
        lineTo(11.5f, 13.5f)
        lineTo(10.5f, 21f)
        lineTo(18f, 10.5f)
        lineTo(12.5f, 10.5f)
        close()
    }

    /** A browser window, its bar and three dots: a page from the web. */
    val Browser: ImageVector = v2Glyph("setting_browser") {
        roundedRect(left = 3.5f, top = 4.5f, width = 17f, height = 15f, radius = 2.5f)
        moveTo(3.5f, 9f)
        lineTo(20.5f, 9f)
        dot(6.5f, 6.75f)
        dot(9f, 6.75f)
        dot(11.5f, 6.75f)
    }

    /** A touch with two rings: two quick taps. */
    val DoubleTap: ImageVector = v2Glyph("setting_double_tap") {
        circle(12f, 12f, 2.5f)
        circle(12f, 12f, 5.5f)
        circle(12f, 12f, 8.5f)
    }

    /** A touch inside a ring three-quarters filled: a press held down. */
    val LongPress: ImageVector = v2Glyph("setting_long_press") {
        circle(12f, 12f, 3f)
        moveTo(12f, 4.5f)
        arcToRelative(7.5f, 7.5f, 0f, true, true, -7.5f, 7.5f)
    }

    /** An app tile with a dot at its corner: notification badges. */
    val Badge: ImageVector = v2Glyph("setting_badge") {
        roundedRect(left = 4f, top = 7f, width = 13f, height = 13f, radius = 3f)
        circle(18.5f, 5.5f, 2.5f)
    }

    /** An arrow up out of a tray: a copy saved out. */
    val Export: ImageVector = v2Glyph("setting_export") {
        moveTo(4f, 14f)
        lineTo(4f, 19.5f)
        lineTo(20f, 19.5f)
        lineTo(20f, 14f)
        moveTo(12f, 15f)
        lineTo(12f, 4f)
        moveTo(8.5f, 7.5f)
        lineTo(12f, 4f)
        lineTo(15.5f, 7.5f)
    }

    /** An arrow down into a tray: a copy brought back in. */
    val Import: ImageVector = v2Glyph("setting_import") {
        moveTo(4f, 14f)
        lineTo(4f, 19.5f)
        lineTo(20f, 19.5f)
        lineTo(20f, 14f)
        moveTo(12f, 4f)
        lineTo(12f, 15f)
        moveTo(8.5f, 11.5f)
        lineTo(12f, 15f)
        lineTo(15.5f, 11.5f)
    }

    /** A circular arrow: back to the defaults. */
    val Reset: ImageVector = v2Glyph("setting_reset") {
        moveTo(19f, 12f)
        arcToRelative(7f, 7f, 0f, true, true, -2.05f, -4.95f)
        moveTo(17.2f, 3.6f)
        lineTo(16.95f, 7.05f)
        lineTo(13.5f, 7.2f)
    }

    fun forRow(row: SettingRow): ImageVector = when (row) {
        SettingRow.Appearance -> V2Glyphs.Palette
        SettingRow.HomeScreen -> V2Glyphs.Home
        SettingRow.Search -> V2Glyphs.Search
        SettingRow.Gestures -> V2Glyphs.Gestures
        SettingRow.Widgets -> V2Glyphs.Widgets
        SettingRow.Notifications -> V2Glyphs.Bell
        SettingRow.Backup -> V2Glyphs.Cloud
        SettingRow.About -> V2Glyphs.Info
        SettingRow.HiddenApps -> Hidden
        SettingRow.Accent -> Accent
        SettingRow.ThemedIcons -> V2Glyphs.Monochrome
        SettingRow.CornerRadius -> V2Glyphs.CornerRadius
        SettingRow.IconShape -> V2Glyphs.ShapeCircle
        SettingRow.TextSize -> V2Glyphs.TypeGlyph
        SettingRow.ImportPalette -> Paste
        SettingRow.BackgroundOpacity -> Opacity
        SettingRow.WallpaperBlur -> Blur
        SettingRow.WallpaperDim -> Dim
        SettingRow.Density -> Density
        SettingRow.Font -> Font
        SettingRow.IconPack -> IconPack
        SettingRow.PaletteDark -> Moon
        SettingRow.PaletteLight -> Sun
        SettingRow.AppLabels -> Caption
        SettingRow.Clock -> V2Glyphs.Clock
        SettingRow.ClockFace -> V2Glyphs.DotMatrix
        SettingRow.NextAlarm -> V2Glyphs.Bell
        SettingRow.Columns -> Columns
        SettingRow.Rows -> Rows
        SettingRow.IconSize -> V2Glyphs.Resize
        SettingRow.Weather -> V2Glyphs.Weather
        SettingRow.WeatherLocation -> V2Glyphs.Navigation
        SettingRow.WeatherCity -> V2Glyphs.Map
        SettingRow.WeatherUnits -> ThermometerGlyph
        SettingRow.SearchEngine -> V2Glyphs.Globe
        SettingRow.AppOrder -> Sort
        SettingRow.AllAppsLayout -> AppsLayout
        SettingRow.LearnFromUsage -> V2Glyphs.Bulb
        SettingRow.ClearUsage -> Trash
        SettingRow.ContactsSearch -> V2Glyphs.Contact
        SettingRow.CalendarSearch -> V2Glyphs.Calendar
        SettingRow.FilesSearch -> V2Glyphs.Folder
        SettingRow.QuickActions -> Bolt
        SettingRow.OnlineResults -> V2Glyphs.Cloud
        SettingRow.WikipediaSearch -> V2Glyphs.Book
        SettingRow.WikiAddress -> V2Glyphs.Edit
        SettingRow.WebsitePreviews -> Browser
        SettingRow.CurrencyRates -> V2Glyphs.Bank
        SettingRow.SearchAccessRow -> V2Glyphs.ShieldCheck
        SettingRow.LockScreenAccess -> Lock
        SettingRow.PullDown -> SwipeDown
        SettingRow.SwipeUp -> SwipeUp
        SettingRow.DoubleTap -> DoubleTap
        SettingRow.LongPress -> LongPress
        SettingRow.EdgeSwipeLeft -> SwipeLeft
        SettingRow.EdgeSwipeRight -> SwipeRight
        SettingRow.HomeButton -> HomeButton
        SettingRow.AddWidget -> V2Glyphs.Plus
        SettingRow.NotificationAccess -> V2Glyphs.ShieldCheck
        SettingRow.Badges -> Badge
        SettingRow.MediaCard -> V2Glyphs.Play
        SettingRow.SaveBackup -> Export
        SettingRow.RestoreBackup -> Import
        SettingRow.Version -> V2Glyphs.Info
        SettingRow.ResetAppearance -> Reset
        SettingRow.ResetIcons -> V2Glyphs.Grid
        SettingRow.UsePalette -> V2Glyphs.Palette
        SettingRow.SharePalette -> V2Glyphs.Send
        SettingRow.DeletePalette -> Trash
        SettingRow.Tags -> V2Glyphs.Tag
        SettingRow.TagFavourites -> V2Glyphs.Star
        SettingRow.NewTag -> V2Glyphs.Plus
        SettingRow.RenameTag -> V2Glyphs.Edit
        SettingRow.PinTag -> Pin
        SettingRow.MoveTagUp -> MoveUp
        SettingRow.MoveTagDown -> MoveDown
        SettingRow.AddTagItems -> V2Glyphs.Plus
        SettingRow.DeleteTag -> Trash
        SettingRow.Profiles -> ProfileGlyphs.Profiles
        SettingRow.SearchTile -> ProfileGlyphs.SearchTile
        SettingRow.ForceThemedIcons -> V2Glyphs.DotMatrix
        SettingRow.LiveIcons -> V2Glyphs.Clock
        SettingRow.LegacyIconInset -> V2Glyphs.Resize
        SettingRow.SearchKeyboard -> Keyboard
    }
}

private const val SUN_RAYS = 8
private const val SUN_DISC_RADIUS = 4f
private const val SUN_RAY_START = 6.5f
private const val SUN_RAY_END = 9f

private const val BLUR_DOTS = 8
private const val BLUR_RING_RADIUS = 7.5f

/** A full circle, drawn as two half arcs from its top. */
private fun PathBuilder.circle(centerX: Float, centerY: Float, radius: Float) {
    moveTo(centerX, centerY - radius)
    arcToRelative(radius, radius, 0f, true, true, 0f, 2 * radius)
    arcToRelative(radius, radius, 0f, true, true, 0f, -2 * radius)
}

/** A dot the size of the stroke: a near-zero line with round caps. */
private fun PathBuilder.dot(x: Float, y: Float) {
    moveTo(x, y)
    lineTo(x + DOT_LENGTH, y)
}

private const val DOT_LENGTH = 0.01f

/** A closed rectangle with rounded corners, drawn clockwise from the top-left corner's end. */
private fun PathBuilder.roundedRect(left: Float, top: Float, width: Float, height: Float, radius: Float) {
    val straightWidth = width - 2 * radius
    val straightHeight = height - 2 * radius
    moveTo(left + radius, top)
    horizontalLineToRelative(straightWidth)
    arcToRelative(radius, radius, 0f, false, true, radius, radius)
    verticalLineToRelative(straightHeight)
    arcToRelative(radius, radius, 0f, false, true, -radius, radius)
    horizontalLineToRelative(-straightWidth)
    arcToRelative(radius, radius, 0f, false, true, -radius, -radius)
    verticalLineToRelative(-straightHeight)
    arcToRelative(radius, radius, 0f, false, true, radius, -radius)
    close()
}
