package com.vijayabaskar.nlauncher.ui

import androidx.compose.ui.graphics.vector.ImageVector
import com.vijayabaskar.nlauncher.settingsearch.SettingCategory
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs

/**
 * One kit glyph per [SettingCategory], so a setting's row shows what kind of page it opens without
 * loading the Settings app's icons.
 */
internal object SettingGlyphs {
    fun forCategory(category: SettingCategory): ImageVector = when (category) {
        SettingCategory.Network -> V2Glyphs.Globe
        SettingCategory.Connections -> V2Glyphs.Bluetooth
        SettingCategory.Display -> V2Glyphs.Sun
        SettingCategory.Sound -> V2Glyphs.Sound
        SettingCategory.Battery -> V2Glyphs.Battery
        SettingCategory.Storage -> V2Glyphs.Storage
        SettingCategory.Apps -> V2Glyphs.Grid
        SettingCategory.Privacy -> V2Glyphs.ShieldCheck
        SettingCategory.System -> V2Glyphs.Smartphone
        SettingCategory.Launcher -> V2Glyphs.Terminal
    }
}

/** The launcher settings pages whose rows show a glyph. */
internal enum class SettingsGlyphPage { Main, Appearance, HomeScreen, Search, Gestures, Widgets, Notifications, Backup, About, PaletteEditor, Tags, Tag }

/**
 * Every launcher settings row that shows a glyph, with the page it sits on. [SettingRowGlyphs]
 * picks each one, and no two rows on one page share a glyph. Rows that repeat one per item, such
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
    ClockFace(SettingsGlyphPage.HomeScreen),
    NextAlarm(SettingsGlyphPage.HomeScreen),
    ClockBattery(SettingsGlyphPage.HomeScreen),
    HideStatusBar(SettingsGlyphPage.HomeScreen),
    AllDayEvents(SettingsGlyphPage.HomeScreen),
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
    NotesSearch(SettingsGlyphPage.Search),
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
    GlassWidgets(SettingsGlyphPage.Widgets),
    WallpaperAccess(SettingsGlyphPage.Widgets),

    NotificationAccess(SettingsGlyphPage.Notifications),
    Badges(SettingsGlyphPage.Notifications),
    MediaCard(SettingsGlyphPage.Notifications),
    MusicPlayers(SettingsGlyphPage.Notifications),

    SaveBackup(SettingsGlyphPage.Backup),
    RestoreBackup(SettingsGlyphPage.Backup),

    Version(SettingsGlyphPage.About),
    ResetAppearance(SettingsGlyphPage.About),
    ResetIcons(SettingsGlyphPage.About),

    UsePalette(SettingsGlyphPage.PaletteEditor),
    SharePalette(SettingsGlyphPage.PaletteEditor),
    DeletePalette(SettingsGlyphPage.PaletteEditor),

    TagFavourites(SettingsGlyphPage.Tags),

    RenameTag(SettingsGlyphPage.Tag),
    PinTag(SettingsGlyphPage.Tag),
    AddTagItems(SettingsGlyphPage.Tag),
    DeleteTag(SettingsGlyphPage.Tag),
}

/** The kit glyph each launcher settings row draws, and the few that other screens share with a row. */
internal object SettingRowGlyphs {
    /** An eye with a slash: apps kept out of the list and search. */
    val Hidden: ImageVector get() = V2Glyphs.EyeOff

    /** A lightning bolt: something done straight from what was typed, and a charging battery. */
    val Bolt: ImageVector get() = V2Glyphs.Bolt

    /** A browser window: a page from the web. */
    val Browser: ImageVector get() = V2Glyphs.Browser

