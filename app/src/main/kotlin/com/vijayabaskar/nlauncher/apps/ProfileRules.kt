package com.vijayabaskar.nlauncher.apps

import com.vijayabaskar.nlauncher.settings.LauncherSettings

/** Which kind of Android profile an app lives in. [token] is stored, so it never changes once shipped. */
enum class ProfileKind(val token: String) {
    Personal("personal"),
    Work("work"),

    /** Android 15's private space. */
    Private("private"),
}

/** One profile the launcher can see, as plain data. The user handle stays in [ProfileRepository]. */
data class LauncherProfile(
    /** The user's serial number; app and shortcut ids end in it. */
    val serial: Long,
    val kind: ProfileKind,
    /** A paused work profile or a locked private space: quiet mode on, or the user not unlocked yet. */
    val isLocked: Boolean,
    /** A private space the user set to hide its entry point while locked (Android 16+). */
    val hidesWhileLocked: Boolean = false,
)

/**
 * Which apps the launcher shows, given the profiles' states. Identity is not decided here: app ids
 * (`<component>@<serial>`) and shortcut ids (`shortcut:<package>/<id>@<serial>`) already carry
 * the profile, so the same package in two profiles never shares a tag, favourite or tile.
 */
object ProfileRules {
    /**
     * False only for a private space app while the space is locked, or while the launcher does not
     * yet know it is unlocked. Hiding is never pruning: the app's tags, favourites, history and
     * Home tile stay stored and come back when the space unlocks.
     */
    fun isShown(kind: ProfileKind, serial: Long, profiles: List<LauncherProfile>?): Boolean {
        if (kind != ProfileKind.Private) return true
        val profile = profiles?.firstOrNull { candidate -> candidate.serial == serial } ?: return false
        return !profile.isLocked
    }

    /** Whether Search lists this kind's apps and shortcuts. Personal apps are always searchable. */
    fun isSearchable(kind: ProfileKind, hiddenFromSearch: Set<String>): Boolean =
        kind == ProfileKind.Personal || kind.token !in hiddenFromSearch

    /** The Profiles page's rows: personal, then work, then private; a hidden, locked space has none. */
    fun settingsRows(profiles: List<LauncherProfile>): List<LauncherProfile> =
        profiles
            .filterNot { profile -> profile.kind == ProfileKind.Private && profile.isLocked && profile.hidesWhileLocked }
            .sortedWith(compareBy<LauncherProfile> { profile -> profile.kind.ordinal }.thenBy { profile -> profile.serial })
}

/** Stored as the kinds turned off, so a kind added later shows in search for users who never touched it. */
fun LauncherSettings.withProfileInSearch(kind: ProfileKind, shown: Boolean): LauncherSettings =
    copy(profilesHiddenFromSearch = if (shown) profilesHiddenFromSearch - kind.token else profilesHiddenFromSearch + kind.token)

private const val SHORTCUT_ID_PREFIX = "shortcut:"
private const val PACKAGE_SEPARATOR = '/'
private const val SERIAL_SEPARATOR = '@'

/** One shortcut, by what the system needs to open it again. */
data class ShortcutRef(val packageName: String, val shortcutId: String, val userSerial: Long)

/**
 * The id a shortcut goes by everywhere: in search, in usage history, and as a pinned Home tile's
 * `appId`. A tile with this id is a `TileKind.App` tile, so every grid rule treats it as one cell.
 */
fun shortcutTileId(packageName: String, shortcutId: String, userSerial: Long): String =
    "$SHORTCUT_ID_PREFIX$packageName$PACKAGE_SEPARATOR$shortcutId$SERIAL_SEPARATOR$userSerial"

/** The shortcut a Home tile's id names, or null for an app id or anything malformed. */
fun parseShortcutTileId(id: String): ShortcutRef? {
    if (!id.startsWith(SHORTCUT_ID_PREFIX)) return null
    val body = id.removePrefix(SHORTCUT_ID_PREFIX)
    // A package name holds no '/' or '@'; a shortcut id may hold either, so split on the outer ones.
    val packageEnd = body.indexOf(PACKAGE_SEPARATOR)
    val serialStart = body.lastIndexOf(SERIAL_SEPARATOR)
    if (packageEnd <= 0 || serialStart <= packageEnd + 1) return null
    val serial = body.substring(serialStart + 1).toLongOrNull() ?: return null
    return ShortcutRef(
        packageName = body.substring(0, packageEnd),
        shortcutId = body.substring(packageEnd + 1, serialStart),
        userSerial = serial,
    )
}
