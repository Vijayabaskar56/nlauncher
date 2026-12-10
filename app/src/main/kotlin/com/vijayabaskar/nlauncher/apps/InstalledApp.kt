package com.vijayabaskar.nlauncher.apps

import android.content.ComponentName
import android.os.UserHandle

/** One launchable activity. The same app installed in a work profile is a separate entry. */
data class InstalledApp(
    val component: ComponentName,
    val user: UserHandle,
    val label: String,
) {
    val id: String = "${component.flattenToShortString()}@${user.hashCode()}"
}
