package com.vijayabaskar.nlauncher.ui

import androidx.compose.runtime.staticCompositionLocalOf
import java.time.Instant

/**
 * A fixed "now" for screenshots, so a baseline does not change with the day it runs. The app leaves
 * it null and reads the real time. Like `LocalPinnedClock`, which pins the Home clock.
 */
internal val LocalPinnedNow = staticCompositionLocalOf<Instant?> { null }
