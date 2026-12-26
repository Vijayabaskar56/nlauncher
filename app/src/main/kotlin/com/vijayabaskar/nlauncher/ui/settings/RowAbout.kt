package com.vijayabaskar.nlauncher.ui.settings

import androidx.annotation.StringRes
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.apps.ProfileKind
import com.vijayabaskar.nlauncher.commands.QuickActionKind
import com.vijayabaskar.nlauncher.search.SearchProviderId
import com.vijayabaskar.nlauncher.settings.HomeGesture
import com.vijayabaskar.nlauncher.settings.PaletteRole

/**
 * What a settings row is, for "What is this?" in the menu a hold opens: [text] says in a sentence or
 * two what it changes and where that shows. Every row must name one, so a new row cannot ship without.
 *
 * [slug] is the row's own page in search (`SettingsCatalogEntries`), when it has one: its link leads
 * there, and it can be a favourite.
 */
internal enum class RowAbout(@StringRes val text: Int, val slug: String? = null) {
    // Settings
    Appearance(R.string.about_appearance, "launcher-appearance"),
    HomeScreen(R.string.about_home_screen, "launcher-home"),
    Search(R.string.about_search, "launcher-search"),
    Gestures(R.string.about_gestures, "launcher-gestures"),
    Widgets(R.string.about_widgets, "launcher-widgets"),
    Notifications(R.string.about_notifications, "launcher-notifications"),
    Tags(R.string.about_tags),
    HiddenApps(R.string.about_hidden_apps, "launcher-hidden-apps"),
    Profiles(R.string.about_profiles),
    Backup(R.string.about_backup, "launcher-backup"),
    About(R.string.about_about),

    // Appearance
    Theme(R.string.about_theme),
    MonochromeIcons(R.string.about_monochrome_icons),
    ForceMonochromeIcons(R.string.about_force_monochrome_icons),
    CornerRadius(R.string.about_corner_radius),
    IconShape(R.string.about_icon_shape),
    Font(R.string.about_font),
    TextSize(R.string.about_text_size),
    Density(R.string.about_density),
    PaletteDark(R.string.about_palette_dark),
    PaletteLight(R.string.about_palette_light),
    CustomPalette(R.string.about_custom_palette),
    ImportPalette(R.string.about_import_palette),
    BackgroundOpacity(R.string.about_background_opacity),
    WallpaperBlur(R.string.about_wallpaper_blur),
    WallpaperDim(R.string.about_wallpaper_dim),
    IconPack(R.string.about_icon_pack),
    LiveIcons(R.string.about_live_icons),
    LegacyIconInset(R.string.about_legacy_icon_inset),

    // Home screen
    Columns(R.string.about_columns, "launcher-home-columns"),
    Rows(R.string.about_rows, "launcher-home-rows"),
    IconSize(R.string.about_icon_size, "launcher-home-icon-size"),
    AppLabels(R.string.about_app_labels, "launcher-home-labels"),
    ClockFace(R.string.about_clock_face),
    NextAlarm(R.string.about_next_alarm),
    ClockBattery(R.string.about_clock_battery, "launcher-clock-battery"),
    HideStatusBar(R.string.about_hide_status_bar, "launcher-hide-status-bar"),
    AllDayEvents(R.string.about_all_day_events, "launcher-all-day-events"),
    Weather(R.string.about_weather),
    WeatherLocation(R.string.about_weather_location),
    WeatherCity(R.string.about_weather_city),
    WeatherUnits(R.string.about_weather_units),

