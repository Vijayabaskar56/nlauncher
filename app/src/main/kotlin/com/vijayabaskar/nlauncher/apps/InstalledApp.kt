package com.vijayabaskar.nlauncher.apps

import android.content.ComponentName
import android.os.UserHandle

/** One launchable activity. The same app installed in a work profile is a separate entry. */
data class InstalledApp(
    val component: ComponentName,
    val user: UserHandle,
    /** The user's serial number, which stays the same across reboots, unlike the handle. */
    val userSerial: Long,
    val label: String,
    /** The kind of profile [user] is; the id already tells two profiles apart, this says which is which. */
    val profile: ProfileKind = ProfileKind.Personal,
    /**
     * Paused by the user (Digital Wellbeing, focus mode) or by an admin: it stays listed but will
     * not open until unpaused, so its icon is drawn greyed.
     */
    val suspended: Boolean = false,
    /** Came with the phone, so it cannot be uninstalled. */
    val isSystemApp: Boolean = false,
    /** A system app with updates, which can be taken off again. */
    val isUpdatedSystemApp: Boolean = false,
) {
    /** Stable across restarts, so stored settings can refer to an app by it. */
    val id: String = "${component.flattenToShortString()}@$userSerial"
}
