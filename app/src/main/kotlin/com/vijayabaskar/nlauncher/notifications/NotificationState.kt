package com.vijayabaskar.nlauncher.notifications

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** An app as notifications name it: a package in one user profile. */
data class NotifyingApp(val packageName: String, val userSerial: Long)

/**
 * What the launcher knows from the phone's notifications. The system creates the listener that
 * fills this, so it lives for the whole process rather than in a view model. Everything is empty
 * until the user grants notification access.
 */
object NotificationState {
    private val badgeCounts = MutableStateFlow<Map<NotifyingApp, Int>>(emptyMap())

    /** How many notifications each app is showing. Apps with none are absent. */
    val badges: StateFlow<Map<NotifyingApp, Int>> = badgeCounts
}
