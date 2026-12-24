package com.vijayabaskar.nlauncher.system

import android.app.Activity
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.PerformanceHintManager
import android.os.Process
import android.view.FrameMetrics
import android.view.Window
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.LifecycleStartEffect

/** The main thread's share of a frame; the render thread needs the rest. */
private const val MAIN_THREAD_SHARE = 0.5

private const val DEFAULT_REFRESH_RATE = 60f
private const val NANOS_PER_SECOND = 1_000_000_000.0

/** How long the main thread may take over a frame at [refreshRate], in nanoseconds. */
internal fun mainThreadTargetNanos(refreshRate: Float): Long {
    val rate = if (refreshRate > 0f) refreshRate else DEFAULT_REFRESH_RATE
    return (NANOS_PER_SECOND / rate * MAIN_THREAD_SHARE).toLong()
}

/**
 * While [active] and the activity is started, tells the system how long the main thread took over
 * each frame against how long it may take, so it raises the clock when frames run late. Between
 * two keystrokes the CPU slows down, and a letter's results frame was mostly over before it sped up.
 *
 * Does nothing before Android 12, or on a phone that offers no hint sessions.
 */
@Composable
internal fun FrameHints(activity: Activity, active: Boolean) {
    LifecycleStartEffect(activity, active) {
        val hints = if (active && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MainThreadHints(activity) else null
        onStopOrDispose { hints?.close() }
    }
}

/** Create and close on the main thread, the one it reports. The session lives on a thread of its own, as each call crosses to the system. */
@RequiresApi(Build.VERSION_CODES.S)
private class MainThreadHints(activity: Activity) : AutoCloseable {
    private val window: Window = activity.window
    private val target = mainThreadTargetNanos(systemCallOr(null) { activity.display?.refreshRate } ?: 0f)
    private val manager: PerformanceHintManager? = systemCallOr(null) { activity.getSystemService(PerformanceHintManager::class.java) }

    // Started last: a throw above would leave it running with nobody to close it.
    private val thread = HandlerThread("frame-hints", Process.THREAD_PRIORITY_BACKGROUND).apply { start() }
    private val handler = Handler(thread.looper)
    private var session: PerformanceHintManager.Session? = null

    private val listener = Window.OnFrameMetricsAvailableListener { _, metrics, _ ->
        val nanos = MainThreadParts.sumOf { part -> metrics.getMetric(part).coerceAtLeast(0L) }
        if (nanos > 0L) attemptSystemCall { session?.reportActualWorkDuration(nanos) }
    }

    init {
        val mainThread = Process.myTid()
        handler.post { session = systemCallOr(null) { manager?.createHintSession(intArrayOf(mainThread), target) } }
        window.addOnFrameMetricsAvailableListener(listener, handler)
    }

    override fun close() {
        window.removeOnFrameMetricsAvailableListener(listener)
        handler.post {
            session?.close()
            session = null
            thread.quit()
        }
    }
}

private val MainThreadParts = intArrayOf(
    FrameMetrics.INPUT_HANDLING_DURATION,
    FrameMetrics.ANIMATION_DURATION,
    FrameMetrics.LAYOUT_MEASURE_DURATION,
    FrameMetrics.DRAW_DURATION,
)
