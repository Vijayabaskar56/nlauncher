package com.vijayabaskar.nlauncher.widgets

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.view.ViewGroup
import androidx.compose.runtime.staticCompositionLocalOf

/** The launcher's host id with the system. Any constant works; it only has to stay the same. */
private const val HOST_ID = 0x4E4C

/** A widget's size in dp, as the widget is told it. */
data class WidgetSizeDp(val widthDp: Int, val heightDp: Int)

/**
 * The launcher's app widget host, owned by one activity: views are built for that activity's
 * context and die with it, so the view model never holds a view.
 */
class WidgetHost(private val activity: Activity) {
    val manager: AppWidgetManager = AppWidgetManager.getInstance(activity)
    val appWidgetHost = AppWidgetHost(activity, HOST_ID)

    /**
     * One view per widget, kept for the activity's life. A lazy list disposes an item's
     * AndroidView when it scrolls off, when a query hides the home items and when settings open.
     * Building a fresh view each time would re-inflate the widget's RemoteViews and reset any
     * list inside it to the top, so the view is kept and moved to the new AndroidView instead.
     * The system host holds one view per id and replaces it on createView, so a rebuild would not
     * leak either; keeping the view is about speed and scroll position, not correctness.
     */
    private val views = mutableMapOf<Int, AppWidgetHostView>()
    private val reportedSizes = mutableMapOf<Int, WidgetSizeDp>()

    fun startListening() = appWidgetHost.startListening()

    fun stopListening() = appWidgetHost.stopListening()

    fun destroy() {
        views.clear()
        reportedSizes.clear()
    }

    fun infoFor(appWidgetId: Int): AppWidgetProviderInfo? = manager.getAppWidgetInfo(appWidgetId)

    /** The widget's view, detached from wherever it was shown before; null once its provider is gone. */
    fun viewFor(appWidgetId: Int): AppWidgetHostView? {
        val info = infoFor(appWidgetId) ?: return null
        val view = views.getOrPut(appWidgetId) { appWidgetHost.createView(activity, appWidgetId, info) }
        (view.parent as? ViewGroup)?.removeView(view)
        return view
    }

    /** Tells the widget how much room it has, so it lays itself out for it. Repeats are dropped. */
    fun reportSize(appWidgetId: Int, size: WidgetSizeDp) {
        if (reportedSizes[appWidgetId] == size) return
        val view = views[appWidgetId] ?: return
        reportedSizes[appWidgetId] = size
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            view.updateAppWidgetSize(Bundle(), listOf(SizeF(size.widthDp.toFloat(), size.heightDp.toFloat())))
        } else {
            @Suppress("DEPRECATION") // The only way to report a size before Android 12.
            view.updateAppWidgetSize(null, size.widthDp, size.heightDp, size.widthDp, size.heightDp)
        }
    }

    /** Frees a widget's id with the system and forgets its view. */
    fun deleteWidget(appWidgetId: Int) {
        appWidgetHost.deleteAppWidgetId(appWidgetId)
        views.remove(appWidgetId)
        reportedSizes.remove(appWidgetId)
    }
}

/** The activity's widget host; null in previews, which draw no widgets. */
val LocalWidgetHost = staticCompositionLocalOf<WidgetHost?> { null }
