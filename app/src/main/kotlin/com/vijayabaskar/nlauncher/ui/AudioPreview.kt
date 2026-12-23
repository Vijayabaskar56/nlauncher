package com.vijayabaskar.nlauncher.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf

/** Plays one audio result at a time, in the results themselves. Every property is snapshot state. */
@Stable
interface AudioPreview {
    /** The content URI playing now; null when nothing plays. */
    val playingUri: String?
    val positionMs: Long

    /** 0 until the player knows it. */
    val durationMs: Long

    /** Plays [uri] from its start, stopping any other, or stops it if it is playing. */
    fun toggle(uri: String)
    fun stop()
}

/** Null where nothing can play, such as a preview: audio rows then draw no play button. */
val LocalAudioPreview = staticCompositionLocalOf<AudioPreview?> { null }
