package com.vijayabaskar.nlauncher.notifications

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat

/** Whether the user let the launcher read notifications, which badges and the media card need. */
internal fun hasNotificationAccess(context: Context): Boolean =
    context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)

/**
 * Opens the system page where the user grants notification access: the launcher's own page
 * where the system has one, the list of all listeners otherwise.
 */
internal fun openNotificationAccessSettings(context: Context) {
    val listener = ComponentName(context, LauncherNotificationListener::class.java)
    val listPage = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
    val page = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
            .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, listener.flattenToString())
    } else {
        listPage
    }
    try {
        context.startActivity(page)
    } catch (_: ActivityNotFoundException) {
        // Some builds drop the detail page.
        context.startActivity(listPage)
    }
}