    // Search
    SearchEngine(R.string.about_search_engine),
    QuickActions(R.string.about_quick_actions),
    AppOrder(R.string.about_app_order, "launcher-app-order"),
    AllAppsLayout(R.string.about_all_apps_layout, "launcher-apps-layout"),
    AppGridColumns(R.string.about_app_grid_columns),
    LearnFromUsage(R.string.about_learn_from_usage, "launcher-learn-usage"),
    SearchKeyboard(R.string.about_search_keyboard),
    DefaultFilters(R.string.about_default_filters),
    ContactsSearch(R.string.about_contacts_search),
    CalendarSearch(R.string.about_calendar_search),
    FilesSearch(R.string.about_files_search),
    NotesSearch(R.string.about_notes_search),
    SearchAccessRow(R.string.about_search_access_row),
    OnlineResults(R.string.about_online_results),
    WikipediaSearch(R.string.about_wikipedia_search),
    WikiAddress(R.string.about_wiki_address),
    WebsitePreviews(R.string.about_website_previews),
    CurrencyRates(R.string.about_currency_rates),
    SearchTile(R.string.about_search_tile),
    ClearUsage(R.string.about_clear_usage, "launcher-clear-history"),

    // Quick actions
    QuickActionsShown(R.string.about_quick_actions_shown),
    ActionOpenLink(R.string.about_action_open_link),
    ActionCall(R.string.about_action_call),
    ActionMessage(R.string.about_action_message),
    ActionEmail(R.string.about_action_email),
    ActionAddContact(R.string.about_action_add_contact),
    ActionSetAlarm(R.string.about_action_set_alarm),
    ActionStartTimer(R.string.about_action_start_timer),
    ActionScheduleEvent(R.string.about_action_schedule_event),
    ActionSearchWeb(R.string.about_action_search_web),
    ActionShowOnMap(R.string.about_action_show_on_map),
    ActionShare(R.string.about_action_share),
    ActionSearchInApp(R.string.about_action_search_in_app),
    ActionCustomIntent(R.string.about_action_custom_intent),
    ActionNewNote(R.string.about_action_new_note),
    WebEngine(R.string.about_web_engine),
    AddWebEngine(R.string.about_add_web_engine),
    SearchApp(R.string.about_search_app),
    AddSearchApp(R.string.about_add_search_app),
    CustomAction(R.string.about_custom_action),
    AddCustomAction(R.string.about_add_custom_action),

    // Gestures
    GestureAccess(R.string.about_gesture_access),
    SwipeUp(R.string.about_swipe_up),
    SwipeDown(R.string.about_swipe_down),
    SwipeRight(R.string.about_swipe_right),
    SwipeLeft(R.string.about_swipe_left),
    SwipeFromLeftEdge(R.string.about_swipe_from_left_edge),
    SwipeFromRightEdge(R.string.about_swipe_from_right_edge),
    DoubleTap(R.string.about_double_tap),
    LongPress(R.string.about_long_press),
    HomeButton(R.string.about_home_button),
    TwoFingerSwipeUp(R.string.about_two_finger_swipe_up),
    TwoFingerSwipeDown(R.string.about_two_finger_swipe_down),
    PinchIn(R.string.about_pinch_in),

    // Widgets
    PlacedWidget(R.string.about_placed_widget),
    WidgetWidth(R.string.about_widget_width),
    WidgetHeight(R.string.about_widget_height),
    AddWidget(R.string.about_add_widget),
    GlassWidgets(R.string.about_glass_widgets, "launcher-glass-widgets"),
    WallpaperAccess(R.string.about_wallpaper_access),

    // Notifications
    NotificationAccess(R.string.about_notification_access),
    Badges(R.string.about_badges),
    MediaCard(R.string.about_media_card),
    MusicPlayers(R.string.about_music_players, "launcher-music-players"),

    // Backup
    SaveBackup(R.string.about_save_backup),
    RestoreBackup(R.string.about_restore_backup),

    // About
    Version(R.string.about_version),
    ResetAppearance(R.string.about_reset_appearance),
    ResetIcons(R.string.about_reset_icons),

    // Palette editor
    UsePalette(R.string.about_use_palette),
    RoleBackground(R.string.about_role_background),
    RoleBackgroundSecondary(R.string.about_role_background_secondary),
    RoleText(R.string.about_role_text),
    RoleSelection(R.string.about_role_selection),
    RoleAccent(R.string.about_role_accent),
    RoleHue(R.string.about_role_hue),
    SharePalette(R.string.about_share_palette),
    DeletePalette(R.string.about_delete_palette),

