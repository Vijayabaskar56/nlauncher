package com.vijayabaskar.nlauncher.settings

import kotlinx.serialization.Serializable

/**
 * What the launcher shows above its list while nothing is typed, and what its gestures do. Plain
 * Kotlin with no Android imports, like the rest of the settings.
 */
@Serializable
data class HomeSettings(
    val showClock: Boolean = true,
    /** A card with the playing track and its controls. Needs notification access. */
    val showMedia: Boolean = true,
    /** A count on an app's icon while it has notifications. Needs notification access. */
    val showBadges: Boolean = true,
    /** App widgets, top to bottom. */
    val widgets: List<PlacedWidget> = emptyList(),
    /** Only the gestures the user changed. Read through [actionFor], which fills in the defaults. */
    val gestures: Map<HomeGesture, GestureAction> = emptyMap(),
) {
    fun actionFor(gesture: HomeGesture): GestureAction = gestures[gesture] ?: gesture.defaultAction
}

/** One app widget on the home list. */
@Serializable
data class PlacedWidget(
    /** The id the system gave this widget. It is only valid while the system still holds it. */
    val appWidgetId: Int,
    /**
     * The widget's provider as a flattened component name. It outlives [appWidgetId], so a widget
     * can be set up again after a restore or after the launcher's data was cleared.
     */
    val provider: String,
    val heightDp: Int = DEFAULT_HEIGHT_DP,
) {
    companion object {
        const val DEFAULT_HEIGHT_DP = 160
        const val MIN_HEIGHT_DP = 56
        const val MAX_HEIGHT_DP = 640
    }
}

/** A gesture on the launcher's own screen. Rows keep their tap and long press. */
@Serializable
enum class HomeGesture(val defaultAction: GestureAction) {
    /** A pull down on the list while it rests at its top. */
    PullDown(GestureAction.Notifications),
    SwipeLeft(GestureAction.None),
    SwipeRight(GestureAction.None),

    /** On empty space, off the rows. */
    DoubleTap(GestureAction.None),

    /** On empty space, off the rows. */
    LongPress(GestureAction.LauncherSettings),
}

/** What a gesture does. Only [LockScreen] needs access the user must grant. */
@Serializable
enum class GestureAction {
    None,
    Notifications,
    QuickSettings,
    LauncherSettings,

    /** Turns the screen off and locks the phone. Needs the launcher's accessibility service. */
    LockScreen,
}
