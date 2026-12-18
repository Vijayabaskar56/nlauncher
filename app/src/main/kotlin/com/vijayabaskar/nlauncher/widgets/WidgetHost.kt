package com.vijayabaskar.nlauncher.widgets

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.util.SizeF
import android.view.ViewGroup
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.vijayabaskar.nlauncher.settings.PlacedWidget

/** The launcher's host id with the system. Any constant works; it only has to stay the same. */
private const val HOST_ID = 0x4E4C

/** A widget's size in dp, as the widget is told it. */
data class WidgetSizeDp(val widthDp: Int, val heightDp: Int)

/** A provider the picker offers, with the system's record of it for binding and drawing. */
class AvailableWidget(val option: WidgetOption, val info: AppWidgetProviderInfo)

/**
 * What reconciling changed in the stored list: old ids bound again under new ones, ids dropped,
 * and [refused], the subset of [dropped] whose provider is installed but whose bind was refused.
 */
data class ReconcileOutcome(
    val rebound: Map<Int, Int>,
    val dropped: Set<Int>,
    val refused: Set<Int> = emptySet(),
) {
    val changesList: Boolean get() = rebound.isNotEmpty() || dropped.isNotEmpty()
}

/**
 * The launcher's app widget host, owned by one activity: views are built for that activity's
 * context and die with it, so the view model never holds a view.
 */
class WidgetHost(private val activity: Activity) {
    val manager: AppWidgetManager = AppWidgetManager.getInstance(activity)
    val appWidgetHost = AppWidgetHost(activity, HOST_ID)
    private val userManager = activity.getSystemService(UserManager::class.java)
    private val launcherApps = activity.getSystemService(LauncherApps::class.java)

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

    /** The widget's name as its provider gives it; null once the provider is gone. */
    fun labelFor(appWidgetId: Int): String? = infoFor(appWidgetId)?.loadLabel(activity.packageManager)

    /** The widget's view, detached from wherever it was shown before; null once its provider is gone. */
    fun viewFor(appWidgetId: Int): AppWidgetHostView? {
        val info = infoFor(appWidgetId) ?: return null
        val view = views.getOrPut(appWidgetId) { appWidgetHost.createView(activity, appWidgetId, info) }
        (view.parent as? ViewGroup)?.removeView(view)
        return view
    }

    /** A bitmap of the widget view as it is drawn now, for the raised copy under its long-press menu. */
    fun snapshot(appWidgetId: Int): ImageBitmap? {
        val view = views[appWidgetId] ?: return null
        if (view.width <= 0 || view.height <= 0) return null
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        return bitmap.asImageBitmap()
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

    /** Every widget provider in every profile. Binder calls; run off the main thread. */
    fun availableWidgets(): List<AvailableWidget> {
        val packageManager = activity.packageManager
        val metrics = activity.resources.displayMetrics
        return userManager.userProfiles.flatMap { user ->
            val userSerial = userManager.getSerialNumberForUser(user)
            manager.getInstalledProvidersForProfile(user).map { info ->
                val (targetColumns, targetRows) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    info.targetCellWidth to info.targetCellHeight
                } else {
                    null to null
                }
                val option = WidgetOption(
                    provider = info.provider.flattenToString(),
                    packageName = info.provider.packageName,
                    userSerial = userSerial,
                    label = info.loadLabel(packageManager),
                    appLabel = appLabel(info.provider.packageName, user),
                    minWidthDp = pxToDp(info.minWidth, metrics.density),
                    minHeightDp = pxToDp(info.minHeight, metrics.density),
                    targetColumns = targetColumns,
                    targetRows = targetRows,
                )
                AvailableWidget(option, info)
            }
        }
    }

    /** The app's name in [user]'s profile; its package name when the launcher cannot see it. */
    private fun appLabel(packageName: String, user: UserHandle): String = try {
        activity.packageManager.getApplicationLabel(launcherApps.getApplicationInfo(packageName, 0, user)).toString()
    } catch (error: PackageManager.NameNotFoundException) {
        packageName
    }

    /** The provider's preview image, or its icon when it has none. */
    fun previewFor(widget: AvailableWidget): Drawable? {
        val density = activity.resources.displayMetrics.densityDpi
        return widget.info.loadPreviewImage(activity, density) ?: widget.info.loadIcon(activity, density)
    }

    /**
     * Binds [appWidgetId] to [info] if the launcher may bind widgets without asking. False means
     * the system's bind prompt is needed.
     */
    fun bindIfAllowed(appWidgetId: Int, info: AppWidgetProviderInfo): Boolean =
        manager.bindAppWidgetIdIfAllowed(appWidgetId, info.profile, info.provider, null)

    /**
     * Brings the system's ids and [stored] back in line; see [reconcileWidgets]. A lost widget is
     * bound under a new id when the launcher may bind without asking, and dropped otherwise, since
     * a prompt per widget at start-up would be worse than adding it again. Called once per
     * activity. The binder queries that list every installed provider run off the main thread,
     * since they block start-up; the id changes apply back on the main thread.
     */
    suspend fun reconcile(stored: List<PlacedWidget>, pendingIds: Set<Int>): ReconcileOutcome {
        val system = withContext(Dispatchers.IO) {
            val hostIds = appWidgetHost.appWidgetIds.toSet()
            val boundProviders = hostIds.mapNotNull { id -> infoFor(id)?.let { info -> id to info.provider.flattenToString() } }.toMap()
            // A stored widget names no profile, so a provider in two profiles rebinds to the personal one.
            val installed = linkedMapOf<String, AppWidgetProviderInfo>()
            userManager.userProfiles
                .sortedByDescending { user -> user == Process.myUserHandle() }
                .flatMap { user -> manager.getInstalledProvidersForProfile(user) }
                .forEach { info -> installed.putIfAbsent(info.provider.flattenToString(), info) }
            SystemWidgets(hostIds, boundProviders, installed)
        }
        val plan = reconcileWidgets(stored, HostWidgets(system.hostIds, system.boundProviders, system.installed.keys), pendingIds)
        plan.idsToDelete.forEach(::deleteWidget)

        val rebound = mutableMapOf<Int, Int>()
        val dropped = plan.toDrop.toMutableSet()
        val refused = mutableSetOf<Int>()
        plan.toRebind.forEach { widget ->
            val info = system.installed.getValue(widget.provider)
            val newId = appWidgetHost.allocateAppWidgetId()
            if (bindIfAllowed(newId, info)) {
                rebound[widget.appWidgetId] = newId
            } else {
                deleteWidget(newId)
                dropped += widget.appWidgetId
                refused += widget.appWidgetId
            }
        }
        return ReconcileOutcome(rebound, dropped, refused)
    }

    private class SystemWidgets(
        val hostIds: Set<Int>,
        val boundProviders: Map<Int, String>,
        val installed: Map<String, AppWidgetProviderInfo>,
    )
}

private fun pxToDp(px: Int, density: Float): Int = (px / density).toInt()

/** The activity's widget host; null in previews, which draw no widgets. */
val LocalWidgetHost = staticCompositionLocalOf<WidgetHost?> { null }
