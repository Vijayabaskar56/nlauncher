package com.vijayabaskar.nlauncher.system

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import com.vijayabaskar.nlauncher.R

/**
 * What the launcher does outside its own screen: copy an answer, hand a web address to the browser,
 * or pull down the phone's notifications for a gesture.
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

    /** Pulls down the notification shade. False when the phone will not let this app do it. */
    fun expandNotifications(): Boolean = false

    /** Pulls down quick settings. False when the phone will not let this app do it. */
    fun expandQuickSettings(): Boolean = false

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
