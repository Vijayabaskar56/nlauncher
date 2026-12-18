package com.vijayabaskar.nlauncher

import android.app.Application
import android.content.pm.ApplicationInfo
import android.os.StrictMode

/**
 * Process-wide start-up. In debuggable builds it turns on StrictMode with log-only penalties, so
 * disk, package-manager and network work that slips onto the main thread shows up in logcat
 * without changing behaviour. Release and the staging build pay nothing for it.
 */
class LauncherApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE == 0) return
        StrictMode.setThreadPolicy(
            StrictMode.ThreadPolicy.Builder()
                .detectDiskReads()
                .detectDiskWrites()
                .detectNetwork()
                .detectCustomSlowCalls()
                .penaltyLog()
                .build(),
        )
        StrictMode.setVmPolicy(
            StrictMode.VmPolicy.Builder()
                .detectLeakedClosableObjects()
                .detectCleartextNetwork()
                .penaltyLog()
                .build(),
        )
    }
}
