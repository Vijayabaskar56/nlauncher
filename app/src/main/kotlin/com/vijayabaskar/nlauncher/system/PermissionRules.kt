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
 * Android stops showing its dialog after the user refuses twice, or once with "don't ask again".
 * It never says so directly: a request then returns refused at once. After one refusal it asks the
 * app to explain ([showRationale] is true), and after the last one it stops asking, so having
 * asked before and no longer being asked to explain means the dialog is gone for good.
 */
fun accessAskStep(granted: Boolean, askedBefore: Boolean, showRationale: Boolean): AccessAskStep = when {
    granted -> AccessAskStep.Refresh
    askedBefore && !showRationale -> AccessAskStep.OpenSettings
    else -> AccessAskStep.Request
}

/** Android's name for each permission behind [access], on a phone running [sdkInt]. Granting any one counts. */
fun permissionsFor(access: RequiredAccess, sdkInt: Int): List<String> = when (access) {
    RequiredAccess.Contacts -> listOf(READ_CONTACTS)
    RequiredAccess.Calendar -> listOf(READ_CALENDAR)
    // Android 13 split storage into one permission per media type.
    RequiredAccess.Media -> if (sdkInt >= MEDIA_PERMISSIONS_SDK) listOf(READ_MEDIA_IMAGES, READ_MEDIA_VIDEO, READ_MEDIA_AUDIO) else listOf(READ_EXTERNAL_STORAGE)
    RequiredAccess.Location -> listOf(ACCESS_COARSE_LOCATION)
}

private const val MEDIA_PERMISSIONS_SDK = 33

// Spelled out rather than read from android.Manifest, so this file runs on the JVM.
private const val READ_CONTACTS = "android.permission.READ_CONTACTS"
private const val READ_CALENDAR = "android.permission.READ_CALENDAR"
private const val READ_MEDIA_IMAGES = "android.permission.READ_MEDIA_IMAGES"
private const val READ_MEDIA_VIDEO = "android.permission.READ_MEDIA_VIDEO"
private const val READ_MEDIA_AUDIO = "android.permission.READ_MEDIA_AUDIO"
private const val READ_EXTERNAL_STORAGE = "android.permission.READ_EXTERNAL_STORAGE"
private const val ACCESS_COARSE_LOCATION = "android.permission.ACCESS_COARSE_LOCATION"
