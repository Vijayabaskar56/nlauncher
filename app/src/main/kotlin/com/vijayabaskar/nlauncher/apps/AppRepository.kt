package com.vijayabaskar.nlauncher.apps

import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.os.UserManager
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private const val ICON_CACHE_ENTRIES = 256

class AppRepository(context: Context) {
    private val launcherApps: LauncherApps = context.getSystemService(LauncherApps::class.java)
    private val userManager: UserManager = context.getSystemService(UserManager::class.java)
    private val ownPackageName: String = context.packageName
    private val iconCache = LruCache<String, ImageBitmap>(ICON_CACHE_ENTRIES)

    /** Every launchable app, sorted by label. Emits again when an app is installed, removed or updated. */
    val installedApps: Flow<List<InstalledApp>> = callbackFlow {
        val callback = object : LauncherApps.Callback() {
            override fun onPackageAdded(packageName: String, user: UserHandle) {
                trySend(Unit)
            }

            override fun onPackageRemoved(packageName: String, user: UserHandle) {
                trySend(Unit)
            }

            override fun onPackageChanged(packageName: String, user: UserHandle) {
                trySend(Unit)
            }

            override fun onPackagesAvailable(packageNames: Array<String>, user: UserHandle, replacing: Boolean) {
                trySend(Unit)
            }

            override fun onPackagesUnavailable(packageNames: Array<String>, user: UserHandle, replacing: Boolean) {
                trySend(Unit)
            }
        }
        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
        send(Unit)
        awaitClose { launcherApps.unregisterCallback(callback) }
    }
        .conflate()
        .map { loadInstalledApps() }
        .flowOn(Dispatchers.Default)

    fun launch(app: InstalledApp) {
        launcherApps.startMainActivity(app.component, app.user, null, null)
    }

    suspend fun loadIcon(app: InstalledApp, sizePx: Int): ImageBitmap? {
        iconCache.get(app.id)?.let { return it }
        return withContext(Dispatchers.Default) {
            val intent = Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(app.component)
            val activity = launcherApps.resolveActivity(intent, app.user) ?: return@withContext null
            val icon = activity.getBadgedIcon(0).toBitmap(sizePx, sizePx).asImageBitmap()
            iconCache.put(app.id, icon)
            icon
        }
    }

    private fun loadInstalledApps(): List<InstalledApp> {
        // An updated app can ship a new icon, so cached icons are only valid for one app list.
        iconCache.evictAll()
        return launcherApps.profiles
            .flatMap { user ->
                val userSerial = userManager.getSerialNumberForUser(user)
                launcherApps.getActivityList(null, user).map { activity ->
                    InstalledApp(
                        component = activity.componentName,
                        user = user,
                        userSerial = userSerial,
                        label = activity.label.toString(),
                    )
                }
            }
            .filter { app -> app.component.packageName != ownPackageName }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { app -> app.label })
    }
}
