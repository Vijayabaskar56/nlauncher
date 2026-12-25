package com.vijayabaskar.nlauncher.settingsearch

import android.content.Intent
import android.os.Build.VERSION_CODES
import android.provider.Settings
import androidx.annotation.StringRes
import com.vijayabaskar.nlauncher.R

/** API 1: the page has existed as long as Android has, and the launcher's own sections always do. */
private const val ALWAYS = VERSION_CODES.BASE
private const val API_SETTINGS_PANEL = VERSION_CODES.Q
private const val KEYWORD_SEPARATOR = ','
private const val ID_PREFIX = "setting:"

/**
 * One row of the catalogue, as plain data so the JVM tests can check it without a device. Strings are
 * resource ids; [SettingsCatalog] reads them. [sinceApi] is the first Android version that has the
 * page, taken from the SDK's `api-versions.xml`, not clamped to minSdk.
 */
data class CatalogEntry(
    val slug: String,
    val target: SettingTarget,
    val sinceApi: Int,
    @StringRes val titleRes: Int,
    @StringRes val keywordsRes: Int,
    val category: SettingCategory,
) {
    /** The usage history stores this, so a slug never changes once shipped. */
    val id: String get() = ID_PREFIX + slug
}

/** The entries a phone on [sdkInt] can open. */
fun List<CatalogEntry>.availableOn(sdkInt: Int): List<CatalogEntry> = filter { entry -> entry.sinceApi <= sdkInt }

/** A keywords string is a comma-separated list, so one resource holds every alias of a page. */
fun parseKeywords(keywords: String): List<String> =
    keywords.split(KEYWORD_SEPARATOR).map { keyword -> keyword.trim() }.filter { keyword -> keyword.isNotEmpty() }

private fun system(
    slug: String,
    action: String,
    sinceApi: Int,
    @StringRes titleRes: Int,
    @StringRes keywordsRes: Int,
    category: SettingCategory,
) = CatalogEntry(slug, SettingTarget.System(action), sinceApi, titleRes, keywordsRes, category)

private fun launcher(slug: String, section: LauncherSettingsSection, @StringRes titleRes: Int, @StringRes keywordsRes: Int) =
    CatalogEntry(slug, SettingTarget.Launcher(section), ALWAYS, titleRes, keywordsRes, SettingCategory.Launcher)

/**
 * The pages search offers. Android has no public way to search the Settings app, so this is a
 * curated list of pages that have a public action and open with no data URI or extras. Pages the
 * user asks for that have no such action (hotspot, dark theme, the main Do Not Disturb page) lend
 * their words to the nearest page that does. The `Settings.Panel` constants are compile-time
 * strings, so naming them never loads the class on a phone older than API 29.
 */
