package com.vijayabaskar.nlauncher

import android.app.Application
import android.content.pm.ApplicationInfo
import android.os.StrictMode
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.contentcapture.ContentCaptureManager

/**
 * Process-wide start-up. It turns off Compose's content capture, and in debuggable builds it turns
 * on StrictMode with log-only penalties, so disk, package-manager and network work that slips onto
 * the main thread shows up in logcat without changing behaviour. Release and the staging build pay
 * nothing for StrictMode.
 */
class LauncherApplication : Application() {
    @OptIn(ExperimentalComposeUiApi::class)
    override fun onCreate() {
        super.onCreate()
        // Content capture copies the semantics tree to the system on every changed frame, about 2 ms
        // each, a quarter of a 120 Hz frame while typing. It only feeds system features such as
        // copying text from the recents card. Accessibility, autofill and screenshot-based tools such as
        // Circle to Search use other paths. The owner chose speed on 2026-12-22.
        ContentCaptureManager.isEnabled = false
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
