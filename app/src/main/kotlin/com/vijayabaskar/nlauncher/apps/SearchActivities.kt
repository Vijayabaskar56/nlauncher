package com.vijayabaskar.nlauncher.apps

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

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
