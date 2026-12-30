package com.vijayabaskar.nlauncher.settings

import kotlinx.serialization.Serializable

/**
 * How the home screen is laid out and what its gestures do. Plain Kotlin with no Android
 * imports, like the rest of the settings.
 */
@Serializable
data class HomeSettings(
    /**
     * The clock row older builds drew at the top of page 0. The clock is a [BuiltinWidgetKind.Clock]
     * widget now: reading a home with this on (older files, where it defaults to on, and a new
     * install) places that widget and turns this off, so a clock removed later never comes back.
     */
    val showClock: Boolean = true,
    /** How the clock draws the time. An unknown face from a newer build reads as the default. */
    val clockFace: ClockFace = ClockFace.DotDigital,
    /** The next alarm beside the clock's date, while one is set. */
    val showNextAlarm: Boolean = true,
    /** The battery level beside the clock's date, and whether it is charging. */
    val showBattery: Boolean = false,
    /** Hides the status bar while Home itself shows. Home keeps the bar's space, so nothing moves. */
    val hideStatusBar: Boolean = false,
    /** The media card on page 0. */
    val showMedia: Boolean = true,
    /** Page 0's row the media card keeps while it is on. Moving or removing the clock leaves it there. */
    val mediaRow: Int = 0,
    /** Packages whose playback the media card and Music widget leave out. A new player is followed. */
    val ignoredPlayers: Set<String> = emptySet(),
    /** All-day events in the Calendar widget. Search always finds them. */
    val showAllDayEvents: Boolean = true,
    /** A count on an app's icon while it has notifications. Needs notification access. */
    val showBadges: Boolean = true,
    /** Built-in widgets and the media card as frosted glass over the wallpaper, instead of on the theme's plate. */
    val glassWidgets: Boolean = false,
    /** Flat, as before: BackupFile counts this array and old builds still restore it as a stack. */
    val widgets: List<PlacedWidget> = emptyList(),
    /** Only the gestures the user changed. Read through [actionFor], which fills in the defaults. */
    val gestures: Map<HomeGesture, GestureAction> = emptyMap(),
    /** Pages side by side, 1..MAX_PAGES. Page 0 is home and is never removed. */
    val pageCount: Int = 1,
    val layout: HomeLayout = HomeLayout(),
    /**
     * Null until this build first lays home out; then the dock is seeded once from favoriteApps.
     * The empty list is a real layout with an empty dock, not a missing one.
     */
    val tiles: List<HomeTile>? = null,
    /** What a [GestureAction.LaunchResult] gesture opens, as `ResultKey.serialized`. */
    val gestureTargets: Map<HomeGesture, String> = emptyMap(),
    /** The weather widget's switch, place and units. */
    val weather: WeatherSettings = WeatherSettings(),
) {
    fun actionFor(gesture: HomeGesture): GestureAction = gestures[gesture] ?: gesture.defaultAction

    companion object {
        const val MAX_PAGES = 8
    }
}

/** The faces the Home clock offers. */
@Serializable
enum class ClockFace {
    /** The time in the clock's own dot digits. */
    DotDigital,

    /** A ring of minute dots with hands drawn as rows of dots. */
    DotAnalog,

    /** A large plain time in the interface face. */
    Minimal,
}

/** The outlines a built-in widget's plate may take. */
@Serializable
enum class WidgetShape {
    /** The kind's own outline for its span. */
    Auto,
    RoundedSquare,
    Circle,
    Pill,
}

/** The faces built-in widgets show, cycled by a tap on the widget body. */
@Serializable
enum class WidgetFace {
    /** The kind's own first face, or the clock face setting for the clock. */
    Auto,
    MusicPlayer,
    MusicArtwork,
    ClockDotDigital,
    ClockDotAnalog,
    ClockMinimal,
    WeatherNow,
    WeatherHours,
    CalendarAgenda,
    CalendarDate,
}

