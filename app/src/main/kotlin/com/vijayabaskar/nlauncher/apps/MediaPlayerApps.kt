package com.vijayabaskar.nlauncher.apps

import android.content.Context
import android.content.Intent

/** The services a player offers to cars, watches and the system, for the platform and Media3. */
private val PlayerServices = listOf(
    "android.media.browse.MediaBrowserService",
    "androidx.media3.session.MediaLibraryService",
    "androidx.media3.session.MediaSessionService",
)

/**
 * The packages that say they play media: a player's service, or an activity under the music
 * category. Reads the package manager, so call it off the main thread.
 */
fun mediaPlayerPackages(context: Context): Set<String> {
    val packages = context.packageManager
    val services = PlayerServices.flatMap { action -> packages.queryIntentServices(Intent(action), 0) }
        .mapNotNull { resolved -> resolved.serviceInfo?.packageName }
    val music = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MUSIC)
    val activities = packages.queryIntentActivities(music, 0).mapNotNull { resolved -> resolved.activityInfo?.packageName }
    return (services + activities).toSet()
}
