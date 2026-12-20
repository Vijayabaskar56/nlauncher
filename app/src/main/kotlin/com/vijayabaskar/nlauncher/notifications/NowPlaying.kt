package com.vijayabaskar.nlauncher.notifications

import android.app.PendingIntent
import android.graphics.Bitmap

/** What the media card shows. Held in memory only, for as long as the session lasts. */
data class NowPlaying(
    val title: String,
    val artist: String?,
    /** The app that owns the session. */
    val packageName: String,
    val artwork: Bitmap?,
    val isPlaying: Boolean,
    val controls: MediaControls,
    /** Opens the player; null when the session names none. */
    val sessionActivity: PendingIntent?,
    /** Where the track is; null when the session reports no position or length. */
    val progress: MediaProgress? = null,
)
