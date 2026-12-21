package com.vijayabaskar.nlauncher.sdk

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build

/** The contract every NLauncher ecosystem app shares: names, discovery and the trust check. */
object Ecosystem {
    /** Raised whenever a change to [INlPlugin] or the contract here would matter to a sibling app. */
    const val API_VERSION = 1

    /** The action of the [INlPlugin] service each ecosystem app exposes. */
    const val ACTION_PLUGIN = "com.vijayabaskar.nlauncher.action.PLUGIN"

    private const val META_PERMISSION = "com.vijayabaskar.nlauncher.ecosystem.PERMISSION"

    /**
     * The signature permission of this build. It differs between debug and release keys, so it is
     * read from the merged manifest rather than hard-coded.
     */
    fun permission(context: Context): String {
        val appInfo = context.packageManager.getApplicationInfo(context.packageName, PackageManager.GET_META_DATA)
        return checkNotNull(appInfo.metaData?.getString(META_PERMISSION)) {
            "$META_PERMISSION is missing from the manifest; does this app depend on :sdk?"
        }
    }

    /**
     * Installed ecosystem plugin services, including this app's own. A service counts only when it
     * is guarded by this build's signature permission, so an app signed with another key that copies
     * the action is never trusted.
     */
    fun installedPlugins(context: Context): List<ComponentName> {
        val requiredPermission = permission(context)
        return queryPluginServices(context.packageManager)
            .map { it.serviceInfo }
            .filter { it.permission == requiredPermission }
            .map { ComponentName(it.packageName, it.name) }
    }

    private fun queryPluginServices(packageManager: PackageManager): List<ResolveInfo> {
        val intent = Intent(ACTION_PLUGIN)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return packageManager.queryIntentServices(intent, PackageManager.ResolveInfoFlags.of(0))
        }
        @Suppress("DEPRECATION")
        return packageManager.queryIntentServices(intent, 0)
    }
}
