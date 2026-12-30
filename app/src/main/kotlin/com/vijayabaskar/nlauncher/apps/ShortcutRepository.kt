package com.vijayabaskar.nlauncher.apps

import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherApps
import android.content.pm.LauncherApps.ShortcutQuery
import android.content.pm.ShortcutInfo
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.os.UserManager
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.vijayabaskar.nlauncher.icons.ByteBoundedLruCache
import com.vijayabaskar.nlauncher.icons.IconPainter
import com.vijayabaskar.nlauncher.icons.IconStyle
import com.vijayabaskar.nlauncher.icons.ProfileBadge
import com.vijayabaskar.nlauncher.icons.toArt
import com.vijayabaskar.nlauncher.settings.IconShape
import com.vijayabaskar.nlauncher.system.attemptSystemCall
import com.vijayabaskar.nlauncher.system.systemCallOr
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

private const val TAG = "ShortcutRepository"

/** The shortcuts search offers. Pinned-only shortcuts are left out: they show as Home tiles, through [ShortcutRepository.pinnedShortcuts]. */
private const val LISTED_SHORTCUTS = ShortcutQuery.FLAG_MATCH_DYNAMIC or ShortcutQuery.FLAG_MATCH_MANIFEST

/** Finds one shortcut again for its icon, whichever kind it has become since the list was read. */
private const val ANY_SHORTCUT = LISTED_SHORTCUTS or ShortcutQuery.FLAG_MATCH_PINNED

/** About forty row icons at xxxhdpi. Shortcut rows appear only while typing, a few at a time. */
private const val ICON_CACHE_BYTES = 8L * 1024 * 1024

