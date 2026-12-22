package com.vijayabaskar.nlauncher.pinning

import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.drawable.Drawable
import android.os.UserHandle
import android.os.UserManager
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.apps.shortcutLabel
import com.vijayabaskar.nlauncher.apps.shortcutTileId
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.system.systemCallOr
import com.vijayabaskar.nlauncher.ui.components.V2HapticType
import com.vijayabaskar.nlauncher.ui.components.performV2Haptic
import com.vijayabaskar.nlauncher.widgets.WidgetAdder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "PinRequests"

/** The sheet's icon, at the size it is drawn. */
private const val ICON_DP = 40

/** Wider previews are scaled down to this before they reach the sheet. */
private const val PREVIEW_MAX_DP = 320

/** An app's request and what the sheet shows for it. [answered] is set once Add ran. */
class PendingPin(val request: LauncherApps.PinItemRequest, val offer: PinOffer) {
    var answered = false
}

/** Holds the request while the sheet is open, so it survives the activity being recreated. */
class PinRequestViewModel : ViewModel() {
    var pending by mutableStateOf<PendingPin?>(null)
}

/**
 * Asks the user about each shortcut or widget an app wants pinned to Home, then places it. A
 * request the user does not accept is refused, which tells the app it failed. Belongs to the
 * activity, like `WidgetAdder`, which places pinned widgets through its usual path.
 */
