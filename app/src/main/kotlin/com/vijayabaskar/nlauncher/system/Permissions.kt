package com.vijayabaskar.nlauncher.system

import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import com.vijayabaskar.nlauncher.files.FileAccess
import com.vijayabaskar.nlauncher.files.fileAccessOf
import com.vijayabaskar.nlauncher.files.hasAllFilesAccess
import com.vijayabaskar.nlauncher.search.RequiredAccess
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Holds whether Android ever asked the launcher to explain each access; only this device needs it, and backups skip `shared_prefs/`. */
private const val RATIONALE_PREFERENCES = "access_rationale_seen"

/** What file search may read, and how often the user has picked photos to share since the launcher started. */
data class ReadableFiles(val access: FileAccess, val picks: Int = 0)

/**
 * Which runtime permissions the user has granted, for search providers and their settings rows.
 * One per process, so a grant from Settings shows in Search at once. The user can change a
 * permission in system settings at any time, so screens call [refresh] when they resume.
 *
 * Nothing here asks for anything: `ui/AccessRequest.kt` asks, only when the user taps "Allow".
 */
class Permissions private constructor(context: Context) {
    private val appContext = context.applicationContext
    private val rationaleSeen = appContext.getSharedPreferences(RATIONALE_PREFERENCES, Context.MODE_PRIVATE)
    private val grantedState = MutableStateFlow(readGranted())

    val granted: StateFlow<Set<RequiredAccess>> = grantedState.asStateFlow()

    fun permissionsFor(access: RequiredAccess): List<String> = permissionsFor(access, Build.VERSION.SDK_INT)

    private val readableFilesState = MutableStateFlow(ReadableFiles(readFileAccess()))

    /** What file search may read; moves whenever its results could change for the same query. */
    val readableFiles: StateFlow<ReadableFiles> = readableFilesState.asStateFlow()

    fun refresh() {
        grantedState.value = readGranted()
        readableFilesState.update { current -> current.copy(access = readFileAccess()) }
    }

    /**
     * Call when the user has been asked again which photos to share: more of them can be readable now
     * while every permission reads the same as before.
     */
    fun onPhotosPicked() {
        readableFilesState.update { current -> current.copy(picks = current.picks + 1) }
        refresh()
    }

    /** What a tap on "Allow" for [access] should do from [activity]. */
    fun askStep(access: RequiredAccess, activity: Activity?): AccessAskStep = accessAskStep(
        granted = isGranted(access),
        rationaleSeenBefore = rationaleSeen.getBoolean(access.name, false),
        showRationale = showsRationale(access, activity),
    )

    /** Call when the system dialog for [access] closes, whatever the user chose. */
    fun onAsked(access: RequiredAccess, activity: Activity?) {
        if (showsRationale(access, activity)) rationaleSeen.edit { putBoolean(access.name, true) }
        refresh()
    }

    private fun showsRationale(access: RequiredAccess, activity: Activity?): Boolean = activity != null &&
        permissionsFor(access).any { permission -> ActivityCompat.shouldShowRequestPermissionRationale(activity, permission) }

    /** All-files access covers media by itself, whatever became of the media permissions. */
    private fun isGranted(access: RequiredAccess): Boolean =
        permissionsFor(access).any(::isPermissionGranted) || (access == RequiredAccess.Media && hasAllFilesAccess())

    private fun isPermissionGranted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(appContext, permission) == PackageManager.PERMISSION_GRANTED

    private fun readFileAccess(): FileAccess = fileAccessOf(Build.VERSION.SDK_INT, hasAllFilesAccess(), ::isPermissionGranted)

    private fun readGranted(): Set<RequiredAccess> = RequiredAccess.entries.filterTo(HashSet(), ::isGranted)

    companion object {
        @Volatile
        private var instance: Permissions? = null

        fun getInstance(context: Context): Permissions =
            instance ?: synchronized(this) { instance ?: Permissions(context).also { instance = it } }
    }
}