/** Shortcut icons are inflated from other apps' resources; two at a time leaves the rest of the app responsive. */
private const val ICON_RENDER_PARALLELISM = 2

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
    val profile: ProfileKind = ProfileKind.Personal,
) {
    /** Stable across restarts, so the usage history can refer to a shortcut by it. */
    val id: String = shortcutTileId(packageName, shortcutId, userSerial)

    fun belongsTo(app: InstalledApp): Boolean = packageName == app.component.packageName && userSerial == app.userSerial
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

    /**
     * When to read again: a change or a refresh, and every profile change, since a private space's
     * shortcuts can be read only once it is unlocked and no shortcut callback says when.
     */
    private val readSignals: Flow<Unit> = merge(readRequests, profileChanges(appContext).drop(1))

    /** Every shortcut of every app; empty while this app is not the Home app. */
    val shortcuts: Flow<List<AppShortcut>> = readSignals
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

    /**
     * The shortcuts other apps pinned to this launcher, which Home draws as tiles. Empty while this
     * app is not the Home app, and without a locked profile's shortcuts, which cannot be read.
     */
    val pinnedShortcuts: Flow<List<AppShortcut>> = readSignals
        .onStart {
            startListening()
            emit(Unit)
        }
        .conflate()
        .map { readPinnedShortcuts() }
        .distinctUntilChanged()
        .flowOn(Dispatchers.IO)

    /** Reads the shortcuts again. Call it when the launcher comes to the front: the Home role may have changed. */
    fun refresh() {
        readRequests.tryEmit(Unit)
    }

    fun launch(shortcut: AppShortcut, origin: LaunchOrigin? = null): Boolean =
        attemptSystemCall(onFailure = { failure ->
            // A stale shortcut, a locked profile, a lost Home role or a binder failure all land here.
            Log.w(TAG, "Cannot open shortcut ${shortcut.id} now", failure)
        }) {
            launcherApps.startShortcut(shortcut.packageName, shortcut.shortcutId, origin?.bounds, origin?.options, shortcut.user)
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
    @Synchronized
    fun close() {
        if (!isClosed.compareAndSet(false, true)) return
        if (isListening.get()) {
            attemptSystemCall(onFailure = { failure -> Log.w(TAG, "Cannot stop listening for shortcuts", failure) }) {
                launcherApps.unregisterCallback(callback)
            }
        }
    }

    // Synchronized with close(): the first collection starts on a background thread, and must not
    // register after close() has decided there is nothing to unregister.
    @Synchronized
    private fun startListening() {
        if (isClosed.get() || !isListening.compareAndSet(false, true)) return
        val registered = attemptSystemCall(onFailure = { failure ->
            Log.w(TAG, "Cannot listen for shortcut changes", failure)
        }) {
            launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
        }
        if (!registered) isListening.set(false)
    }

    private fun onShortcutsMayHaveChanged(packageName: String) {
        // Order matters: a load that read the old icon either sees the new generation before it
        // caches, or caches first and is swept by removeIf, which runs after the bump.
        iconGeneration.incrementAndGet()
        icons.removeIf { key -> key.dependsOn(packageName) }
        refresh()
    }

    private fun readShortcuts(): List<AppShortcut> =
        systemCallOr(fallback = emptyList(), onFailure = { failure ->
            Log.w(TAG, "Cannot read shortcuts", failure)
        }) {
            if (isClosed.get() || !hasHostPermission()) return@systemCallOr emptyList()
            val profiles = systemCallOr(fallback = emptyList(), onFailure = { failure ->
                Log.w(TAG, "Cannot read the profiles list", failure)
            }) { launcherApps.profiles }
            val kinds = profiles.associate { user ->
                userManager.getSerialNumberForUser(user) to profileKindOf(launcherApps, user)
            }
            keptShortcuts(profiles.flatMap(::readProfile)).map { row ->
                row.toAppShortcut(kinds[row.record.userSerial] ?: ProfileKind.Personal)
            }
        }

    private fun readPinnedShortcuts(): List<AppShortcut> =
        systemCallOr(fallback = emptyList(), onFailure = { failure ->
            Log.w(TAG, "Cannot read pinned shortcuts", failure)
        }) {
            if (isClosed.get() || !hasHostPermission()) return@systemCallOr emptyList()
            val profiles = systemCallOr(fallback = emptyList(), onFailure = { failure ->
                Log.w(TAG, "Cannot read the profiles list", failure)
            }) { launcherApps.profiles }
            profiles.flatMap { user ->
                systemCallOr(fallback = emptyList(), onFailure = { failure ->
                    Log.w(TAG, "Cannot read pinned shortcuts of a profile", failure)
                }) {
                    val query = ShortcutQuery().setQueryFlags(ShortcutQuery.FLAG_MATCH_PINNED)
                    val infos = queryShortcuts(query, user) ?: return@systemCallOr emptyList()
                    val userSerial = userManager.getSerialNumberForUser(user)
                    val profile = profileKindOf(launcherApps, user)
                    infos.filter(ShortcutInfo::isEnabled).mapNotNull { info ->
                        val label = shortcutLabel(info.shortLabel, info.longLabel) ?: return@mapNotNull null
                        AppShortcut(
                            packageName = info.`package`,
                            shortcutId = info.id,
                            user = user,
                            userSerial = userSerial,
                            label = label,
                            activity = info.activity,
                            profile = profile,
                        )
                    }
                }
            }
        }

    /**
     * Reads one profile at a time, so a locked or paused work profile, which throws, leaves the
     * personal profile's shortcuts in place.
     */
    private fun readProfile(user: UserHandle): List<ShortcutRecord<ShortcutInfo>> =
        systemCallOr(fallback = emptyList(), onFailure = { failure ->
            Log.w(TAG, "Cannot read shortcuts of a profile", failure)
        }) {
            val infos = queryShortcuts(ShortcutQuery().setQueryFlags(LISTED_SHORTCUTS), user) ?: return@systemCallOr emptyList()
            val userSerial = userManager.getSerialNumberForUser(user)
            infos.map { info -> info.toRecord(userSerial) }
        }

    /**
     * Null when Android refuses. It throws [SecurityException] once this app is no longer Home and
     * [IllegalStateException] while the profile is locked, and may return null instead of a list.
     */
    private fun queryShortcuts(query: ShortcutQuery, user: UserHandle): List<ShortcutInfo>? = try {
        launcherApps.getShortcuts(query, user)
    } catch (failure: RuntimeException) {
        Log.w(TAG, "Cannot read shortcuts now", failure)
        null
    }

    private fun hasHostPermission(): Boolean = systemCallOr(fallback = false, onFailure = { failure ->
        Log.w(TAG, "Cannot check the shortcut host role", failure)
    }) { launcherApps.hasShortcutHostPermission() }

    private fun renderIcon(shortcut: AppShortcut, sizePx: Int): ImageBitmap? {
        val info = findShortcut(shortcut) ?: return null
        val density = appContext.resources.displayMetrics.densityDpi
        val drawable = launcherApps.getShortcutIconDrawable(info, density) ?: return null
        // The device's own mask rather than the user's shape: the repository is not told the icon
        // style, and the shaped path sets legacy icons on a white plate, while a legacy shortcut
        // icon usually brings its own coloured circle.
        val drawn = IconPainter.render(drawable.toArt(), sizePx, IconShape.System)
        // A work or private profile's shortcuts carry its badge, as its apps' icons do. The
        // repository is not told the theme, so the badge takes the themed icon defaults.
        val bitmap = ProfileBadge.draw(
            drawn,
            shortcut.profile,
            plateArgb = IconStyle.DEFAULT_THEMED_FOREGROUND_ARGB,
            glyphArgb = IconStyle.DEFAULT_THEMED_BACKGROUND_ARGB,
        )
        // Starts the upload to the GPU now, so the first frame that shows the icon does not pay for it.
        bitmap.prepareToDraw()
        return bitmap.asImageBitmap()
    }

    /**
     * The shortcut as Android has it now. It is asked for afresh rather than kept from the last
     * read, so an icon drawn just after a change cannot come from the old one.
     */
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

private fun KeptShortcut<ShortcutInfo>.toAppShortcut(profile: ProfileKind) = AppShortcut(
    packageName = record.packageName,
    shortcutId = record.shortcutId,
    user = record.source.userHandle,
    userSerial = record.userSerial,
    label = label,
    activity = record.source.activity,
    profile = profile,
)