/** The grid and icon sizing of the home pages. */
@Serializable
data class HomeLayout(
    val columns: Int = 4,
    val rows: Int = 5,
    /** Percent of [BASE_ICON_DP], in steps of [ICON_SCALE_STEP]. */
    val iconScalePercent: Int = 100,
    val showLabels: Boolean = false,
) {
    companion object {
        const val MIN_COLUMNS = 3
        const val MAX_COLUMNS = 6
        const val MIN_ROWS = 4
        const val MAX_ROWS = 7
        const val MIN_ICON_SCALE = 80
        const val MAX_ICON_SCALE = 120
        const val ICON_SCALE_STEP = 5
        const val BASE_ICON_DP = 48
    }
}

@Serializable
enum class TileKind { App, Folder }

/**
 * One icon on a page or in the dock. [kind], [page], [x] and [y] have no default, so a bad
 * or unknown one drops only this entry when the settings are salvaged. An app and a docked folder
 * take one cell; a folder on a page takes one, or [LARGE_FOLDER_SPAN] each way.
 */
@Serializable
data class HomeTile(
    val kind: TileKind,
    /** The page, or [DOCK_PAGE] for the dock. */
    val page: Int,
    val x: Int,
    val y: Int,
    /** App: the installed app's id ("<component>@<userSerial>"). */
    val appId: String? = null,
    /** Folder: the folder's apps and title. */
    val folder: HomeFolder? = null,
    val spanX: Int = 1,
    val spanY: Int = 1,
) {
    /** A folder big enough to show a 3x3 grid of its icons. */
    val isLargeFolder: Boolean get() = kind == TileKind.Folder && spanX == LARGE_FOLDER_SPAN && spanY == LARGE_FOLDER_SPAN

    companion object {
        const val DOCK_PAGE = -1
        const val LARGE_FOLDER_SPAN = 2
    }
}

@Serializable
data class HomeFolder(
    /** Stable, caller-supplied id; a folder tile's identity. */
    val id: String,
    /** Null or blank shows "Folder". */
    val title: String? = null,
    /** Ordered and distinct; persisted size is at least 2. */
    val appIds: List<String>,
)

/**
 * A widget the launcher draws itself rather than hosting from another app. Stored inside
 * [PlacedWidget.provider] as [PlacedWidget.BUILTIN_PROVIDER_PREFIX] plus [token], so the
 * placed-widget format is unchanged and a kind a newer build added still reads as built-in.
 */
enum class BuiltinWidgetKind(val token: String) {
    Weather("weather"),
    Music("music"),
    Calendar("calendar"),
    Favorites("favorites"),
    Notes("notes"),
    Clock("clock"),
}

/**
 * One widget on a home page: an app widget the system hosts, or a built-in one the launcher draws.
 * A built-in widget has a negative [appWidgetId] the launcher picks (see [nextBuiltinId]); the
 * system never hands out a negative id, so the two never clash and every item stays keyed by id.
 */
