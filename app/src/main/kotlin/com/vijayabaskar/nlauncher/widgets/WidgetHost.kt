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
import android.util.DisplayMetrics
import android.util.Log
import android.util.SizeF
import android.view.ViewGroup
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import com.vijayabaskar.nlauncher.apps.ProfileKind
import com.vijayabaskar.nlauncher.apps.profileKindOf
import com.vijayabaskar.nlauncher.settings.DataStoreSettingsRepository
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.system.attemptSystemCall
import com.vijayabaskar.nlauncher.system.systemCallOr

/** The launcher's host id with the system. Any constant works; it only has to stay the same. */
private const val HOST_ID = 0x4E4C
private const val TAG = "WidgetHost"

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
    val appWidgetHost: AppWidgetHost = object : AppWidgetHost(activity, HOST_ID) {
        override fun onProviderChanged(appWidgetId: Int, info: AppWidgetProviderInfo?) {
            super.onProviderChanged(appWidgetId, info)
            notifyProvidersChanged()
        }

        override fun onProvidersChanged() {
            super.onProvidersChanged()
            notifyProvidersChanged()
        }
    }
    private val userManager = activity.getSystemService(UserManager::class.java)
    private val launcherApps = activity.getSystemService(LauncherApps::class.java)
    private val settingsRepository = DataStoreSettingsRepository.getInstance(activity)

    /**
     * Called when the system reports that a widget provider changed or was removed, on the main
     * thread, so Home can reconcile and drop tiles whose provider is gone.
     */
    var onProvidersChanged: (() -> Unit)? = null

    private fun notifyProvidersChanged() {
        val dead = views.keys.filter { id -> infoFor(id) == null }
        dead.forEach { id ->
            views.remove(id)
            reportedSizes.remove(id)
        }
        onProvidersChanged?.invoke()
    }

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

    fun startListening() = attemptSystemCall(onFailure = { error ->
        Log.w(TAG, "Cannot start listening for widget changes", error)
    }) { appWidgetHost.startListening() }

    fun stopListening() = attemptSystemCall(onFailure = { error ->
        Log.w(TAG, "Cannot stop listening for widget changes", error)
    }) { appWidgetHost.stopListening() }

    fun destroy() {
        views.clear()
        reportedSizes.clear()
        onProvidersChanged = null
    }

    fun infoFor(appWidgetId: Int): AppWidgetProviderInfo? =
        if (isBuiltinId(appWidgetId)) null else systemCallOr<AppWidgetProviderInfo?>(fallback = null, onFailure = { error ->
            Log.w(TAG, "Cannot read widget info for $appWidgetId", error)
        }) { manager.getAppWidgetInfo(appWidgetId) }

    /** The widget's name as its provider gives it; null once the provider is gone. */
    fun labelFor(appWidgetId: Int): String? = infoFor(appWidgetId)?.let { info ->
        systemCallOr<String?>(fallback = null, onFailure = { error ->
            Log.w(TAG, "Cannot read the widget label", error)
        }) { info.loadLabel(activity.packageManager) }
    }

    /** The widget's view, detached from wherever it was shown before; null once its provider is gone. */
    fun viewFor(appWidgetId: Int): AppWidgetHostView? {
        val info = infoFor(appWidgetId) ?: run {
            views.remove(appWidgetId)
            reportedSizes.remove(appWidgetId)
            return null
        }
        val view = views[appWidgetId] ?: createView(appWidgetId, info)?.also { created -> views[appWidgetId] = created } ?: return null
        (view.parent as? ViewGroup)?.removeView(view)
        return view
    }

    /** Creates the view, trying once more with fresh provider info if the first call fails. */
    private fun createView(appWidgetId: Int, info: AppWidgetProviderInfo): AppWidgetHostView? {
        val first = systemCallOr<AppWidgetHostView?>(fallback = null, onFailure = { error ->
            Log.w(TAG, "Cannot create widget view for $appWidgetId", error)
        }) { appWidgetHost.createView(activity, appWidgetId, info) }
        if (first != null) return first
        val refreshed = infoFor(appWidgetId) ?: return null
        return systemCallOr<AppWidgetHostView?>(fallback = null, onFailure = { error ->
            Log.w(TAG, "Cannot create widget view for $appWidgetId after refresh", error)
        }) { appWidgetHost.createView(activity, appWidgetId, refreshed) }
    }

    /** A bitmap of the widget view as it is drawn now, for the raised copy under its long-press menu. */
    fun snapshot(appWidgetId: Int): ImageBitmap? {
        val view = views[appWidgetId] ?: return null
        if (view.width <= 0 || view.height <= 0) return null
        return systemCallOr<ImageBitmap?>(fallback = null, onFailure = { error ->
            Log.w(TAG, "Cannot capture widget $appWidgetId", error)
        }) {
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            bitmap.asImageBitmap()
        }
    }

    /** Tells the widget how much room it has, so it lays itself out for it. Repeats are dropped. */
    fun reportSize(appWidgetId: Int, size: WidgetSizeDp) {
        if (reportedSizes[appWidgetId] == size) return
        val view = views[appWidgetId] ?: return
        val reported = attemptSystemCall(onFailure = { error ->
            Log.w(TAG, "Cannot report the size of widget $appWidgetId", error)
        }) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                view.updateAppWidgetSize(Bundle(), listOf(SizeF(size.widthDp.toFloat(), size.heightDp.toFloat())))
            } else {
                @Suppress("DEPRECATION") // The only way to report a size before Android 12.
                view.updateAppWidgetSize(null, size.widthDp, size.heightDp, size.widthDp, size.heightDp)
            }
        }
        if (reported) reportedSizes[appWidgetId] = size
    }

    /** Frees a widget's id with the system and forgets its view. */
    fun deleteWidget(appWidgetId: Int) {
        if (isBuiltinId(appWidgetId)) return
        attemptSystemCall(onFailure = { error ->
            Log.w(TAG, "Cannot delete widget $appWidgetId", error)
        }) { appWidgetHost.deleteAppWidgetId(appWidgetId) }
        idHolds.release(appWidgetId)
        views.remove(appWidgetId)
        reportedSizes.remove(appWidgetId)
        WidgetLog.info("freed id $appWidgetId")
    }

    /**
     * Keeps reconciling from freeing [appWidgetId] while the stored list does not name it: an id
     * just allocated for an add, or a removed widget's id during its Undo window. [deleteWidget]
     * releases it.
     */
    fun hold(appWidgetId: Int) {
        if (isBuiltinId(appWidgetId)) return
        idHolds.hold(appWidgetId)
    }

    /** Every widget provider in every profile. Binder calls; run off the main thread. */
    fun availableWidgets(): List<AvailableWidget> =
        systemCallOr(fallback = emptyList(), onFailure = { error ->
            Log.w(TAG, "Cannot list available widgets", error)
        }) {
            val packageManager = activity.packageManager
            val metrics = activity.resources.displayMetrics
            val profiles = systemCallOr(fallback = emptyList(), onFailure = { error ->
                Log.w(TAG, "Cannot list widget profiles", error)
            }) { userManager.userProfiles }
            // A locked private space's widgets stay out of the picker, as its apps stay out of Search.
            profiles.filterNot(::isLockedPrivateSpace).flatMap { user ->
                systemCallOr(fallback = emptyList(), onFailure = { error ->
                    Log.w(TAG, "Cannot read widgets of a profile", error)
                }) {
                    val userSerial = userManager.getSerialNumberForUser(user)
                    val providers = systemCallOr(fallback = emptyList(), onFailure = { error ->
                        Log.w(TAG, "Cannot read widget providers of a profile", error)
                    }) { manager.getInstalledProvidersForProfile(user) }
                    providers.mapNotNull { info -> availableWidget(info, user, userSerial, packageManager, metrics) }
                }
            }
        }

    private fun isLockedPrivateSpace(user: UserHandle): Boolean = systemCallOr(fallback = true) {
        profileKindOf(launcherApps, user) == ProfileKind.Private &&
            (userManager.isQuietModeEnabled(user) || !userManager.isUserUnlocked(user))
    }

    /** [info] as the picker would list it, for a widget an app asked to pin; null when it cannot be read. */
    fun availableWidgetFor(info: AppWidgetProviderInfo): AvailableWidget? {
        val user = info.profile
        val userSerial = systemCallOr<Long?>(fallback = null) { userManager.getSerialNumberForUser(user) } ?: return null
        return availableWidget(info, user, userSerial, activity.packageManager, activity.resources.displayMetrics)
    }

    /** One provider as the picker lists it; null when its details cannot be read. */
    private fun availableWidget(
        info: AppWidgetProviderInfo,
        user: UserHandle,
        userSerial: Long,
        packageManager: PackageManager,
        metrics: DisplayMetrics,
    ): AvailableWidget? = systemCallOr<AvailableWidget?>(fallback = null, onFailure = { error ->
        Log.w(TAG, "Skipping a widget provider that cannot be read", error)
    }) {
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

    /** The app's name in [user]'s profile; its package name when the launcher cannot see it. */
    private fun appLabel(packageName: String, user: UserHandle): String = systemCallOr(fallback = packageName) {
        activity.packageManager.getApplicationLabel(launcherApps.getApplicationInfo(packageName, 0, user)).toString()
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
        systemCallOr(fallback = false, onFailure = { error ->
            Log.w(TAG, "Cannot bind widget $appWidgetId", error)
        }) { manager.bindAppWidgetIdIfAllowed(appWidgetId, info.profile, info.provider, null) }

    /**
     * Brings the system's ids and [stored] back in line; see [reconcileWidgets]. A lost widget is
     * bound under a new id when the launcher may bind without asking, and dropped otherwise, since
     * a prompt per widget at start-up would be worse than adding it again. Called once per
     * activity. The binder queries that list every installed provider run off the main thread,
     * since they block start-up; the id changes apply back on the main thread.
     */
    suspend fun reconcile(stored: List<PlacedWidget>, pendingIds: Set<Int>): ReconcileOutcome =
        reconcileMutex.withLock {
            // Read the stored list under the lock: a reconcile from before a rotation or a restore
            // must not run against ids another pass already changed. A failed read must not look
            // empty, or every widget the host holds would be freed.
            val current = settingsRepository.storedOrNull()?.home?.widgets
                ?: return@withLock ReconcileOutcome(emptyMap(), emptySet()).also {
                    WidgetLog.info("reconcile skipped: settings unreadable; kept ${stored.size}")
                }
            val outcome = reconcileLocked(current, pendingIds)
            if (outcome.changesList) {
                settingsRepository.update { settings ->
                    settings.copy(
                        home = settings.home.copy(
                            widgets = settings.home.widgets.applyingReconciliation(outcome.rebound, outcome.dropped),
                        ),
                    )
                }
            }
            outcome
        }

    /** Holds the reconcile lock across a restore's reconcile and settings write. */
    internal suspend fun <T> withReconcileLock(block: suspend () -> T): T = reconcileMutex.withLock { block() }

    /**
     * Reconciles [stored] against the system. The caller holds [reconcileMutex]; backup restore
     * calls this inside [withReconcileLock] so its settings write cannot race another pass.
     */
    internal suspend fun reconcileLocked(stored: List<PlacedWidget>, pendingIds: Set<Int>): ReconcileOutcome {
        val system = withContext(Dispatchers.IO) {
            systemCallOr<SystemWidgets?>(fallback = null, onFailure = { error ->
                Log.w(TAG, "Cannot read host widgets", error)
            }) {
                val hostIds = appWidgetHost.appWidgetIds.toSet()
                val boundProviders = hostIds.mapNotNull { id -> infoFor(id)?.let { info -> id to info.provider.flattenToString() } }.toMap()
                // A stored widget names no profile, so a provider in two profiles rebinds to the personal one.
                val installed = linkedMapOf<String, AppWidgetProviderInfo>()
                // A listing that failed must not read as "uninstalled", or reconciling drops widgets.
                var listingFailed = false
                val profiles = systemCallOr(fallback = emptyList(), onFailure = { error ->
                    listingFailed = true
                    Log.w(TAG, "Cannot list widget profiles", error)
                }) { userManager.userProfiles }
                profiles
                    .sortedByDescending { user -> user == Process.myUserHandle() }
                    .forEach { user ->
                        systemCallOr(fallback = emptyList(), onFailure = { error ->
                            listingFailed = true
                            Log.w(TAG, "Cannot read installed providers of a profile", error)
                        }) { manager.getInstalledProvidersForProfile(user) }
                            .forEach { info -> installed.putIfAbsent(info.provider.flattenToString(), info) }
                    }
                SystemWidgets(hostIds, boundProviders, installed.takeUnless { listingFailed })
            }
        } ?: return ReconcileOutcome(emptyMap(), emptySet()).also {
            WidgetLog.info("reconcile skipped: host ids unreadable; kept ${stored.size}")
        }
        // Read the holds after the system: an add that allocated an id meanwhile has held it.
        val owned = pendingIds + idHolds.snapshot()
        val plan = reconcileWidgets(
            stored,
            HostWidgets(system.hostIds, system.boundProviders, system.installed?.keys),
            owned,
        )
        plan.idsToDelete.forEach(::deleteWidget)

        val newIds = plan.toRebind.associate { widget ->
            val info = system.installed?.get(widget.provider)
            val newId = info?.let {
                systemCallOr<Int?>(fallback = null, onFailure = { error ->
                    Log.w(TAG, "Cannot allocate an id to restore widget ${widget.appWidgetId}", error)
                }) { appWidgetHost.allocateAppWidgetId() }
            }
            val bound = newId != null && info != null && bindIfAllowed(newId, info)
            if (newId != null && !bound) deleteWidget(newId)
            widget.appWidgetId to newId.takeIf { bound }
        }
        val settled = settleRebinds(plan, system.hostIds, newIds)
        settled.idsToFree.forEach(::deleteWidget)
        WidgetLog.info(
            "reconcile: stored ${stored.size}, host ${system.hostIds.size}, " +
                "providers ${if (system.installed == null) "unlisted" else "listed"}; " +
                "deferred ${plan.deferred}, rebound ${settled.rebound}, dropped ${settled.dropped}, " +
                "refused ${settled.refused}, unknown freed ${plan.idsToDelete}, held $owned",
        )
        return ReconcileOutcome(settled.rebound, settled.dropped, settled.refused)
    }

    private class SystemWidgets(
        val hostIds: Set<Int>,
        val boundProviders: Map<Int, String>,
        /** Null when a profile's providers could not be listed. */
        val installed: Map<String, AppWidgetProviderInfo>?,
    )

    private companion object {
        /** One reconcile at a time, even across an activity rotation or two widget host instances. */
        val reconcileMutex = Mutex()

        /** Process-wide, so an add or Undo outlives an activity rotation's new host. */
        val idHolds = WidgetIdHolds()
    }
}

/**
 * A built-in widget's id: the launcher picks it below zero, and the system never hands out a
 * negative id, so nothing here may pass it to [AppWidgetHost] or [AppWidgetManager].
 */
private fun isBuiltinId(appWidgetId: Int): Boolean = appWidgetId < 0

private fun pxToDp(px: Int, density: Float): Int = (px / density).toInt()

/** The activity's widget host; null in previews, which draw no widgets. */
val LocalWidgetHost = staticCompositionLocalOf<WidgetHost?> { null }
