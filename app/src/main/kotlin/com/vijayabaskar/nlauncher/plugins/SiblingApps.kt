package com.vijayabaskar.nlauncher.plugins

import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherApps
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import com.vijayabaskar.nlauncher.sdk.Ecosystem
import com.vijayabaskar.nlauncher.system.attemptSystemCall
import com.vijayabaskar.nlauncher.system.systemCallOr
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** The NLauncher apps on this phone: their plugin services, and the one that takes notes. */
data class InstalledSiblings(val plugins: List<ComponentName> = emptyList(), val noteTaker: String? = null) {
    /** While false, nothing about notes shows in Search or Settings. */
    val hasNotes: Boolean get() = noteTaker != null
}

/**
 * Which sibling apps are installed, kept up to date as apps come and go. One per process, so Search
 * and Settings agree. Without plugins until the first look, which happens off the main thread.
 */
class SiblingApps private constructor(context: Context) {
    private val appContext = context.applicationContext
    private val changes = Channel<Unit>(Channel.CONFLATED)

    /** Notes are part of the launcher, so it takes them itself, whatever else is installed. */
    private val withoutPlugins = InstalledSiblings(noteTaker = appContext.packageName)
    private val state = MutableStateFlow(withoutPlugins)

    val installed: StateFlow<InstalledSiblings> = state.asStateFlow()

    init {
        // Never unregistered: this lives as long as the process.
        attemptSystemCall {
            appContext.getSystemService(LauncherApps::class.java).registerCallback(PackageCallback(), Handler(Looper.getMainLooper()))
        }
        changes.trySend(Unit)
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            for (change in changes) state.value = systemCallOr(withoutPlugins) { withoutPlugins.copy(plugins = Ecosystem.installedPlugins(appContext)) }
        }
    }

    private inner class PackageCallback : LauncherApps.Callback() {
        override fun onPackageAdded(packageName: String, user: UserHandle) = look()
        override fun onPackageRemoved(packageName: String, user: UserHandle) = look()
        override fun onPackageChanged(packageName: String, user: UserHandle) = look()
        override fun onPackagesAvailable(packageNames: Array<String>, user: UserHandle, replacing: Boolean) = look()
        override fun onPackagesUnavailable(packageNames: Array<String>, user: UserHandle, replacing: Boolean) = look()

        private fun look() {
            changes.trySend(Unit)
        }
    }

    companion object {
        @Volatile
        private var instance: SiblingApps? = null

        fun getInstance(context: Context): SiblingApps =
            instance ?: synchronized(this) { instance ?: SiblingApps(context).also { instance = it } }
    }
}