    fun forRow(row: SettingRow): ImageVector = when (row) {
        SettingRow.Appearance -> V2Glyphs.Palette
        SettingRow.HomeScreen -> V2Glyphs.Home
        SettingRow.Search -> V2Glyphs.Search
        SettingRow.Gestures -> V2Glyphs.Gestures
        SettingRow.Widgets -> V2Glyphs.Widgets
        SettingRow.Notifications -> V2Glyphs.Bell
        SettingRow.Backup -> V2Glyphs.CloudUpload
        SettingRow.About -> V2Glyphs.Info
        SettingRow.HiddenApps -> V2Glyphs.EyeOff
        SettingRow.ThemedIcons -> V2Glyphs.Monochrome
        SettingRow.CornerRadius -> V2Glyphs.CornerRadius
        SettingRow.IconShape -> V2Glyphs.IconShape
        SettingRow.TextSize -> V2Glyphs.TextSize
        SettingRow.ImportPalette -> V2Glyphs.Paste
        SettingRow.BackgroundOpacity -> V2Glyphs.Opacity
        SettingRow.WallpaperBlur -> V2Glyphs.Blur
        SettingRow.WallpaperDim -> V2Glyphs.Dim
        SettingRow.Density -> V2Glyphs.Density
        SettingRow.Font -> V2Glyphs.Typeface
        SettingRow.IconPack -> V2Glyphs.IconPack
        SettingRow.PaletteDark -> V2Glyphs.Moon
        SettingRow.PaletteLight -> V2Glyphs.Sun
        SettingRow.AppLabels -> V2Glyphs.Caption
        SettingRow.ClockFace -> V2Glyphs.Clock
        SettingRow.NextAlarm -> V2Glyphs.Bell
        SettingRow.ClockBattery -> V2Glyphs.Battery
        SettingRow.HideStatusBar -> V2Glyphs.StatusBar
        SettingRow.AllDayEvents -> V2Glyphs.Calendar
        SettingRow.Columns -> V2Glyphs.Columns
        SettingRow.Rows -> V2Glyphs.Rows
        SettingRow.IconSize -> V2Glyphs.Resize
        SettingRow.Weather -> V2Glyphs.Weather
        SettingRow.WeatherLocation -> V2Glyphs.Navigation
        SettingRow.WeatherCity -> V2Glyphs.Map
        SettingRow.WeatherUnits -> V2Glyphs.Thermometer
        SettingRow.SearchEngine -> V2Glyphs.Globe
        SettingRow.AppOrder -> V2Glyphs.Sort
        SettingRow.AllAppsLayout -> V2Glyphs.AppsLayout
        SettingRow.LearnFromUsage -> V2Glyphs.Bulb
        SettingRow.ClearUsage -> V2Glyphs.Trash
        SettingRow.ContactsSearch -> V2Glyphs.Contact
        SettingRow.CalendarSearch -> V2Glyphs.Calendar
        SettingRow.FilesSearch -> V2Glyphs.Folder
        SettingRow.NotesSearch -> V2Glyphs.Note
        SettingRow.QuickActions -> V2Glyphs.Bolt
        SettingRow.OnlineResults -> V2Glyphs.Cloud
        SettingRow.WikipediaSearch -> V2Glyphs.Book
        SettingRow.WikiAddress -> V2Glyphs.Edit
        SettingRow.WebsitePreviews -> V2Glyphs.Browser
        SettingRow.CurrencyRates -> V2Glyphs.Bank
        SettingRow.SearchAccessRow -> V2Glyphs.ShieldCheck
        SettingRow.LockScreenAccess -> V2Glyphs.Lock
        SettingRow.PullDown -> V2Glyphs.SwipeDown
        SettingRow.SwipeUp -> V2Glyphs.SwipeUp
        SettingRow.DoubleTap -> V2Glyphs.DoubleTap
        SettingRow.LongPress -> V2Glyphs.LongPress
        SettingRow.EdgeSwipeLeft -> V2Glyphs.SwipeLeft
        SettingRow.EdgeSwipeRight -> V2Glyphs.SwipeRight
        SettingRow.HomeButton -> V2Glyphs.Home
        SettingRow.AddWidget -> V2Glyphs.Plus
        SettingRow.GlassWidgets -> V2Glyphs.Blur
        SettingRow.WallpaperAccess -> V2Glyphs.ShieldCheck
        SettingRow.NotificationAccess -> V2Glyphs.ShieldCheck
        SettingRow.Badges -> V2Glyphs.Badge
        SettingRow.MediaCard -> V2Glyphs.Play
        SettingRow.MusicPlayers -> V2Glyphs.Music
        SettingRow.SaveBackup -> V2Glyphs.Upload
        SettingRow.RestoreBackup -> V2Glyphs.Download
        SettingRow.Version -> V2Glyphs.Info
        SettingRow.ResetAppearance -> V2Glyphs.Reset
        SettingRow.ResetIcons -> V2Glyphs.Grid
        SettingRow.UsePalette -> V2Glyphs.Palette
        SettingRow.SharePalette -> V2Glyphs.Share
        SettingRow.DeletePalette -> V2Glyphs.Trash
        SettingRow.Tags -> V2Glyphs.Tag
        SettingRow.TagFavourites -> V2Glyphs.Star
        SettingRow.RenameTag -> V2Glyphs.Edit
        SettingRow.PinTag -> V2Glyphs.Pin
        SettingRow.AddTagItems -> V2Glyphs.Plus
        SettingRow.DeleteTag -> V2Glyphs.Trash
        SettingRow.Profiles -> V2Glyphs.Profiles
        SettingRow.SearchTile -> V2Glyphs.SearchTile
        SettingRow.ForceThemedIcons -> V2Glyphs.ThemedIcons
        SettingRow.LiveIcons -> V2Glyphs.Clock
        SettingRow.LegacyIconInset -> V2Glyphs.Resize
        SettingRow.SearchKeyboard -> V2Glyphs.Keyboard
    }
}
