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
    const val API_VERSION = 2

    /** The action of the [INlPlugin] service each ecosystem app exposes. */
    const val ACTION_PLUGIN = "com.vijayabaskar.nlauncher.action.PLUGIN"

    /**
     * Opens one [PluginItem], named by [EXTRA_ITEM_ID]. An activity that takes this or [ACTION_NEW_NOTE]
     * requires the ecosystem permission. The launcher starts it itself: it is on screen, so Android
     * allows the start, which it would not from the sibling's own bound service.
     */
    const val ACTION_OPEN_ITEM = "com.vijayabaskar.nlauncher.action.OPEN_ITEM"

    /** Starts a new note holding [Intent.EXTRA_TEXT]. */
    const val ACTION_NEW_NOTE = "com.vijayabaskar.nlauncher.action.NEW_NOTE"

    const val EXTRA_ITEM_ID = "com.vijayabaskar.nlauncher.extra.ITEM_ID"

    private const val META_PERMISSION = "com.vijayabaskar.nlauncher.ecosystem.PERMISSION"

    /** Opens the item [id] in the sibling app [packageName]. */
    fun openItemIntent(packageName: String, id: String): Intent =
        Intent(ACTION_OPEN_ITEM).setPackage(packageName).putExtra(EXTRA_ITEM_ID, id)

    /** Starts a note holding [text] in the sibling app [packageName]; see [noteTaker]. */
    fun newNoteIntent(packageName: String, text: String): Intent =
        Intent(ACTION_NEW_NOTE).setPackage(packageName).putExtra(Intent.EXTRA_TEXT, text)

    /** The package among [plugins] that takes [ACTION_NEW_NOTE], or null when none does. */
    fun noteTaker(context: Context, plugins: List<ComponentName>): String? =
        plugins.map(ComponentName::getPackageName).firstOrNull { packageName ->
            newNoteIntent(packageName, text = "").resolveActivity(context.packageManager) != null
        }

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
     * is guarded by this build's signature permission and its app is signed with this app's key. The
     * permission alone proves nothing about the app: any app can put our permission's name on its
     * own service, and would then be sent what the user types.
     */
    fun installedPlugins(context: Context): List<ComponentName> {
        val requiredPermission = permission(context)
        val packageManager = context.packageManager
        return queryPluginServices(packageManager)
            .map { it.serviceInfo }
            .filter { it.permission == requiredPermission }
            .filter { packageManager.checkSignatures(context.packageName, it.packageName) == PackageManager.SIGNATURE_MATCH }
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
