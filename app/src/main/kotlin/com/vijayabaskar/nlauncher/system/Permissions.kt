package com.vijayabaskar.nlauncher.system

import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import com.vijayabaskar.nlauncher.search.RequiredAccess
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Holds whether Android ever asked the launcher to explain each access; only this device needs it, and backups skip `shared_prefs/`. */
private const val RATIONALE_PREFERENCES = "access_rationale_seen"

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

    fun refresh() {
        grantedState.value = readGranted()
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

    private fun isGranted(access: RequiredAccess): Boolean = permissionsFor(access).any { permission ->
        ContextCompat.checkSelfPermission(appContext, permission) == PackageManager.PERMISSION_GRANTED
    }

    private fun readGranted(): Set<RequiredAccess> = RequiredAccess.entries.filterTo(HashSet(), ::isGranted)

    companion object {
        @Volatile
        private var instance: Permissions? = null

        fun getInstance(context: Context): Permissions =
            instance ?: synchronized(this) { instance ?: Permissions(context).also { instance = it } }
    }
}
