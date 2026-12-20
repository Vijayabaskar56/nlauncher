package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** How long a notice stays on Home: a short read, shorter than the Undo window. */
internal const val HomeNoticeMs = 2_500L

/** One message for Home's pill. Each [show] makes a new one, so the same text twice restarts its time. */
class HomeNotice internal constructor(val text: String)

/**
 * Short messages about something done on Home ("Added to Home", "No room on Home"), shown in the
 * pill the Undo message uses instead of a system toast, which covered the dock. The activity owns
 * it, like `WidgetAdder`, and HomeScreen draws [current] while Home shows.
 */
@Stable
class HomeNotices {
    var current: HomeNotice? by mutableStateOf(null)
        private set

    fun show(text: String) {
        current = HomeNotice(text)
    }

    /** Clears [notice] once its time is up, unless a newer one has replaced it. */
    fun expire(notice: HomeNotice) {
        if (current === notice) current = null
    }
}
