package com.vijayabaskar.nlauncher.system

import android.annotation.SuppressLint
import android.app.SearchManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Toast
import androidx.annotation.RequiresApi
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.localsearch.queryOrNull
import com.vijayabaskar.nlauncher.localsearch.stringOrNull
import com.vijayabaskar.nlauncher.sdk.Ecosystem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val STATUS_BAR_SERVICE = "statusbar"
private const val ANY_TYPE = "*/*"

/**
 * What the launcher does outside its own screen: copy an answer, hand a web address to the browser,
 * pull down the phone's notifications or lock the screen for a gesture, and hand a search result or
 * quick action to the app that handles it (dial, message, email, contacts, clock, calendar, maps,
 * share, a file). Every hand-off returns false when no app takes it, after a toast unless it says
 * otherwise. None of them asks for a permission: the user finishes each in the other app.
 */
class SystemActions(context: Context) {
    private val appContext = context.applicationContext

    /** Puts [text] on the clipboard. Call it on the main thread. */
    fun copy(text: String) {
        val clipboard = appContext.getSystemService(ClipboardManager::class.java) ?: return
        if (!attemptSystemCall { clipboard.setPrimaryClip(ClipData.newPlainText(text, text)) }) return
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
        return attemptSystemCall { appContext.startActivity(intent) }
    }

    /** Locks the screen. False until the user turns on the launcher's lock screen service. */
    fun lockScreen(): Boolean = LockScreenService.lock()

    /** Shows recent apps, through the same service. False until the user turns it on. */
    fun showRecents(): Boolean = LockScreenService.recents()

    /** Opens the power menu, through the same service. False until the user turns it on. */
    fun showPowerMenu(): Boolean = LockScreenService.powerMenu()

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

    /** Opens the dialler with [number] typed in; the user presses call. Needs no permission. */
    fun dial(number: String): Boolean = start(Intent(Intent.ACTION_DIAL, Uri.parse(telUri(number))))

    /** A new text message to [number] in the messaging app. */
    fun message(number: String): Boolean = start(Intent(Intent.ACTION_SENDTO, Uri.parse(smsUri(number))))

    /** A new email to [address] in the email app. */
    fun email(address: String): Boolean = start(Intent(Intent.ACTION_SENDTO, Uri.parse(mailtoUri(address))))

    /** Opens a contact by its lookup URI (`ContactsContract.Contacts.getLookupUri`). */
    fun openContact(lookupUri: String): Boolean = start(Intent(Intent.ACTION_VIEW, Uri.parse(lookupUri)))

    /** The contacts app's new-contact form with [phone], [email] and [name] filled in where given. */
    fun insertContact(phone: String? = null, email: String? = null, name: String? = null): Boolean {
        val intent = Intent(ContactsContract.Intents.Insert.ACTION).setType(ContactsContract.RawContacts.CONTENT_TYPE)
        phone?.let { intent.putExtra(ContactsContract.Intents.Insert.PHONE, it) }
        email?.let { intent.putExtra(ContactsContract.Intents.Insert.EMAIL, it) }
        name?.let { intent.putExtra(ContactsContract.Intents.Insert.NAME, it) }
        return start(intent)
    }

