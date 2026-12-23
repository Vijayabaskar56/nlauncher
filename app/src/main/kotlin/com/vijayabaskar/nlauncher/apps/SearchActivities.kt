package com.vijayabaskar.nlauncher.apps

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri

/**
 * The packages with an activity that takes [Intent.ACTION_SEARCH] the way `startActivity` sends it:
 * with the default category, exported, enabled, and not behind a permission this app lacks. Reads
 * the package manager, so call it off the main thread.
 */
fun searchActivityPackages(context: Context): Set<String> {
    val search = Intent(Intent.ACTION_SEARCH).addCategory(Intent.CATEGORY_DEFAULT)
    return context.packageManager.queryIntentActivities(search, PackageManager.MATCH_DEFAULT_ONLY)
        .mapNotNull { resolved -> resolved.activityInfo }
        .filter { activity -> activity.exported && activity.enabled }
        .filter { activity -> activity.permission == null || context.checkSelfPermission(activity.permission) == PackageManager.PERMISSION_GRANTED }
        .mapTo(HashSet()) { activity -> activity.packageName }
}

const val PLAY_STORE_PACKAGE = "com.android.vending"

/** Which places besides the web can search for what the phone does not have. */
data class SearchPlaces(val hasMaps: Boolean, val hasPlayStore: Boolean)

/** The [SearchPlaces] on this phone. Reads the package manager, so call it off the main thread. */
fun searchPlacesOn(context: Context): SearchPlaces {
    val map = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=a"))
    return SearchPlaces(
        hasMaps = context.packageManager.resolveActivity(map, PackageManager.MATCH_DEFAULT_ONLY) != null,
        hasPlayStore = PLAY_STORE_PACKAGE in searchActivityPackages(context),
    )
}