val SettingsCatalogEntries: List<CatalogEntry> = listOf(
    // Network
    system("network-internet", Settings.ACTION_WIRELESS_SETTINGS, ALWAYS, R.string.setting_search_network_internet, R.string.setting_search_network_internet_keywords, SettingCategory.Network),
    system("internet-panel", Settings.Panel.ACTION_INTERNET_CONNECTIVITY, API_SETTINGS_PANEL, R.string.setting_search_internet_panel, R.string.setting_search_internet_panel_keywords, SettingCategory.Network),
    system("wifi", Settings.ACTION_WIFI_SETTINGS, ALWAYS, R.string.setting_search_wifi, R.string.setting_search_wifi_keywords, SettingCategory.Network),
    system("wifi-panel", Settings.Panel.ACTION_WIFI, API_SETTINGS_PANEL, R.string.setting_search_wifi_panel, R.string.setting_search_wifi_panel_keywords, SettingCategory.Network),
    system("wifi-preferences", Settings.ACTION_WIFI_IP_SETTINGS, VERSION_CODES.CUPCAKE, R.string.setting_search_wifi_preferences, R.string.setting_search_wifi_preferences_keywords, SettingCategory.Network),
    system("mobile-network", Settings.ACTION_NETWORK_OPERATOR_SETTINGS, VERSION_CODES.CUPCAKE, R.string.setting_search_mobile_network, R.string.setting_search_mobile_network_keywords, SettingCategory.Network),
    system("roaming", Settings.ACTION_DATA_ROAMING_SETTINGS, VERSION_CODES.CUPCAKE, R.string.setting_search_roaming, R.string.setting_search_roaming_keywords, SettingCategory.Network),
    system("access-point-names", Settings.ACTION_APN_SETTINGS, ALWAYS, R.string.setting_search_apn, R.string.setting_search_apn_keywords, SettingCategory.Network),
    system("data-usage", Settings.ACTION_DATA_USAGE_SETTINGS, VERSION_CODES.P, R.string.setting_search_data_usage, R.string.setting_search_data_usage_keywords, SettingCategory.Network),
    system("airplane-mode", Settings.ACTION_AIRPLANE_MODE_SETTINGS, VERSION_CODES.CUPCAKE, R.string.setting_search_airplane_mode, R.string.setting_search_airplane_mode_keywords, SettingCategory.Network),
    system("vpn", Settings.ACTION_VPN_SETTINGS, VERSION_CODES.N, R.string.setting_search_vpn, R.string.setting_search_vpn_keywords, SettingCategory.Network),

    // Connections
    system("bluetooth", Settings.ACTION_BLUETOOTH_SETTINGS, ALWAYS, R.string.setting_search_bluetooth, R.string.setting_search_bluetooth_keywords, SettingCategory.Connections),
    system("nfc", Settings.ACTION_NFC_SETTINGS, VERSION_CODES.JELLY_BEAN, R.string.setting_search_nfc, R.string.setting_search_nfc_keywords, SettingCategory.Connections),
    system("nfc-panel", Settings.Panel.ACTION_NFC, API_SETTINGS_PANEL, R.string.setting_search_nfc_panel, R.string.setting_search_nfc_panel_keywords, SettingCategory.Connections),
    system("contactless-payments", Settings.ACTION_NFC_PAYMENT_SETTINGS, VERSION_CODES.KITKAT, R.string.setting_search_contactless_payments, R.string.setting_search_contactless_payments_keywords, SettingCategory.Connections),
    system("wallet", Settings.ACTION_QUICK_ACCESS_WALLET_SETTINGS, VERSION_CODES.R, R.string.setting_search_wallet, R.string.setting_search_wallet_keywords, SettingCategory.Connections),
    system("cast", Settings.ACTION_CAST_SETTINGS, VERSION_CODES.LOLLIPOP, R.string.setting_search_cast, R.string.setting_search_cast_keywords, SettingCategory.Connections),
    system("printing", Settings.ACTION_PRINT_SETTINGS, VERSION_CODES.KITKAT, R.string.setting_search_printing, R.string.setting_search_printing_keywords, SettingCategory.Connections),

    // Display
    system("display", Settings.ACTION_DISPLAY_SETTINGS, ALWAYS, R.string.setting_search_display, R.string.setting_search_display_keywords, SettingCategory.Display),
    system("night-light", Settings.ACTION_NIGHT_DISPLAY_SETTINGS, VERSION_CODES.O, R.string.setting_search_night_light, R.string.setting_search_night_light_keywords, SettingCategory.Display),
    system("auto-rotate", Settings.ACTION_AUTO_ROTATE_SETTINGS, VERSION_CODES.S, R.string.setting_search_auto_rotate, R.string.setting_search_auto_rotate_keywords, SettingCategory.Display),
    system("screen-saver", Settings.ACTION_DREAM_SETTINGS, VERSION_CODES.JELLY_BEAN_MR2, R.string.setting_search_screen_saver, R.string.setting_search_screen_saver_keywords, SettingCategory.Display),
    // An Intent action, not a Settings one: the system's wallpaper picker.
    system("wallpaper", Intent.ACTION_SET_WALLPAPER, ALWAYS, R.string.setting_search_wallpaper, R.string.setting_search_wallpaper_keywords, SettingCategory.Display),

    // Sound and notifications
    system("sound", Settings.ACTION_SOUND_SETTINGS, ALWAYS, R.string.setting_search_sound, R.string.setting_search_sound_keywords, SettingCategory.Sound),
    system("volume-panel", Settings.Panel.ACTION_VOLUME, API_SETTINGS_PANEL, R.string.setting_search_volume_panel, R.string.setting_search_volume_panel_keywords, SettingCategory.Sound),
    system("do-not-disturb", Settings.ACTION_ZEN_MODE_PRIORITY_SETTINGS, VERSION_CODES.O, R.string.setting_search_do_not_disturb, R.string.setting_search_do_not_disturb_keywords, SettingCategory.Sound),
    system("notifications", Settings.ACTION_ALL_APPS_NOTIFICATION_SETTINGS, VERSION_CODES.TIRAMISU, R.string.setting_search_notifications, R.string.setting_search_notifications_keywords, SettingCategory.Sound),

    // Battery
    // An Intent action, not a Settings one: Settings has no public action for the battery page itself.
    system("battery", Intent.ACTION_POWER_USAGE_SUMMARY, VERSION_CODES.DONUT, R.string.setting_search_battery, R.string.setting_search_battery_keywords, SettingCategory.Battery),
    system("battery-saver", Settings.ACTION_BATTERY_SAVER_SETTINGS, VERSION_CODES.LOLLIPOP_MR1, R.string.setting_search_battery_saver, R.string.setting_search_battery_saver_keywords, SettingCategory.Battery),
    system("battery-optimisation", Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS, VERSION_CODES.M, R.string.setting_search_battery_optimisation, R.string.setting_search_battery_optimisation_keywords, SettingCategory.Battery),

    // Storage
    system("storage", Settings.ACTION_INTERNAL_STORAGE_SETTINGS, VERSION_CODES.CUPCAKE, R.string.setting_search_storage, R.string.setting_search_storage_keywords, SettingCategory.Storage),

    // Apps and special app access
    system("apps", Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS, VERSION_CODES.CUPCAKE, R.string.setting_search_apps, R.string.setting_search_apps_keywords, SettingCategory.Apps),
    system("default-apps", Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS, VERSION_CODES.N, R.string.setting_search_default_apps, R.string.setting_search_default_apps_keywords, SettingCategory.Apps),
    system("home-app", Settings.ACTION_HOME_SETTINGS, VERSION_CODES.LOLLIPOP, R.string.setting_search_home_app, R.string.setting_search_home_app_keywords, SettingCategory.Apps),
    system("display-over-apps", Settings.ACTION_MANAGE_OVERLAY_PERMISSION, VERSION_CODES.M, R.string.setting_search_display_over_apps, R.string.setting_search_display_over_apps_keywords, SettingCategory.Apps),
    system("modify-system-settings", Settings.ACTION_MANAGE_WRITE_SETTINGS, VERSION_CODES.M, R.string.setting_search_modify_system_settings, R.string.setting_search_modify_system_settings_keywords, SettingCategory.Apps),
    system("install-unknown-apps", Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, VERSION_CODES.O, R.string.setting_search_install_unknown_apps, R.string.setting_search_install_unknown_apps_keywords, SettingCategory.Apps),
    system("usage-access", Settings.ACTION_USAGE_ACCESS_SETTINGS, VERSION_CODES.LOLLIPOP, R.string.setting_search_usage_access, R.string.setting_search_usage_access_keywords, SettingCategory.Apps),
    system("notification-access", Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS, VERSION_CODES.LOLLIPOP_MR1, R.string.setting_search_notification_access, R.string.setting_search_notification_access_keywords, SettingCategory.Apps),
    system("do-not-disturb-access", Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS, VERSION_CODES.M, R.string.setting_search_do_not_disturb_access, R.string.setting_search_do_not_disturb_access_keywords, SettingCategory.Apps),
    system("all-files-access", Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION, VERSION_CODES.R, R.string.setting_search_all_files_access, R.string.setting_search_all_files_access_keywords, SettingCategory.Apps),

    // Security and privacy
    system("security", Settings.ACTION_SECURITY_SETTINGS, ALWAYS, R.string.setting_search_security, R.string.setting_search_security_keywords, SettingCategory.Privacy),
    system("privacy", Settings.ACTION_PRIVACY_SETTINGS, VERSION_CODES.ECLAIR, R.string.setting_search_privacy, R.string.setting_search_privacy_keywords, SettingCategory.Privacy),
    system("location", Settings.ACTION_LOCATION_SOURCE_SETTINGS, ALWAYS, R.string.setting_search_location, R.string.setting_search_location_keywords, SettingCategory.Privacy),
    system("accounts", Settings.ACTION_SYNC_SETTINGS, VERSION_CODES.CUPCAKE, R.string.setting_search_accounts, R.string.setting_search_accounts_keywords, SettingCategory.Privacy),
    system("add-account", Settings.ACTION_ADD_ACCOUNT, VERSION_CODES.FROYO, R.string.setting_search_add_account, R.string.setting_search_add_account_keywords, SettingCategory.Privacy),

    // System
    system("all-settings", Settings.ACTION_SETTINGS, ALWAYS, R.string.setting_search_all_settings, R.string.setting_search_all_settings_keywords, SettingCategory.System),
    system("accessibility", Settings.ACTION_ACCESSIBILITY_SETTINGS, VERSION_CODES.ECLAIR, R.string.setting_search_accessibility, R.string.setting_search_accessibility_keywords, SettingCategory.System),
    system("captions", Settings.ACTION_CAPTIONING_SETTINGS, VERSION_CODES.KITKAT, R.string.setting_search_captions, R.string.setting_search_captions_keywords, SettingCategory.System),
    system("languages", Settings.ACTION_LOCALE_SETTINGS, ALWAYS, R.string.setting_search_languages, R.string.setting_search_languages_keywords, SettingCategory.System),
    system("regional-preferences", Settings.ACTION_REGIONAL_PREFERENCES_SETTINGS, VERSION_CODES.UPSIDE_DOWN_CAKE, R.string.setting_search_regional_preferences, R.string.setting_search_regional_preferences_keywords, SettingCategory.System),
    system("keyboard", Settings.ACTION_INPUT_METHOD_SETTINGS, VERSION_CODES.CUPCAKE, R.string.setting_search_keyboard, R.string.setting_search_keyboard_keywords, SettingCategory.System),
    system("physical-keyboard", Settings.ACTION_HARD_KEYBOARD_SETTINGS, VERSION_CODES.N, R.string.setting_search_physical_keyboard, R.string.setting_search_physical_keyboard_keywords, SettingCategory.System),
    system("personal-dictionary", Settings.ACTION_USER_DICTIONARY_SETTINGS, VERSION_CODES.CUPCAKE, R.string.setting_search_personal_dictionary, R.string.setting_search_personal_dictionary_keywords, SettingCategory.System),
    system("voice-input", Settings.ACTION_VOICE_INPUT_SETTINGS, VERSION_CODES.LOLLIPOP, R.string.setting_search_voice_input, R.string.setting_search_voice_input_keywords, SettingCategory.System),
    system("date-time", Settings.ACTION_DATE_SETTINGS, ALWAYS, R.string.setting_search_date_time, R.string.setting_search_date_time_keywords, SettingCategory.System),
    system("developer-options", Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS, VERSION_CODES.CUPCAKE, R.string.setting_search_developer_options, R.string.setting_search_developer_options_keywords, SettingCategory.System),
    system("about-phone", Settings.ACTION_DEVICE_INFO_SETTINGS, VERSION_CODES.FROYO, R.string.setting_search_about_phone, R.string.setting_search_about_phone_keywords, SettingCategory.System),

    // This launcher's own settings
    launcher("launcher-appearance", LauncherSettingsSection.Appearance, R.string.setting_search_launcher_appearance, R.string.setting_search_launcher_appearance_keywords),
    launcher("launcher-panel", LauncherSettingsSection.Panel, R.string.setting_search_launcher_panel, R.string.setting_search_launcher_panel_keywords),
    launcher("launcher-text", LauncherSettingsSection.Text, R.string.setting_search_launcher_text, R.string.setting_search_launcher_text_keywords),
    launcher("launcher-icons", LauncherSettingsSection.Icons, R.string.setting_search_launcher_icons, R.string.setting_search_launcher_icons_keywords),
    launcher("launcher-hidden-apps", LauncherSettingsSection.Apps, R.string.setting_search_launcher_hidden_apps, R.string.setting_search_launcher_hidden_apps_keywords),
    launcher("launcher-home", LauncherSettingsSection.Home, R.string.setting_search_launcher_home, R.string.setting_search_launcher_home_keywords),
    launcher("launcher-clock-battery", LauncherSettingsSection.Home, R.string.setting_search_launcher_clock_battery, R.string.setting_search_launcher_clock_battery_keywords),
    launcher("launcher-hide-status-bar", LauncherSettingsSection.Home, R.string.setting_search_launcher_hide_status_bar, R.string.setting_search_launcher_hide_status_bar_keywords),
    launcher("launcher-all-day-events", LauncherSettingsSection.Home, R.string.setting_search_launcher_all_day_events, R.string.setting_search_launcher_all_day_events_keywords),
    launcher("launcher-home-columns",LauncherSettingsSection.Home, R.string.setting_search_launcher_home_columns, R.string.setting_search_launcher_home_columns_keywords),
    launcher("launcher-home-rows", LauncherSettingsSection.Home, R.string.setting_search_launcher_home_rows, R.string.setting_search_launcher_home_rows_keywords),
    launcher("launcher-home-icon-size", LauncherSettingsSection.Home, R.string.setting_search_launcher_home_icon_size, R.string.setting_search_launcher_home_icon_size_keywords),
    launcher("launcher-home-labels", LauncherSettingsSection.Home, R.string.setting_search_launcher_home_labels, R.string.setting_search_launcher_home_labels_keywords),
    launcher("launcher-home-pages", LauncherSettingsSection.Home, R.string.setting_search_launcher_home_pages, R.string.setting_search_launcher_home_pages_keywords),
    launcher("launcher-widgets", LauncherSettingsSection.Widgets, R.string.setting_search_launcher_widgets, R.string.setting_search_launcher_widgets_keywords),
    launcher("launcher-glass-widgets", LauncherSettingsSection.Widgets, R.string.setting_search_launcher_glass_widgets, R.string.setting_search_launcher_glass_widgets_keywords),
    launcher("launcher-notifications", LauncherSettingsSection.Notifications, R.string.setting_search_launcher_notifications, R.string.setting_search_launcher_notifications_keywords),
    launcher("launcher-music-players", LauncherSettingsSection.Notifications, R.string.setting_search_launcher_music_players, R.string.setting_search_launcher_music_players_keywords),
    launcher("launcher-gestures",LauncherSettingsSection.Gestures, R.string.setting_search_launcher_gestures, R.string.setting_search_launcher_gestures_keywords),
    launcher("launcher-search", LauncherSettingsSection.Search, R.string.setting_search_launcher_search, R.string.setting_search_launcher_search_keywords),
    launcher("launcher-app-order", LauncherSettingsSection.Search, R.string.setting_search_launcher_app_order, R.string.setting_search_launcher_app_order_keywords),
    launcher("launcher-apps-layout", LauncherSettingsSection.Search, R.string.setting_search_launcher_apps_layout, R.string.setting_search_launcher_apps_layout_keywords),
    launcher("launcher-learn-usage", LauncherSettingsSection.Search, R.string.setting_search_launcher_learn_usage, R.string.setting_search_launcher_learn_usage_keywords),
    launcher("launcher-clear-history", LauncherSettingsSection.Search, R.string.setting_search_launcher_clear_history, R.string.setting_search_launcher_clear_history_keywords),
    launcher("launcher-backup", LauncherSettingsSection.Backup, R.string.setting_search_launcher_backup, R.string.setting_search_launcher_backup_keywords),
)
