package com.vijayabaskar.nlauncher.apps

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherApps
import android.content.pm.LauncherApps.ShortcutQuery
import android.content.pm.ShortcutInfo
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.vijayabaskar.nlauncher.icons.ByteBoundedLruCache
import com.vijayabaskar.nlauncher.icons.IconPainter
import com.vijayabaskar.nlauncher.icons.toArt
import com.vijayabaskar.nlauncher.settings.IconShape
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

private const val TAG = "ShortcutRepository"

/** The shortcuts search offers. Pinned-only shortcuts are left out: they belong on a home grid, which this launcher does not have. */
private const val LISTED_SHORTCUTS = ShortcutQuery.FLAG_MATCH_DYNAMIC or ShortcutQuery.FLAG_MATCH_MANIFEST

/** Finds one shortcut again for its icon, whichever kind it has become since the list was read. */
private const val ANY_SHORTCUT = LISTED_SHORTCUTS or ShortcutQuery.FLAG_MATCH_PINNED

/** About forty row icons at xxxhdpi. Shortcut rows appear only while typing, a few at a time. */
private const val ICON_CACHE_BYTES = 8L * 1024 * 1024

/** Shortcut icons are inflated from other apps' resources; two at a time leaves the rest of the app responsive. */
private const val ICON_RENDER_PARALLELISM = 2

/** One shortcut [AppShortcut] came from, with the platform object needed to draw its icon. */
private typealias ShortcutRow = KeptShortcut<ShortcutInfo>

/** One shortcut an app offers, such as "New incognito tab". */
data class AppShortcut(
    val packageName: String,
    val shortcutId: String,
    val user: UserHandle,
    /** The user's serial number, which stays the same across reboots, unlike the handle. */
    val userSerial: Long,
    val label: String,
    /** The activity the shortcut belongs to, when the app names one. It matches `InstalledApp.component`. */
    val activity: ComponentName?,
) {
    /** Stable across restarts, so the usage history can refer to a shortcut by it. */
    val id: String = "shortcut:$packageName/$shortcutId@$userSerial"
}

/**
 * Reads the shortcuts apps publish. Android gives them only to the current Home app, so every
 * call must cope with this app not being it: each one checks, and treats a refusal as no shortcuts.
 * This is the Home app, so nothing here may throw into its caller.
 */
class ShortcutRepository(context: Context) {
    private val appContext = context.applicationContext
    private val launcherApps: LauncherApps = appContext.getSystemService(LauncherApps::class.java)
    private val userManager: UserManager = appContext.getSystemService(UserManager::class.java)

    /** A signal to read again. Only the latest matters, so a burst of changes costs one read. */
    private val readRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    private val iconRenderer = Dispatchers.IO.limitedParallelism(ICON_RENDER_PARALLELISM)
    private val icons = ByteBoundedLruCache<ShortcutIconKey, ImageBitmap>(ICON_CACHE_BYTES) { icon ->
        icon.asAndroidBitmap().allocationByteCount.toLong()
    }

    /** Bumped on every change, so an icon drawn before a change is not cached after the change dropped it. */
    private val iconGeneration = AtomicLong()

    /** The platform objects of the last read, by [AppShortcut.id]; icons are drawn from these. */
    @Volatile
    private var latestInfos: Map<String, ShortcutInfo> = emptyMap()

    private val isListening = AtomicBoolean(false)
    private val isClosed = AtomicBoolean(false)

    private val callback = object : LauncherApps.Callback() {
        override fun onShortcutsChanged(packageName: String, shortcuts: MutableList<ShortcutInfo>, user: UserHandle) {
            onShortcutsMayHaveChanged(packageName)
        }

        override fun onPackageAdded(packageName: String, user: UserHandle) {
            onShortcutsMayHaveChanged(packageName)
        }

        override fun onPackageRemoved(packageName: String, user: UserHandle) {
            onShortcutsMayHaveChanged(packageName)
        }

        override fun onPackageChanged(packageName: String, user: UserHandle) {
            onShortcutsMayHaveChanged(packageName)
        }

        override fun onPackagesAvailable(packageNames: Array<String>, user: UserHandle, replacing: Boolean) {
            packageNames.forEach(::onShortcutsMayHaveChanged)
        }

        override fun onPackagesUnavailable(packageNames: Array<String>, user: UserHandle, replacing: Boolean) {
            packageNames.forEach(::onShortcutsMayHaveChanged)
        }
    }

    /** Every shortcut of every app; empty while this app is not the Home app. */
    val shortcuts: Flow<List<AppShortcut>> = readRequests
        // The callback is registered on first collection rather than in the constructor, which runs
        // on the main thread while the view model is built.
        .onStart {
            startListening()
            emit(Unit)
        }
        .conflate()
        .map { readShortcuts() }
        // refresh() runs every time Home comes to the front; an unchanged list must not re-rank results.
        .distinctUntilChanged()
        .flowOn(Dispatchers.IO)

    /** Reads the shortcuts again. Call it when the launcher comes to the front: the Home role may have changed. */
    fun refresh() {
        readRequests.tryEmit(Unit)
    }

    fun launch(shortcut: AppShortcut) {
        try {
            launcherApps.startShortcut(shortcut.packageName, shortcut.shortcutId, null, null, shortcut.user)
        } catch (failure: ActivityNotFoundException) {
            Log.w(TAG, "Shortcut ${shortcut.id} has no activity to open", failure)
        } catch (failure: SecurityException) {
            // Thrown when this app stopped being Home between the read and the tap.
            Log.w(TAG, "Not allowed to open shortcut ${shortcut.id}", failure)
        } catch (failure: IllegalStateException) {
            // Thrown when the shortcut's profile is locked or paused, or the shortcut was just removed.
            Log.w(TAG, "Cannot open shortcut ${shortcut.id} now", failure)
        }
    }

