package com.vijayabaskar.nlauncher.widgets

import android.util.Log
import com.vijayabaskar.nlauncher.settings.PlacedWidget

/**
 * The NLauncherWidgets log: each widget add, remove, move, edit-mode commit and reconcile
 * decision, by id and cells only, so a widget that vanishes can be traced from logcat with
 * `adb logcat -s NLauncherWidgets`.
 */
object WidgetLog {
    const val TAG = "NLauncherWidgets"

    fun info(message: String) {
        Log.i(TAG, message)
    }

    /** Logs a settings write that changed the widget list. */
    fun write(before: List<PlacedWidget>, after: List<PlacedWidget>) {
        describeWidgetChanges(widgetChanges(before, after), after.size)?.let(::info)
    }

    /**
     * A stack captured where a settings change was asked for, logged only when that change takes
     * a widget off the list, so the next unexpected removal names its caller.
     */
    fun callSite(): Throwable = Throwable("widget write requested here")

    /** Logs [origin]'s stack when [after] lost a widget [before] held. */
    fun removalOrigin(before: List<PlacedWidget>, after: List<PlacedWidget>, origin: Throwable) {
        val removed = removedIds(before, after)
        if (removed.isEmpty()) return
        Log.i(TAG, "removing ${removed.joinToString()}", origin)
    }
}
