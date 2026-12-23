package com.vijayabaskar.nlauncher.widgets

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.LauncherApps
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.vijayabaskar.nlauncher.homegrid.HomeGrid
import com.vijayabaskar.nlauncher.homegrid.HomeResult
import com.vijayabaskar.nlauncher.settings.HomeLayout
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.system.systemCallOr
import java.util.concurrent.atomic.AtomicBoolean

/**
 * The configure screen's request code. The configure activity can only be started through
 * AppWidgetHost, which reports to onActivityResult rather than a result launcher; the launchers'
 * own codes start far above this.
 */
private const val REQUEST_CONFIGURE_WIDGET = 0x57

/** The row height old builds stack widgets with; [PlacedWidget.heightDp] stays in step with spans. */
private const val LEGACY_ROW_DP = 110
private const val LEGACY_ROW_GUTTER_DP = 8

/** A widget whose id is allocated but which is not placed yet. */
internal data class PendingWidget(
    val appWidgetId: Int,
    val provider: String,
    val minHeightDp: Int,
    val minWidthDp: Int = 0,
    val targetColumns: Int? = null,
    val targetRows: Int? = null,
    val page: Int = 0,
) {
    /** The provider's default size in cells, from its minimum size and Android 12+ target cells. */
    val span: WidgetCells get() = cellsFor(minWidthDp, minHeightDp, targetColumns, targetRows)
}

/**
 * Where an added widget goes on the home grid. [currentHome] reads the settings that own the grid,
 * [updateHome] applies a transform to them, and [onNoRoom] tells the user that every page is full.
 */
class WidgetPlacement(
    val currentHome: () -> HomeSettings?,
    val updateHome: ((HomeSettings) -> HomeSettings) -> Unit,
    val onNoRoom: () -> Unit = {},
)

/**
 * Holds the add in progress while the bind prompt or the configure screen is open, so it
 * survives the activity being recreated meanwhile. Only ids, never a view. If the process dies,
 * start-up reconciling frees the id.
 */
class PendingWidgetViewModel : ViewModel() {
    internal var pending: PendingWidget? = null

    /** The app's pin request behind [pending], answered once the id is bound. */
    internal var pinRequest: LauncherApps.PinItemRequest? = null
}

/**
 * Adds a widget: allocates an id, binds it (asking the user when the launcher may not bind on its
 * own), opens the widget's configure screen when it has one, then places it on the home grid.
 * Every step that is cancelled or fails frees the id, so none leaks. Without a [WidgetPlacement]
 * the widget is only reported through [onPlaced], which keeps previews and tests working.
 */
