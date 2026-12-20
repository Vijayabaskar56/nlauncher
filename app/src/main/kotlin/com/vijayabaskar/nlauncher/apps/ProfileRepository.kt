package com.vijayabaskar.nlauncher.apps

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.LauncherApps
import android.content.pm.LauncherUserInfo
import android.os.Build
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.vijayabaskar.nlauncher.system.attemptSystemCall
import com.vijayabaskar.nlauncher.system.systemCallOr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

private const val TAG = "ProfileRepository"

/**
 * The profiles `LauncherApps` shows this launcher, with whether each is locked or paused. On
 * Android 15 and later the private space is listed only while NLauncher holds the Home role and
 * `ACCESS_HIDDEN_PROFILES`; without both it is simply absent.
 */
class ProfileRepository(context: Context) {
    private val appContext = context.applicationContext
    private val launcherApps: LauncherApps = appContext.getSystemService(LauncherApps::class.java)
    private val userManager: UserManager = appContext.getSystemService(UserManager::class.java)

    /** Every profile, read again whenever one is added, removed, locked, unlocked, paused or resumed. */
    val profiles: Flow<List<LauncherProfile>> = profileChanges(appContext)
        .conflate()
        .map { readProfiles() }
        .distinctUntilChanged()
        .flowOn(Dispatchers.IO)

    /**
     * Pauses or resumes a work profile, or locks or unlocks a private space. Unlocking may show the
     * system's credential prompt. False when the system refused, as it does on Android 8 (no API)
     * or when NLauncher is not the Home app.
     */
    fun setLocked(profile: LauncherProfile, locked: Boolean): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        val user = systemCallOr<UserHandle?>(fallback = null) { userManager.getUserForSerialNumber(profile.serial) } ?: return false
        return systemCallOr(fallback = false, onFailure = { error -> Log.w(TAG, "Cannot change a profile's quiet mode", error) }) {
            userManager.requestQuietModeEnabled(locked, user)
        }
    }

    private fun readProfiles(): List<LauncherProfile> {
        val users = systemCallOr(fallback = emptyList(), onFailure = { error -> Log.w(TAG, "Cannot read the profiles list", error) }) {
            launcherApps.profiles
        }
        return users.mapNotNull { user ->
            systemCallOr<LauncherProfile?>(fallback = null, onFailure = { error -> Log.w(TAG, "Cannot read a profile", error) }) {
                val kind = profileKindOf(launcherApps, user)
                val isLocked = user != Process.myUserHandle() &&
                    (userManager.isQuietModeEnabled(user) || !userManager.isUserUnlocked(user))
                LauncherProfile(
                    serial = userManager.getSerialNumberForUser(user),
                    kind = kind,
                    isLocked = isLocked,
                    hidesWhileLocked = kind == ProfileKind.Private && hidesEntryWhileLocked(user),
                )
            }
        }
    }

    private fun hidesEntryWhileLocked(user: UserHandle): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.BAKLAVA) return false
        return launcherApps.getLauncherUserInfo(user)?.userConfig?.getBoolean(LauncherUserInfo.PRIVATE_SPACE_ENTRYPOINT_HIDDEN, false) == true
    }
}

/**
 * Which kind [user] is. Before Android 15 the only other profile a launcher sees is a work profile.
 * A profile type this build does not know, such as a clone profile, counts as personal.
 */
internal fun profileKindOf(launcherApps: LauncherApps, user: UserHandle): ProfileKind {
    if (user == Process.myUserHandle()) return ProfileKind.Personal
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return ProfileKind.Work
    return when (launcherApps.getLauncherUserInfo(user)?.userType) {
        UserManager.USER_TYPE_PROFILE_PRIVATE -> ProfileKind.Private
        UserManager.USER_TYPE_PROFILE_MANAGED -> ProfileKind.Work
        else -> ProfileKind.Personal
    }
}

/** Every broadcast that says a profile came, went, locked, unlocked, paused or resumed. */
private fun profileChangeFilter(): IntentFilter = IntentFilter().apply {
    addAction(Intent.ACTION_MANAGED_PROFILE_ADDED)
    addAction(Intent.ACTION_MANAGED_PROFILE_REMOVED)
    addAction(Intent.ACTION_MANAGED_PROFILE_AVAILABLE)
    addAction(Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE)
    addAction(Intent.ACTION_MANAGED_PROFILE_UNLOCKED)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        addAction(Intent.ACTION_PROFILE_ACCESSIBLE)
        addAction(Intent.ACTION_PROFILE_INACCESSIBLE)
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        addAction(Intent.ACTION_PROFILE_ADDED)
        addAction(Intent.ACTION_PROFILE_REMOVED)
    }
    // The private space reports locking and unlocking only through these.
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
        addAction(Intent.ACTION_PROFILE_AVAILABLE)
        addAction(Intent.ACTION_PROFILE_UNAVAILABLE)
    }
}

/**
 * Emits once at once, then on every profile change. The app list listens too: a private space's
 * apps can be read only once it is unlocked, and `LauncherApps.Callback` does not say when.
 */
internal fun profileChanges(context: Context): Flow<Unit> = callbackFlow {
    val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            trySend(Unit)
        }
    }
    val registered = attemptSystemCall(onFailure = { error -> Log.w(TAG, "Cannot listen for profile changes", error) }) {
        // These are protected system broadcasts; not exported keeps any other app from sending them.
        ContextCompat.registerReceiver(context, receiver, profileChangeFilter(), ContextCompat.RECEIVER_NOT_EXPORTED)
    }
    send(Unit)
    awaitClose {
        if (registered) {
            attemptSystemCall(onFailure = { error -> Log.w(TAG, "Cannot stop listening for profile changes", error) }) {
                context.unregisterReceiver(receiver)
            }
        }
    }
}