@Serializable
data class PlacedWidget(
    /** The id the system gave this widget. It is only valid while the system still holds it. */
    val appWidgetId: Int,
    /**
     * The widget's provider as a flattened component name. It outlives [appWidgetId], so a widget
     * can be set up again after a restore or after the launcher's data was cleared.
     */
    val provider: String,
    /** Kept for old builds, which stack widgets by height; synced to [spanY] on every resize. */
    val heightDp: Int = DEFAULT_HEIGHT_DP,
    val page: Int = 0,
    /** [UNPLACED]: a legacy widget, laid out on first read. */
    val x: Int = UNPLACED,
    val y: Int = UNPLACED,
    val spanX: Int = 1,
    val spanY: Int = 1,
    /** The outline a built-in widget draws its plate in; only shapes that fit its span are kept. */
    val shape: WidgetShape = WidgetShape.Auto,
    /** The face a built-in widget shows; [WidgetFace.Auto] follows the kind's default. */
    val face: WidgetFace = WidgetFace.Auto,
) {
    /** True for a widget the launcher draws, even of a kind this build does not know. The system holds no id for it. */
    val isBuiltin: Boolean get() = provider.startsWith(BUILTIN_PROVIDER_PREFIX)

    /** Which built-in widget this is; null for an app widget or a built-in kind from a newer build. */
    val builtinKind: BuiltinWidgetKind?
        get() = if (isBuiltin) BuiltinWidgetKind.entries.firstOrNull { kind -> provider == builtinProvider(kind) } else null

    companion object {
        const val DEFAULT_HEIGHT_DP = 160
        const val MIN_HEIGHT_DP = 56
        const val MAX_HEIGHT_DP = 640
        const val UNPLACED = -1

        /** Cannot be a flattened component name, which always holds a `/` after a package. */
        const val BUILTIN_PROVIDER_PREFIX = "nlauncher:builtin:"

        fun builtinProvider(kind: BuiltinWidgetKind): String = BUILTIN_PROVIDER_PREFIX + kind.token

        /** An id for a new built-in widget: below every negative id already in [widgets]. */
        fun nextBuiltinId(widgets: List<PlacedWidget>): Int =
            minOf(0, widgets.minOfOrNull { widget -> widget.appWidgetId } ?: 0) - 1
    }
}

/**
 * A gesture on a home page. [PullDown] keeps its key so its stored value survives, now read as
 * "Swipe down"; [SwipeUp] is the new search default.
 */
@Serializable
enum class HomeGesture(val defaultAction: GestureAction) {
    /** A swipe down anywhere on a home page. */
    PullDown(GestureAction.Notifications),
    /** A swipe up anywhere on a home page. */
    SwipeUp(GestureAction.OpenSearch),
    /** On empty space of a page. */
    DoubleTap(GestureAction.None),
    /** On empty space of a page. */
    LongPress(GestureAction.HomeMenu),
    /**
     * A swipe left on the last page, where the pager has nowhere to go. Not named `SwipeLeft`: an
     * old build stored gestures under that name, and those must stay dropped rather than revive.
     */
    EdgeSwipeLeft(GestureAction.None),
    /** A swipe right on the first page, where the pager has nowhere to go. Not `SwipeRight`, as above. */
    EdgeSwipeRight(GestureAction.None),
    /**
     * The Home button pressed while Home is already showing page 0 with nothing open. Opens Search
     * by default, as some launchers do: a second press then always does something useful.
     */
    HomeButton(GestureAction.OpenSearch),
    /** A swipe inward that starts at the screen's left edge. */
    SwipeFromLeftEdge(GestureAction.None),
    /** A swipe inward that starts at the screen's right edge. */
    SwipeFromRightEdge(GestureAction.None),
    /** Two fingers swiping down anywhere on a home page. */
    TwoFingerSwipeDown(GestureAction.None),
    /** Two fingers swiping up anywhere on a home page. */
    TwoFingerSwipeUp(GestureAction.None),
    /** Two fingers closing together anywhere on a home page. */
    PinchIn(GestureAction.None),
}

/** What a gesture does. [LockScreen], [PowerMenu] and [Recents] need access the user must grant. */
@Serializable
enum class GestureAction {
    None,
    Notifications,
    QuickSettings,
    LauncherSettings,

    /** Turns the screen off and locks the phone. Needs the launcher's accessibility service. */
    LockScreen,
    OpenSearch,
    HomeMenu,

    /** The power menu. Needs the launcher's accessibility service, like [LockScreen]. */
    PowerMenu,

    /** Recent apps. Needs the launcher's accessibility service, like [LockScreen]. */
    Recents,

    /** Opens the result stored for the gesture in [HomeSettings.gestureTargets]. */
    LaunchResult,

    /** Opens the widget panel. */
    WidgetPanel,

    /** Opens Search like [OpenSearch], but leaves the keyboard down until the field is tapped. */
    OpenSearchKeyboardHidden,

    /** Opens the tag manager over Search. */
    TagManager,

    /** Opens the widget picker for the page showing. */
    WidgetPicker,
}
