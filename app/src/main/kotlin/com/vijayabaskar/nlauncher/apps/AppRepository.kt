package com.vijayabaskar.nlauncher.apps

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.os.UserManager
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.vijayabaskar.nlauncher.system.attemptSystemCall
import com.vijayabaskar.nlauncher.system.systemCallOr

private const val PACKAGE_SCHEME = "package"
private const val TAG = "AppRepository"

/** What the system says about how an app was installed, which decides whether it can be removed. */
data class AppSystemFlags(val isSystemApp: Boolean, val isUpdatedSystemApp: Boolean)

class AppRepository(context: Context) {
    private val context: Context = context.applicationContext
    private val launcherApps: LauncherApps = context.getSystemService(LauncherApps::class.java)
    private val userManager: UserManager = context.getSystemService(UserManager::class.java)
    private val ownPackageName: String = context.packageName

    @Volatile
    private var lastGoodApps: List<InstalledApp> = emptyList()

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

            // Pausing an app (Digital Wellbeing, an admin) changes nothing else the list would see.
            override fun onPackagesSuspended(packageNames: Array<String>, user: UserHandle) {
                trySend(Unit)
            }

            override fun onPackagesUnsuspended(packageNames: Array<String>, user: UserHandle) {
                trySend(Unit)
            }
        }
        val registered = attemptSystemCall(onFailure = { error -> Log.w(TAG, "Cannot listen for app changes", error) }) {
            launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
        }
        send(Unit)
        // A private space's apps can be read only once it is unlocked, which no LauncherApps callback reports.
        val profileWatch = launch { profileChanges(context).drop(1).collect { trySend(Unit) } }
        awaitClose {
            profileWatch.cancel()
            if (registered) {
                attemptSystemCall(onFailure = { error -> Log.w(TAG, "Cannot stop listening for app changes", error) }) {
                    launcherApps.unregisterCallback(callback)
                }
            }
        }
    }
        .conflate()
        .map { loadInstalledApps() }
        .catch { error ->
            Log.w(TAG, "Installed apps flow failed; keeping the last list", error)
            emit(lastGoodApps)
        }
        .flowOn(Dispatchers.Default)

    /**
     * Starts [app]'s main activity. False when the system refused: the app was uninstalled or
     * disabled a moment ago, its profile is locked or paused, or this launcher no longer holds
     * the Home role. A launcher reports that instead of crashing. With an [origin] the app opens out
     * of the icon that was tapped.
     */
    fun launch(app: InstalledApp, origin: LaunchOrigin? = null): Boolean = attemptSystemCall(onFailure = { error ->
        Log.w(TAG, "Cannot launch ${app.component.flattenToShortString()}", error)
    }) {
        launcherApps.startMainActivity(app.component, app.user, origin?.bounds, origin?.options)
    }

    /**
     * Opens the system's details page for [app]. False when the system refused, such as for an app
     * removed a moment ago; the launcher is the Home app, so it reports that instead of crashing.
     */
    fun openAppInfo(app: InstalledApp): Boolean = attemptSystemCall(onFailure = { error ->
        Log.w(TAG, "Cannot open app info for ${app.component.flattenToShortString()}", error)
    }) {
        launcherApps.startAppDetailsActivity(app.component, app.user, null, null)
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
        return attemptSystemCall(onFailure = { error ->
            Log.w(TAG, "Cannot start uninstall for ${app.component.flattenToShortString()}", error)
        }) {
            context.startActivity(intent)
        }
    }

    /** [app]'s install flags; null when the app is gone or its profile is locked. */
    suspend fun systemFlags(app: InstalledApp): AppSystemFlags? = withContext(Dispatchers.IO) {
        systemCallOr<AppSystemFlags?>(fallback = null, onFailure = { error -> Log.w(TAG, "Cannot read app flags", error) }) {
            val info = launcherApps.getApplicationInfo(app.component.packageName, 0, app.user)
            AppSystemFlags(
                isSystemApp = info.flags and ApplicationInfo.FLAG_SYSTEM != 0,
                isUpdatedSystemApp = info.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP != 0,
            )
        }
    }

    private fun loadInstalledApps(): List<InstalledApp> {
        val loaded = systemCallOr<List<InstalledApp>?>(fallback = null, onFailure = { error ->
            Log.w(TAG, "Cannot read installed apps", error)
        }) {
            val profiles = systemCallOr(fallback = emptyList(), onFailure = { error ->
                Log.w(TAG, "Cannot read the profiles list", error)
            }) { launcherApps.profiles }
            profiles.flatMap { user ->
                systemCallOr(fallback = emptyList(), onFailure = { error ->
                    Log.w(TAG, "Cannot read apps of a profile", error)
                }) {
                    val userSerial = userManager.getSerialNumberForUser(user)
                    val profile = profileKindOf(launcherApps, user)
                    launcherApps.getActivityList(null, user).map { activity ->
                        val flags = activity.applicationInfo.flags
                        InstalledApp(
                            component = activity.componentName,
                            user = user,
                            userSerial = userSerial,
                            label = activity.label.toString(),
                            profile = profile,
                            suspended = flags and ApplicationInfo.FLAG_SUSPENDED != 0,
                            isSystemApp = flags and ApplicationInfo.FLAG_SYSTEM != 0,
                            isUpdatedSystemApp = flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP != 0,
                        )
                    }
                }
            }
                .filter { app -> app.component.packageName != ownPackageName }
                .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { app -> app.label })
        }
        if (loaded != null) lastGoodApps = loaded
        return loaded ?: lastGoodApps
    }
}
