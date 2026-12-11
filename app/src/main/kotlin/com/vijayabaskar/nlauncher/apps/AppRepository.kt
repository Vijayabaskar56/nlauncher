package com.vijayabaskar.nlauncher.apps

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.net.Uri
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
import kotlinx.coroutines.withContext

private const val PACKAGE_SCHEME = "package"

/** What the system says about how an app was installed, which decides whether it can be removed. */
data class AppSystemFlags(val isSystemApp: Boolean, val isUpdatedSystemApp: Boolean)

class AppRepository(context: Context) {
    private val context: Context = context.applicationContext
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

    /**
     * Opens the system's details page for [app]. False when the system refused, such as for an app
     * removed a moment ago; the launcher is the Home app, so it reports that instead of crashing.
     */
    fun openAppInfo(app: InstalledApp): Boolean = try {
        launcherApps.startAppDetailsActivity(app.component, app.user, null, null)
        true
    } catch (error: ActivityNotFoundException) {
        false
    } catch (error: SecurityException) {
        false
    }

    /**
     * Asks the system to uninstall [app] from the profile it is installed in; the system shows its
     * own confirmation. False when no installer answered or the system refused.
     */
    fun uninstall(app: InstalledApp): Boolean {
        val intent = Intent(Intent.ACTION_DELETE, Uri.fromParts(PACKAGE_SCHEME, app.component.packageName, null))
            .putExtra(Intent.EXTRA_USER, app.user)
            // Started from the application context, which has no task of its own to join.
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            true
        } catch (error: ActivityNotFoundException) {
            false
        } catch (error: SecurityException) {
            false
        }
    }

    /** [app]'s install flags; null when the app is gone or its profile is locked. */
    suspend fun systemFlags(app: InstalledApp): AppSystemFlags? = withContext(Dispatchers.IO) {
        try {
            val info = launcherApps.getApplicationInfo(app.component.packageName, 0, app.user)
            AppSystemFlags(
                isSystemApp = info.flags and ApplicationInfo.FLAG_SYSTEM != 0,
                isUpdatedSystemApp = info.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP != 0,
            )
        } catch (error: PackageManager.NameNotFoundException) {
            null
        } catch (error: SecurityException) {
            null
        }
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