    /** Opens the clock app's new alarm at [hour]:[minute], for the user to confirm. */
    fun setAlarm(hour: Int, minute: Int, label: String? = null): Boolean {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM)
            .putExtra(AlarmClock.EXTRA_HOUR, hour)
            .putExtra(AlarmClock.EXTRA_MINUTES, minute)
        label?.let { intent.putExtra(AlarmClock.EXTRA_MESSAGE, it) }
        return start(intent)
    }

    /** Opens the clock app's timer for [seconds], for the user to start. */
    fun startTimer(seconds: Int, label: String? = null): Boolean {
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, seconds)
        label?.let { intent.putExtra(AlarmClock.EXTRA_MESSAGE, it) }
        return start(intent)
    }

    /** The calendar app's new-event form. A null time lets the calendar pick one. */
    fun insertEvent(title: String?, beginMs: Long? = null, endMs: Long? = null, allDay: Boolean = false): Boolean {
        val intent = Intent(Intent.ACTION_INSERT).setData(CalendarContract.Events.CONTENT_URI)
        title?.let { intent.putExtra(CalendarContract.Events.TITLE, it) }
        beginMs?.let { intent.putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, it) }
        endMs?.let { intent.putExtra(CalendarContract.EXTRA_EVENT_END_TIME, it) }
        if (allDay) intent.putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, true)
        return start(intent)
    }

    /** Opens one occurrence of a calendar event in the calendar app. */
    fun openEvent(eventId: Long, beginMs: Long, endMs: Long): Boolean {
        val uri = Uri.withAppendedPath(CalendarContract.Events.CONTENT_URI, eventId.toString())
        val intent = Intent(Intent.ACTION_VIEW, uri)
            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, beginMs)
            .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endMs)
        return start(intent)
    }

    /** Shows a place in the maps app: a pin at the point when there is one, otherwise a search for [label]. */
    fun showOnMap(label: String, latitude: Double? = null, longitude: Double? = null): Boolean =
        start(Intent(Intent.ACTION_VIEW, Uri.parse(geoUri(label, latitude, longitude))))

    /** Hands [query] to [packageName]'s own search, as its search box would. */
    fun searchInApp(packageName: String, query: String): Boolean {
        val intent = Intent(Intent.ACTION_SEARCH)
            .setPackage(packageName)
            .putExtra(SearchManager.QUERY, query)
            .putExtra(SearchManager.USER_QUERY, query)
        return start(intent)
    }

    /**
     * One of the user's custom actions: [action] on [uri], sent to [packageName] when set. It
     * grants no access to anything, so the receiving app sees only the address.
     */
    fun startCustomIntent(action: String, uri: String, packageName: String?): Boolean {
        val intent = Intent(action, Uri.parse(uri))
        packageName?.let(intent::setPackage)
        return start(intent)
    }

    /** Opens the note [id] in the sibling app [packageName]. */
    fun openNote(packageName: String, id: String): Boolean = start(Ecosystem.openItemIntent(packageName, id))

    /** Starts a note holding [text] in the sibling app [packageName]. */
    fun newNote(packageName: String, text: String): Boolean = start(Ecosystem.newNoteIntent(packageName, text))

    /** The system share sheet for [text]. */
    fun share(text: String): Boolean = start(shareTextIntent(text))

    // The four below say nothing when no app takes them: the row they were asked on shows its own notice.

    /** The system share sheet for [text] about [title]. */
    fun shareAbout(title: String, text: String): Boolean = startFirst(listOf(shareTextIntent(text, title)))

    /** The system share sheet for a file by its content URI, letting the app picked read it. */
    fun shareFile(contentUri: String, mimeType: String?): Boolean = startFirst(listOf(shareFileIntent(contentUri, mimeType)))

    /** Shows the folder a file is in, in the system's Files app; see [folderIntents] for when it cannot. */
    suspend fun showInFolder(contentUri: String): Boolean {
        val documentId = withContext(Dispatchers.IO) { folderOf(Uri.parse(contentUri)) }
        return startFirst(folderIntents(documentId))
    }

    /** Directions to [place] in the maps app. */
    fun directionsTo(place: String): Boolean = startFirst(directionsIntents(place))

    /** The storage provider's id of the folder the media store has [file] in; null when it does not say. */
    private suspend fun folderOf(file: Uri): String? {
        val knowsFolders = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        @Suppress("DEPRECATION") // The path is all there is before Android 10.
        val columns = if (knowsFolders) {
            arrayOf(MediaStore.MediaColumns.VOLUME_NAME, MediaStore.MediaColumns.RELATIVE_PATH)
        } else {
            arrayOf(MediaStore.MediaColumns.DATA)
        }
        return appContext.contentResolver.queryOrNull(file, columns, selection = null, selectionArgs = null, sortOrder = null) { cursor ->
            if (!cursor.moveToFirst()) return@queryOrNull null
            val first = cursor.stringOrNull(columns[0]) ?: return@queryOrNull null
            if (knowsFolders) cursor.stringOrNull(columns[1])?.let { path -> folderDocumentId(first, path) } else folderDocumentIdOfPath(first)
        }
    }

    /** Opens a file by its content URI in the app for its type, letting that app read it. */
    fun openFile(contentUri: String, mimeType: String?): Boolean {
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(Uri.parse(contentUri), mimeType ?: ANY_TYPE)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return start(intent)
    }

    /** The system page for this app, where a permission the user refused for good can still be granted. */
    fun openAppDetails(): Boolean =
        start(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", appContext.packageName, null)))

    /**
     * The system page where the user can give this app access to all files (Android 11 and later):
     * its own page, or the list of every such app on a phone that lacks one.
     */
    @RequiresApi(Build.VERSION_CODES.R)
    fun openAllFilesAccess(): Boolean =
        startQuietly(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.fromParts("package", appContext.packageName, null))) ||
            start(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))

    /** [startQuietly], with a toast when nothing opened. */
    private fun start(intent: Intent): Boolean {
        val started = startQuietly(intent)
        if (!started) Toast.makeText(appContext, R.string.system_action_unavailable, Toast.LENGTH_SHORT).show()
        return started
    }

    /**
     * Starts the first of [intents] that an app takes; false when none does. Tried rather than looked
     * up first: Android 11 and later hide most apps from a lookup, not from a start.
     */
    private fun startFirst(intents: List<Intent>): Boolean = intents.any(::startQuietly)

    /**
     * Starts [intent] as a new task; false when no app takes it or the system refuses. It refuses
     * with several exceptions, such as one for a pasted text too long to hand over.
     */
    private fun startQuietly(intent: Intent): Boolean =
        attemptSystemCall { appContext.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }

    /**
     * Opens [url] in whichever app handles it, usually the browser. False when no app does; the
     * user is told with a toast. Call it on the main thread.
     */
    fun openLink(url: String): Boolean {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            .addCategory(Intent.CATEGORY_BROWSABLE)
        val opened = startQuietly(intent)
        if (!opened) {
            Toast.makeText(appContext, R.string.command_link_unavailable, Toast.LENGTH_SHORT).show()
        }
        return opened
    }
}
