package com.vijayabaskar.nlauncher.apps

import android.content.Context
import android.content.pm.LauncherApps
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.os.UserManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

class AppRepository(context: Context) {
    private val launcherApps: LauncherApps = context.getSystemService(LauncherApps::class.java)
    private val userManager: UserManager = context.getSystemService(UserManager::class.java)
    private val ownPackageName: String = context.packageName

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

    private fun loadInstalledApps(): List<InstalledApp> {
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