class WidgetAdder(
    private val activity: ComponentActivity,
    private val host: WidgetHost,
    private val placement: WidgetPlacement? = null,
    private val onPlaced: (PlacedWidget) -> Unit = {},
) {
    private val state = ViewModelProvider(activity)[PendingWidgetViewModel::class.java]

    /** Told once if the add in progress places nothing. Not in [state]: it belongs to this activity. */
    private var onRefused: () -> Unit = {}

    private val bindPrompt = activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) configureOrPlace() else cancelPending()
    }

    /** The id an add in progress owns, which reconciling must leave alone. */
    val pendingIds: Set<Int> get() = setOfNotNull(state.pending?.appWidgetId)

    /**
     * Adds [widget] on [page] or the first later one with room. [onRefused] runs, on the main thread,
     * if nothing is placed after all: the user backed out of the prompt or the setup screen, the
     * system said no, or every page is full. An add this one replaces is refused too, before this
     * one starts.
     */
    fun add(widget: AvailableWidget, page: Int = 0, onRefused: () -> Unit = {}) {
        addBound(widget, page, pinRequest = null, onRefused)
    }

    /**
     * Adds the widget an app asked to pin, after the user said yes. It binds as [add] does, then
     * accepts [request] with the bound id and places the widget. The app configures its own pinned
     * widget, so no configure screen opens. With no free cell nothing is bound or accepted, and
     * the app learns its request failed.
     */
    fun addPinned(request: LauncherApps.PinItemRequest, page: Int = 0) {
        val info = systemCallOr<AppWidgetProviderInfo?>(fallback = null) { request.getAppWidgetProviderInfo(activity) }
        val widget = info?.let(host::availableWidgetFor)
        if (widget == null) {
            WidgetLog.info("pin: request names no readable widget")
            return
        }
        if (!hasRoomFor(widget, page)) {
            placement?.onNoRoom()
            return
        }
        addBound(widget, page, pinRequest = request)
    }

    private fun addBound(
        widget: AvailableWidget,
        page: Int,
        pinRequest: LauncherApps.PinItemRequest?,
        onRefused: () -> Unit = {},
    ) {
        // A second add replaces the first, whose prompt the user left without answering.
        cancelPending()
        this.onRefused = onRefused
        val info = widget.info
        val option = widget.option
        val appWidgetId = host.appWidgetHost.allocateAppWidgetId()
        // Pending clears before the placing write lands; the hold covers that gap, and every
        // failure below frees the id, which releases it.
        host.hold(appWidgetId)
        WidgetLog.info("add: allocated $appWidgetId for page $page")
        val (targetColumns, targetRows) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            info.targetCellWidth.takeIf { width -> width > 0 } to info.targetCellHeight.takeIf { height -> height > 0 }
        } else {
            null to null
        }
        state.pending = PendingWidget(
            appWidgetId = appWidgetId,
            provider = option.provider,
            minHeightDp = option.minHeightDp,
            minWidthDp = option.minWidthDp,
            targetColumns = targetColumns,
            targetRows = targetRows,
            page = page.coerceIn(0, HomeSettings.MAX_PAGES - 1),
        )
        state.pinRequest = pinRequest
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
        if (state.pinRequest != null) {
            acceptPinAndPlace()
            return
        }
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
        val placement = placement
        if (placement == null) {
            onPlaced(pending.toPlacedWidget(layout = null))
            return
        }
        if (placement.currentHome() == null) {
            refuse(pending)
            placement.onNoRoom()
            return
        }
        val settled = AtomicBoolean(false)
        placement.updateHome { currentHome ->
            val widget = pending.toPlacedWidget(currentHome.layout)
            when (val result = HomeGrid.addingWidget(currentHome, widget, pending.page)) {
                is HomeResult.Placed -> {
                    WidgetLog.info("add: placing ${pending.appWidgetId} on page ${result.page}")
                    result.home
                }
                HomeResult.NoRoom -> {
                    WidgetLog.info("add: no room for ${pending.appWidgetId}")
                    if (settled.compareAndSet(false, true)) {
                        activity.runOnUiThread {
                            refuse(pending)
                            placement.onNoRoom()
                        }
                    }
                    currentHome
                }
                // An id the system just allocated is never placed already; free it rather than leak it.
                is HomeResult.AlreadyThere -> {
                    if (settled.compareAndSet(false, true)) {
                        activity.runOnUiThread { refuse(pending) }
                    }
                    currentHome
                }
            }
        }
    }

    /** Hands the bound id to the app that asked to pin, then places the widget. */
    private fun acceptPinAndPlace() {
        val pending = state.pending ?: return
        val request = state.pinRequest ?: return
        state.pinRequest = null
        val options = Bundle().apply { putInt(AppWidgetManager.EXTRA_APPWIDGET_ID, pending.appWidgetId) }
        val accepted = systemCallOr(fallback = false, onFailure = { error -> WidgetLog.info("pin: accept failed: ${error.javaClass.simpleName}") }) {
            request.isValid && request.accept(options)
        }
        if (!accepted) {
            cancelPending()
            return
        }
        place()
    }

    /** Whether [widget] at its default size fits somewhere from [page] on; true without a placement. */
    private fun hasRoomFor(widget: AvailableWidget, page: Int): Boolean {
        val placement = placement ?: return true
        val home = placement.currentHome() ?: return false
        val probe = PendingWidget(
            // No widget is ever given id 0, so the probe never reads as already placed.
            appWidgetId = 0,
            provider = widget.option.provider,
            minHeightDp = widget.option.minHeightDp,
            minWidthDp = widget.option.minWidthDp,
            targetColumns = widget.option.targetColumns?.takeIf { columns -> columns > 0 },
            targetRows = widget.option.targetRows?.takeIf { rows -> rows > 0 },
        ).toPlacedWidget(home.layout)
        return HomeGrid.addingWidget(home, probe, page) !is HomeResult.NoRoom
    }

    /** Ends the add in progress, if any, freeing its id. */
    fun cancelPending() {
        state.pinRequest = null
        val pending = state.pending ?: return
        state.pending = null
        refuse(pending)
    }

    /** Frees the id of an add that placed nothing, and says so once. */
    private fun refuse(pending: PendingWidget) {
        host.deleteWidget(pending.appWidgetId)
        val told = onRefused
        onRefused = {}
        told()
    }
}

private fun PendingWidget.toPlacedWidget(layout: HomeLayout?): PlacedWidget {
    val cells = span
    val spanX = if (layout == null) cells.columns.coerceAtLeast(1) else cells.columns.coerceIn(1, layout.columns)
    val spanY = if (layout == null) cells.rows.coerceAtLeast(1) else cells.rows.coerceIn(1, layout.rows)
    return PlacedWidget(
        appWidgetId = appWidgetId,
        provider = provider,
        heightDp = heightDpForSpan(spanY),
        page = page,
        spanX = spanX,
        spanY = spanY,
    )
}

/** Keeps the old-build height in step with the row span, as every grid resize does. */
private fun heightDpForSpan(spanY: Int): Int =
    (spanY * LEGACY_ROW_DP + (spanY - 1) * LEGACY_ROW_GUTTER_DP)
        .coerceIn(PlacedWidget.MIN_HEIGHT_DP, PlacedWidget.MAX_HEIGHT_DP)

/** A configure screen is needed unless the widget says it works without one (Android 12+). */
private fun AppWidgetProviderInfo.needsConfiguring(): Boolean {
    if (configure == null) return false
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
    val optional = AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL or AppWidgetProviderInfo.WIDGET_FEATURE_RECONFIGURABLE
    return widgetFeatures and optional != optional
}

/** The activity's widget adder; null in previews. */
val LocalWidgetAdder = staticCompositionLocalOf<WidgetAdder?> { null }
