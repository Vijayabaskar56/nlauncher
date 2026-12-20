package com.vijayabaskar.nlauncher.system

import com.vijayabaskar.nlauncher.search.RequiredAccess

// Plain Kotlin with no Android imports, so what a tap on "Allow" does is unit tested.

/** What a tap on "Allow" does. */
enum class AccessAskStep {
    /** Already granted, perhaps in system settings while the launcher was away: only refresh. */
    Refresh,

    /** Show the system's permission dialog. */
    Request,

    /** The system will no longer show its dialog, so open this app's settings page instead. */
    OpenSettings,
}

/**
 * Android stops showing its dialog after the user refuses a second time. It never says so
 * directly: a request then returns refused at once. After the first refusal it asks the app to
 * explain ([showRationale] turns true), and after the last one it stops, so a rationale seen once
 * and gone now means the dialog is gone for good. A dialog dismissed without an answer never
 * turns the rationale on, so the next tap shows the dialog again rather than sending the user away.
 */
fun accessAskStep(granted: Boolean, rationaleSeenBefore: Boolean, showRationale: Boolean): AccessAskStep = when {
    granted -> AccessAskStep.Refresh
    rationaleSeenBefore && !showRationale -> AccessAskStep.OpenSettings
    else -> AccessAskStep.Request
}

/** What one tap on a row asking for several accesses does: which to ask for in one request, or the settings page instead. */
data class AccessAskPlan(
    /** Asked together; Android shows their dialogs one after another. */
    val request: List<RequiredAccess>,
    /** True only when no dialog can show any more and something is still refused. */
    val openSettings: Boolean,
)

/**
 * One tap for several accesses, from each one's [AccessAskStep] in order. Every access whose
 * dialog can still show is asked for; one refused for good never stops the others. The settings
 * page opens only when nothing is left to ask, so the user is not sent away mid-way.
 */
fun accessAskPlan(steps: Map<RequiredAccess, AccessAskStep>): AccessAskPlan {
    val request = steps.filterValues { step -> step == AccessAskStep.Request }.keys.toList()
    val refusedForGood = steps.values.any { step -> step == AccessAskStep.OpenSettings }
    return AccessAskPlan(request = request, openSettings = request.isEmpty() && refusedForGood)
}

/** Android's name for each permission behind [access], on a phone running [sdkInt]. Granting any one counts. */
fun permissionsFor(access: RequiredAccess, sdkInt: Int): List<String> = when (access) {
    RequiredAccess.Contacts -> listOf(READ_CONTACTS)
    RequiredAccess.Calendar -> listOf(READ_CALENDAR)
    RequiredAccess.Media -> mediaPermissions(sdkInt)
    RequiredAccess.Location -> listOf(ACCESS_COARSE_LOCATION)
}

/**
 * Android 13 split storage into one permission per media type. Android 14 added partial photo
 * access: asked alongside the others, it lets the user pick photos, and a pick grants only it.
 */
private fun mediaPermissions(sdkInt: Int): List<String> = when {
    sdkInt >= SELECTED_PHOTOS_SDK -> listOf(READ_MEDIA_IMAGES, READ_MEDIA_VIDEO, READ_MEDIA_AUDIO, READ_MEDIA_VISUAL_USER_SELECTED)
    sdkInt >= MEDIA_PERMISSIONS_SDK -> listOf(READ_MEDIA_IMAGES, READ_MEDIA_VIDEO, READ_MEDIA_AUDIO)
    else -> listOf(READ_EXTERNAL_STORAGE)
}

private const val MEDIA_PERMISSIONS_SDK = 33
private const val SELECTED_PHOTOS_SDK = 34

// Spelled out rather than read from android.Manifest, so this file runs on the JVM.
private const val READ_CONTACTS = "android.permission.READ_CONTACTS"
private const val READ_CALENDAR = "android.permission.READ_CALENDAR"
private const val READ_MEDIA_IMAGES = "android.permission.READ_MEDIA_IMAGES"
private const val READ_MEDIA_VIDEO = "android.permission.READ_MEDIA_VIDEO"
private const val READ_MEDIA_AUDIO = "android.permission.READ_MEDIA_AUDIO"
private const val READ_MEDIA_VISUAL_USER_SELECTED = "android.permission.READ_MEDIA_VISUAL_USER_SELECTED"
private const val READ_EXTERNAL_STORAGE = "android.permission.READ_EXTERNAL_STORAGE"
private const val ACCESS_COARSE_LOCATION = "android.permission.ACCESS_COARSE_LOCATION"
