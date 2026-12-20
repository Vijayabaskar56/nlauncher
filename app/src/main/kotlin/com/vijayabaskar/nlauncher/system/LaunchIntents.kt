package com.vijayabaskar.nlauncher.system

/** What an intent that reaches the launcher's activity asks for. */
enum class LaunchPurpose {
    /** The Home button, the launcher icon, or anything this build does not know. */
    Home,

    /** The quick settings tile: open Search with the keyboard up. */
    OpenSearch,

    /** An app asks to pin a shortcut or a widget; the launcher asks the user first. */
    ConfirmPin,
}

/** Plain strings, so the rule needs no Android classes; the activity passes `intent.action`. */
object LaunchActions {
    /** Sent by the Search tile. Not exported as an API: only this app's own tile sends it. */
    const val OPEN_SEARCH = "com.vijayabaskar.nlauncher.action.OPEN_SEARCH"

    /** `LauncherApps.ACTION_CONFIRM_PIN_SHORTCUT`. */
    const val CONFIRM_PIN_SHORTCUT = "android.content.pm.action.CONFIRM_PIN_SHORTCUT"

    /** `LauncherApps.ACTION_CONFIRM_PIN_APPWIDGET`. */
    const val CONFIRM_PIN_APPWIDGET = "android.content.pm.action.CONFIRM_PIN_APPWIDGET"
}

fun launchPurpose(action: String?): LaunchPurpose = when (action) {
    LaunchActions.OPEN_SEARCH -> LaunchPurpose.OpenSearch
    LaunchActions.CONFIRM_PIN_SHORTCUT, LaunchActions.CONFIRM_PIN_APPWIDGET -> LaunchPurpose.ConfirmPin
    else -> LaunchPurpose.Home
}