class PinRequests(
    private val activity: ComponentActivity,
    private val widgetAdder: WidgetAdder,
    private val currentHome: () -> HomeSettings?,
    private val updateHome: ((HomeSettings) -> HomeSettings) -> Unit,
    private val currentPage: () -> Int,
    private val onShortcutPinned: () -> Unit,
    /** Tells the user how a request went: in Home's pill while Home shows, else a toast. */
    private val notify: (message: Int) -> Unit,
) {
    private val state = ViewModelProvider(activity)[PinRequestViewModel::class.java]
    private val launcherApps: LauncherApps = activity.getSystemService(LauncherApps::class.java)
    private val userManager: UserManager = activity.getSystemService(UserManager::class.java)

    /** Reads the request [intent] carries and opens the sheet; ignores an intent without a live one. */
    fun offer(intent: Intent) {
        val request = systemCallOr<LauncherApps.PinItemRequest?>(fallback = null, onFailure = { error ->
            Log.w(TAG, "Cannot read the pin request", error)
        }) { launcherApps.getPinItemRequest(intent) }
        if (request == null || !request.isValid) return
        activity.lifecycleScope.launch {
            val offer = withContext(Dispatchers.IO) { describe(request) } ?: return@launch
            state.pending = PendingPin(request, offer)
        }
    }

    /** Whether the confirm sheet is showing. */
    val isOpen: Boolean get() = state.pending != null

    /** Closes the sheet without an answer, as a Home press does; the request is refused. */
    fun dismiss() {
        state.pending = null
    }

    @Composable
    fun Sheet() {
        val pending = state.pending ?: return
        val haptics = LocalHapticFeedback.current
        key(pending) {
            PinConfirmSheet(
                offer = pending.offer,
                onAdd = { if (accept(pending)) haptics.performV2Haptic(V2HapticType.Drop) },
                onDismiss = { if (state.pending === pending) state.pending = null },
            )
        }
    }

    /** Whether the item is on Home now. A widget never is: its app may still ask for a permission or a setup. */
    private fun accept(pending: PendingPin): Boolean {
        if (pending.answered) return false
        pending.answered = true
        val request = pending.request
        if (!request.isValid) return failed()
        return when (request.requestType) {
            LauncherApps.PinItemRequest.REQUEST_TYPE_SHORTCUT -> pinShortcut(request)
            LauncherApps.PinItemRequest.REQUEST_TYPE_APPWIDGET -> {
                widgetAdder.addPinned(request, currentPage())
                false
            }
            else -> false
        }
    }

    private fun failed(@StringRes message: Int = R.string.pin_failed): Boolean {
        notify(message)
        return false
    }

    private fun pinShortcut(request: LauncherApps.PinItemRequest): Boolean {
        val info = request.shortcutInfo ?: return failed()
        val serial = systemCallOr<Long?>(fallback = null) { userManager.getSerialNumberForUser(info.userHandle) }
            ?: return failed()
        val tileId = shortcutTileId(info.`package`, info.id, serial)
        val page = currentPage()
        // Room is checked before accepting: an app told yes would believe the shortcut is on Home.
        val plan = planShortcutPin(currentHome(), tileId, page)
        if (plan == ShortcutPinPlan.NoRoom) return failed(R.string.action_add_to_home_no_room)
        if (!acceptRequest(request)) return failed()
        if (plan is ShortcutPinPlan.Place) {
            updateHome { home ->
                (planShortcutPin(home, tileId, page) as? ShortcutPinPlan.Place)?.home ?: home
            }
            onShortcutPinned()
        }
        notify(R.string.pin_added)
        return true
    }

    private fun acceptRequest(request: LauncherApps.PinItemRequest): Boolean =
        systemCallOr(fallback = false, onFailure = { error -> Log.w(TAG, "Cannot accept the pin request", error) }) {
            request.isValid && request.accept()
        }

    private fun describe(request: LauncherApps.PinItemRequest): PinOffer? =
        systemCallOr<PinOffer?>(fallback = null, onFailure = { error -> Log.w(TAG, "Cannot describe the pin request", error) }) {
            when (request.requestType) {
                LauncherApps.PinItemRequest.REQUEST_TYPE_SHORTCUT -> request.shortcutInfo?.let(::describeShortcut)
                LauncherApps.PinItemRequest.REQUEST_TYPE_APPWIDGET -> describeWidget(request)
                else -> null
            }
        }

    private fun describeShortcut(info: ShortcutInfo): PinOffer {
        val density = activity.resources.displayMetrics.densityDpi
        val icon = systemCallOr<Drawable?>(fallback = null) { launcherApps.getShortcutIconDrawable(info, density) }
        return PinOffer(
            kind = PinKind.Shortcut,
            label = shortcutLabel(info.shortLabel, info.longLabel) ?: info.`package`,
            appLabel = appLabel(info.`package`, info.userHandle),
            icon = icon?.let(::iconBitmap),
        )
    }

    private fun describeWidget(request: LauncherApps.PinItemRequest): PinOffer? {
        val info = request.getAppWidgetProviderInfo(activity) ?: return null
        val density = activity.resources.displayMetrics.densityDpi
        val preview = systemCallOr<Drawable?>(fallback = null) { info.loadPreviewImage(activity, density) }
        val icon = systemCallOr<Drawable?>(fallback = null) { info.loadIcon(activity, density) }
        return PinOffer(
            kind = PinKind.Widget,
            label = info.loadLabel(activity.packageManager),
            appLabel = appLabel(info.provider.packageName, info.profile),
            icon = icon?.let(::iconBitmap),
            preview = preview?.let(::previewBitmap),
        )
    }

    private fun appLabel(packageName: String, user: UserHandle): String = systemCallOr(fallback = packageName) {
        activity.packageManager.getApplicationLabel(launcherApps.getApplicationInfo(packageName, 0, user)).toString()
    }

    private fun iconBitmap(drawable: Drawable): ImageBitmap {
        val sizePx = (ICON_DP * activity.resources.displayMetrics.density).toInt()
        return drawable.toBitmap(sizePx, sizePx).asImageBitmap()
    }

    /** The preview at its own aspect, no wider than the sheet shows it. */
    private fun previewBitmap(drawable: Drawable): ImageBitmap? {
        val width = drawable.intrinsicWidth
        val height = drawable.intrinsicHeight
        if (width <= 0 || height <= 0) return null
        val maxPx = PREVIEW_MAX_DP * activity.resources.displayMetrics.density
        val scale = minOf(1f, maxPx / width)
        return drawable.toBitmap((width * scale).toInt().coerceAtLeast(1), (height * scale).toInt().coerceAtLeast(1)).asImageBitmap()
    }
}
