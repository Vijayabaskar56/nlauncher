package com.vijayabaskar.nlauncher.system

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import com.vijayabaskar.nlauncher.R

private const val STATUS_BAR_SERVICE = "statusbar"

/**
 * What the launcher does outside its own screen: copy an answer, hand a web address to the browser,
 * or pull down the phone's notifications or lock the screen for a gesture.
 */
class SystemActions(context: Context) {
    private val appContext = context.applicationContext

    /** Puts [text] on the clipboard. Call it on the main thread. */
    fun copy(text: String) {
        val clipboard = appContext.getSystemService(ClipboardManager::class.java) ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText(text, text))
        // Android 13 and later show what was copied themselves; a toast as well would say it twice.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Toast.makeText(appContext, appContext.getString(R.string.command_copied, text), Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Pulls down the notification shade. When the phone will not let this app do it, says so with
     * a toast, so the gesture does not silently do nothing. Call it on the main thread.
     */
    fun expandNotifications() {
        if (!callStatusBar("expandNotificationsPanel")) showShadeUnavailable()
    }

    /**
     * Pulls down quick settings, or the notification shade where only that is allowed: quick
     * settings are one more pull away from there. Call it on the main thread.
     */
    fun expandQuickSettings() {
        if (!callStatusBar("expandSettingsPanel")) expandNotifications()
    }

    private fun showShadeUnavailable() {
        Toast.makeText(appContext, R.string.gesture_shade_unavailable, Toast.LENGTH_SHORT).show()
    }

    fun openWallpaper(): Boolean {
        val intent = Intent(Intent.ACTION_SET_WALLPAPER).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            appContext.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    /** Locks the screen. False until the user turns on the launcher's lock screen service. */
    fun lockScreen(): Boolean = LockScreenService.lock()

    /**
     * Calls one of StatusBarManager's no-argument panel methods. Android has no public API to open
     * the shade: these are hidden, but marked as allowed unsupported use with no target SDK limit,
     * so reflection reaches them. The system checks the normal EXPAND_STATUS_BAR permission, which
     * the manifest asks for. A phone that removed or locked the method gives false, not a crash.
     */
    @SuppressLint("WrongConstant") // "statusbar" is a real service name, just not a public constant.
    private fun callStatusBar(methodName: String): Boolean {
        val statusBar = appContext.getSystemService(STATUS_BAR_SERVICE) ?: return false
        return try {
            statusBar.javaClass.getMethod(methodName).invoke(statusBar)
            true
        } catch (_: ReflectiveOperationException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    /**
     * Opens [url] in whichever app handles it, usually the browser. False when no app does; the
     * user is told with a toast. Call it on the main thread.
     */
    fun openLink(url: String): Boolean {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            .addCategory(Intent.CATEGORY_BROWSABLE)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val opened = try {
            appContext.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
        if (!opened) {
            Toast.makeText(appContext, R.string.command_link_unavailable, Toast.LENGTH_SHORT).show()
        }
        return opened
    }
}