    // Hidden items, tags and profiles
    HiddenItem(R.string.about_hidden_item),
    Favourites(R.string.about_favourites),
    Tag(R.string.about_tag),
    NewTag(R.string.about_new_tag),
    RenameTag(R.string.about_rename_tag),
    PinTag(R.string.about_pin_tag),
    TaggedItem(R.string.about_tagged_item),
    FavouriteItem(R.string.about_favourite_item),
    AddTagItems(R.string.about_add_tag_items),
    DeleteTag(R.string.about_delete_tag),
    PersonalProfile(R.string.about_personal_profile),
    WorkProfile(R.string.about_work_profile),
    PrivateProfile(R.string.about_private_profile),
    WorkInSearch(R.string.about_work_in_search),
    PrivateInSearch(R.string.about_private_in_search);

    companion object {
        fun of(id: SearchProviderId): RowAbout = when (id) {
            SearchProviderId.Contacts -> ContactsSearch
            SearchProviderId.Calendar -> CalendarSearch
            SearchProviderId.Files -> FilesSearch
            SearchProviderId.QuickActions -> QuickActionsShown
            SearchProviderId.Wikipedia -> WikipediaSearch
            SearchProviderId.Websites -> WebsitePreviews
            SearchProviderId.Currency -> CurrencyRates
            SearchProviderId.Notes -> NotesSearch
        }

        fun of(kind: QuickActionKind): RowAbout = when (kind) {
            QuickActionKind.OpenLink -> ActionOpenLink
            QuickActionKind.Call -> ActionCall
            QuickActionKind.Message -> ActionMessage
            QuickActionKind.Email -> ActionEmail
            QuickActionKind.AddContact -> ActionAddContact
            QuickActionKind.SetAlarm -> ActionSetAlarm
            QuickActionKind.StartTimer -> ActionStartTimer
            QuickActionKind.ScheduleEvent -> ActionScheduleEvent
            QuickActionKind.SearchWeb -> ActionSearchWeb
            QuickActionKind.ShowOnMap -> ActionShowOnMap
            QuickActionKind.Share -> ActionShare
            QuickActionKind.SearchInApp -> ActionSearchInApp
            QuickActionKind.CustomIntent -> ActionCustomIntent
            QuickActionKind.NewNote -> ActionNewNote
        }

        fun of(gesture: HomeGesture): RowAbout = when (gesture) {
            HomeGesture.SwipeUp -> SwipeUp
            HomeGesture.PullDown -> SwipeDown
            HomeGesture.EdgeSwipeRight -> SwipeRight
            HomeGesture.EdgeSwipeLeft -> SwipeLeft
            HomeGesture.SwipeFromLeftEdge -> SwipeFromLeftEdge
            HomeGesture.SwipeFromRightEdge -> SwipeFromRightEdge
            HomeGesture.DoubleTap -> DoubleTap
            HomeGesture.LongPress -> LongPress
            HomeGesture.HomeButton -> HomeButton
            HomeGesture.TwoFingerSwipeUp -> TwoFingerSwipeUp
            HomeGesture.TwoFingerSwipeDown -> TwoFingerSwipeDown
            HomeGesture.PinchIn -> PinchIn
        }

        fun of(role: PaletteRole): RowAbout = when (role) {
            PaletteRole.Background -> RoleBackground
            PaletteRole.BackgroundSecondary -> RoleBackgroundSecondary
            PaletteRole.Text -> RoleText
            PaletteRole.Selection -> RoleSelection
            PaletteRole.Accent -> RoleAccent
            PaletteRole.Red, PaletteRole.Orange, PaletteRole.Yellow, PaletteRole.Green,
            PaletteRole.Blue, PaletteRole.Purple, PaletteRole.Magenta,
            -> RoleHue
        }

        /** The row with the profile's name and state. */
        fun of(kind: ProfileKind): RowAbout = when (kind) {
            ProfileKind.Personal -> PersonalProfile
            ProfileKind.Work -> WorkProfile
            ProfileKind.Private -> PrivateProfile
        }
    }
}
