package com.vijayabaskar.nlauncher.system

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import java.lang.ref.WeakReference

/**
 * Locks the screen for a gesture. Android lets an app turn the screen off and keep fingerprint
 * unlock only through an accessibility service, so this one exists for that single action: its
 * config asks for no events and no window content, and it ignores whatever it is handed.
 */
class LockScreenService : AccessibilityService() {
    override fun onServiceConnected() {
        connected = WeakReference(this)
    }

    override fun onUnbind(intent: Intent?): Boolean {
        forget()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        forget()
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    private fun forget() {
        if (connected.get() === this) connected = WeakReference(null)
    }

    companion object {
        /** The service the system has bound, which is the only one that can act. */
        @Volatile
        private var connected = WeakReference<LockScreenService>(null)

        /** Locks the screen. False when the user has not turned the service on, or below Android 9. */
        fun lock(): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
            return connected.get()?.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN) ?: false
        }
    }
}

/** Whether the user turned the lock screen service on in the phone's accessibility settings. */
internal fun hasLockScreenAccess(context: Context): Boolean {
    val manager = context.getSystemService(AccessibilityManager::class.java) ?: return false
    return manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK).any { service ->
        val enabled = service.resolveInfo.serviceInfo
        enabled.packageName == context.packageName && enabled.name == LockScreenService::class.java.name
    }
}

/** Opens the phone's accessibility settings, where the user turns the lock screen service on. */
internal fun openLockScreenAccessSettings(context: Context) {
    try {
        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    } catch (_: ActivityNotFoundException) {
        // A phone without the page has no way to grant this; the row stays as it is.
    }
}
