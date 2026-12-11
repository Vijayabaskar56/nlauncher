package com.vijayabaskar.nlauncher.widgets

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.vijayabaskar.nlauncher.settings.PlacedWidget

/**
 * The configure screen's request code. The configure activity can only be started through
 * AppWidgetHost, which reports to onActivityResult rather than a result launcher; the launchers'
 * own codes start far above this.
 */
private const val REQUEST_CONFIGURE_WIDGET = 0x57

/** A widget whose id is allocated but which is not placed yet. */
internal data class PendingWidget(val appWidgetId: Int, val provider: String, val minHeightDp: Int)

/**
 * Holds the add in progress while the bind prompt or the configure screen is open, so it
 * survives the activity being recreated meanwhile. Only ids, never a view. If the process dies,
 * start-up reconciling frees the id.
 */
class PendingWidgetViewModel : ViewModel() {
    internal var pending: PendingWidget? = null
}

/**
 * Adds a widget: allocates an id, binds it (asking the user when the launcher may not bind on its
 * own), opens the widget's configure screen when it has one, then reports the placed widget.
 * Every step that is cancelled or fails frees the id, so none leaks.
 */
class WidgetAdder(
    private val activity: ComponentActivity,
    private val host: WidgetHost,
    private val onPlaced: (PlacedWidget) -> Unit,
) {
    private val state = ViewModelProvider(activity)[PendingWidgetViewModel::class.java]

    private val bindPrompt = activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) configureOrPlace() else cancelPending()
    }

    /** The id an add in progress owns, which reconciling must leave alone. */
    val pendingIds: Set<Int> get() = setOfNotNull(state.pending?.appWidgetId)

    fun add(widget: AvailableWidget) {
        // A second add replaces the first, whose prompt the user left without answering.
        cancelPending()
        val info = widget.info
        val appWidgetId = host.appWidgetHost.allocateAppWidgetId()
        state.pending = PendingWidget(appWidgetId, widget.option.provider, widget.option.minHeightDp)
        if (host.bindIfAllowed(appWidgetId, info)) {
            configureOrPlace()
            return
        }
        val bindIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile)
        try {
            bindPrompt.launch(bindIntent)
        } catch (error: ActivityNotFoundException) {
            cancelPending()
        }
    }

    /** Routes the configure screen's result; false when [requestCode] is not ours. */
    fun onActivityResult(requestCode: Int, resultCode: Int): Boolean {
        if (requestCode != REQUEST_CONFIGURE_WIDGET) return false
        if (resultCode == Activity.RESULT_OK) place() else cancelPending()
        return true
    }

    private fun configureOrPlace() {
        val pending = state.pending ?: return
        val info = host.infoFor(pending.appWidgetId)
        if (info == null) {
            cancelPending()
            return
        }
        if (!info.needsConfiguring()) {
            place()
            return
        }
        try {
            host.appWidgetHost.startAppWidgetConfigureActivityForResult(activity, pending.appWidgetId, 0, REQUEST_CONFIGURE_WIDGET, null)
        } catch (error: ActivityNotFoundException) {
            cancelPending()
        } catch (error: SecurityException) {
            cancelPending()
        }
    }

    private fun place() {
        val pending = state.pending ?: return
        state.pending = null
        onPlaced(PlacedWidget(pending.appWidgetId, pending.provider, initialHeightDp(pending.minHeightDp)))
    }

    private fun cancelPending() {
        val pending = state.pending ?: return
        state.pending = null
        host.deleteWidget(pending.appWidgetId)
    }
}

/** A configure screen is needed unless the widget says it works without one (Android 12+). */
private fun AppWidgetProviderInfo.needsConfiguring(): Boolean {
    if (configure == null) return false
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
    val optional = AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL or AppWidgetProviderInfo.WIDGET_FEATURE_RECONFIGURABLE
    return widgetFeatures and optional != optional
}

/** The activity's widget adder; null in previews. */
val LocalWidgetAdder = staticCompositionLocalOf<WidgetAdder?> { null }