    /** The shortcut's own icon at [sizePx] square, or null when it has none or it cannot be read. */
    suspend fun loadIcon(shortcut: AppShortcut, sizePx: Int): ImageBitmap? {
        val key = iconKey(shortcut, sizePx)
        icons.get(key)?.let { return it }
        return withContext(iconRenderer) {
            val generation = iconGeneration.get()
            val icon = try {
                renderIcon(shortcut, sizePx)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                // The drawable is inflated from another app's resources, which can fail in any way.
                Log.w(TAG, "Cannot draw the icon of shortcut ${shortcut.id}", failure)
                null
            }
            icon?.also { icons.putIf(key, it) { iconGeneration.get() == generation } }
        }
    }

    /** [loadIcon]'s result if it is in memory; cheap enough to call while composing. */
    fun cachedIcon(shortcut: AppShortcut, sizePx: Int): ImageBitmap? = icons.get(iconKey(shortcut, sizePx))

    /** Stops listening for shortcut changes. */
    fun close() {
        if (!isClosed.compareAndSet(false, true)) return
        if (isListening.get()) launcherApps.unregisterCallback(callback)
    }

    private fun startListening() {
        if (isClosed.get() || !isListening.compareAndSet(false, true)) return
        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
    }

    private fun onShortcutsMayHaveChanged(packageName: String) {
        // Order matters: a load that read the old icon either sees the new generation before it
        // caches, or caches first and is swept by removeIf, which runs after the bump.
        iconGeneration.incrementAndGet()
        icons.removeIf { key -> key.dependsOn(packageName) }
        refresh()
    }

    private fun readShortcuts(): List<AppShortcut> {
        if (isClosed.get() || !hasHostPermission()) {
            latestInfos = emptyMap()
            return emptyList()
        }
        val rows = launcherApps.profiles.flatMap(::readProfile)
        val shortcuts = rows.map { row -> row.toAppShortcut() }
        latestInfos = shortcuts.zip(rows).associate { (shortcut, row) -> shortcut.id to row.record.source }
        return shortcuts
    }

    /**
     * Reads one profile at a time, so a locked or paused work profile, which throws, leaves the
     * personal profile's shortcuts in place.
     */
    private fun readProfile(user: UserHandle): List<ShortcutRow> {
        val infos = queryShortcuts(ShortcutQuery().setQueryFlags(LISTED_SHORTCUTS), user) ?: return emptyList()
        val userSerial = userManager.getSerialNumberForUser(user)
        return keptShortcuts(infos.map { info -> info.toRecord(userSerial) })
    }

    /**
     * Null when Android refuses. It throws [SecurityException] once this app is no longer Home and
     * [IllegalStateException] while the profile is locked, and may return null instead of a list.
     */
    private fun queryShortcuts(query: ShortcutQuery, user: UserHandle): List<ShortcutInfo>? = try {
        launcherApps.getShortcuts(query, user)
    } catch (failure: SecurityException) {
        Log.w(TAG, "Not allowed to read shortcuts", failure)
        null
    } catch (failure: IllegalStateException) {
        Log.w(TAG, "Shortcuts of a locked profile cannot be read", failure)
        null
    }

    private fun hasHostPermission(): Boolean = try {
        launcherApps.hasShortcutHostPermission()
    } catch (failure: SecurityException) {
        false
    } catch (failure: IllegalStateException) {
        false
    }

    private fun renderIcon(shortcut: AppShortcut, sizePx: Int): ImageBitmap? {
        val info = latestInfos[shortcut.id] ?: findShortcut(shortcut) ?: return null
        val density = appContext.resources.displayMetrics.densityDpi
        val drawable = launcherApps.getShortcutIconDrawable(info, density) ?: return null
        // The device's own mask rather than the user's shape: the repository is not told the icon
        // style, and the shaped path sets legacy icons on a white plate, while a legacy shortcut
        // icon usually brings its own coloured circle.
        val drawn = IconPainter.render(drawable.toArt(), sizePx, IconShape.System)
        val bitmap = if (shortcut.user == Process.myUserHandle()) {
            drawn
        } else {
            // A work profile's shortcuts carry the briefcase badge, as its apps' icons do.
            IconPainter.badged(drawn, shortcut.user, appContext.packageManager, appContext.resources)
        }
        // Starts the upload to the GPU now, so the first frame that shows the icon does not pay for it.
        bitmap.prepareToDraw()
        return bitmap.asImageBitmap()
    }

    /** The shortcut asked for by its id, for an icon wanted before the list that named it was read. */
    private fun findShortcut(shortcut: AppShortcut): ShortcutInfo? {
        val query = ShortcutQuery()
            .setPackage(shortcut.packageName)
            .setShortcutIds(listOf(shortcut.shortcutId))
            .setQueryFlags(ANY_SHORTCUT)
        return queryShortcuts(query, shortcut.user)?.firstOrNull()
    }

    private fun iconKey(shortcut: AppShortcut, sizePx: Int) = ShortcutIconKey(shortcut.id, shortcut.packageName, sizePx)
}

private fun ShortcutInfo.toRecord(userSerial: Long) = ShortcutRecord(
    packageName = `package`,
    shortcutId = id,
    userSerial = userSerial,
    isDeclaredInManifest = isDeclaredInManifest,
    rank = rank,
    isEnabled = isEnabled,
    shortLabel = shortLabel,
    longLabel = longLabel,
    source = this,
)

private fun ShortcutRow.toAppShortcut() = AppShortcut(
    packageName = record.packageName,
    shortcutId = record.shortcutId,
    user = record.source.userHandle,
    userSerial = record.userSerial,
    label = label,
    activity = record.source.activity,
)
