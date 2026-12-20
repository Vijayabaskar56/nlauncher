package com.vijayabaskar.nlauncher.icons

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.UserHandle
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.settings.IconRef
import com.vijayabaskar.nlauncher.settings.IconShape
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Clock
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/** Icon packs announce themselves with one of these; each also appears in the manifest's `<queries>`. */
private val ICON_PACK_ACTIONS = listOf(
    "org.adw.launcher.THEMES",
    "com.novalauncher.THEME",
    "com.gau.go.launcherex.theme",
)

/** App icons may hold this fraction of the heap: about 800 row icons at 32dp on a 256 MB heap. */
private const val APP_CACHE_HEAP_DIVISOR = 8

/** Picker icons get their own, smaller share, so browsing a pack never evicts the app list's icons. */
private const val PICKER_CACHE_HEAP_DIVISOR = 16

/** Icons drawn at once. More threads mostly queue on the same AssetManager lock. */
private const val RENDER_PARALLELISM = 4
/** Room for every app at both the grid and row size, so one style does not evict the other. */
private const val ICON_DISK_MAX_BYTES = 64L * 1024 * 1024

/** Room for every icon of a pack the size of Lawnicons, at a few kilobytes each as PNG. */
private const val PICKER_ICON_DISK_MAX_BYTES = 64L * 1024 * 1024
private const val ICON_DIRECTORY = "icons"
private const val PICKER_ICON_DIRECTORY = "picker-icons"
private const val PICKER_LIST_DIRECTORY = "icon-pickers"
private const val PACKAGE_EVENT_BUFFER = 64
private const val EVENT_THREAD_NAME = "icon-package-events"

/** A bitmap ready to draw, with the day it is valid for when it is a calendar icon. */
private class CachedIcon(
    val bitmap: Bitmap,
    /** The day of the month a calendar icon shows; null for every other icon. */
    val calendarDay: Int?,
) {
    val image: ImageBitmap = bitmap.asImageBitmap()

    fun isCurrentOn(dayOfMonth: Int): Boolean = calendarDay == null || calendarDay == dayOfMonth
}

/**
 * The launcher's [IconSource]. Create one per process: it listens for package changes from
 * construction until [close], so its parsed packs and cached bitmaps never outlive the package
 * they came from.
 */
class LauncherIconSource(
    context: Context,
    /** Decides which day a calendar icon shows. */
    private val clock: Clock = Clock.systemDefaultZone(),
) : IconSource, AutoCloseable {
    private val appContext = context.applicationContext
    private val packageManager: PackageManager = appContext.packageManager
    private val launcherApps: LauncherApps = appContext.getSystemService(LauncherApps::class.java)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val packs = PackStore(scope) { packageName -> loadPack(packageManager, packageName) }

    // Separate lanes, so opening the picker during the list's warm-up does not wait behind it.
    private val appRenderer = Dispatchers.IO.limitedParallelism(RENDER_PARALLELISM)
    private val pickerRenderer = Dispatchers.IO.limitedParallelism(RENDER_PARALLELISM)

    private val appIcons = ByteBoundedLruCache<AppIconKey, CachedIcon>(
        maxBytes = Runtime.getRuntime().maxMemory() / APP_CACHE_HEAP_DIVISOR,
    ) { icon -> icon.bitmap.allocationByteCount.toLong() }
    private val pickerIcons = ByteBoundedLruCache<PackIconKey, CachedIcon>(
        maxBytes = Runtime.getRuntime().maxMemory() / PICKER_CACHE_HEAP_DIVISOR,
    ) { icon -> icon.bitmap.allocationByteCount.toLong() }

    /** Each pack's picker list once read, so the picker opens at once the second time. */
    private val pickerLists = ConcurrentHashMap<String, List<IconRef>>()

    /** Loads in progress, so a row and the warm-up asking for the same icon draw it once. */
    private val appLoads = ConcurrentHashMap<AppIconKey, Deferred<CachedIcon?>>()
    private val disk = run {
        val buildFolder = IconDiskKeys.buildFolder(appContext.applicationInfo.sourceDir)
        IconDiskCache(
            iconDirectory = File(File(appContext.cacheDir, ICON_DIRECTORY), buildFolder),
            iconMaxBytes = ICON_DISK_MAX_BYTES,
            pickerIconDirectory = File(File(appContext.cacheDir, PICKER_ICON_DIRECTORY), buildFolder),
            pickerIconMaxBytes = PICKER_ICON_DISK_MAX_BYTES,
            pickerListDirectory = File(appContext.cacheDir, PICKER_LIST_DIRECTORY),
        )
    }

    /** APK paths by "package@user serial", read once per package until it changes. */
    private val appVersions = ConcurrentHashMap<String, String>()
    private val packVersions = ConcurrentHashMap<String, String>()

    /** Bumped on every package change, so a load that straddles one does not cache what it drew. */
    private val packageGeneration = AtomicLong()
    private val packageChanges = MutableSharedFlow<String>(
        extraBufferCapacity = PACKAGE_EVENT_BUFFER,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    private val closed = AtomicBoolean(false)
    private val eventThread = HandlerThread(EVENT_THREAD_NAME).apply { start() }

    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            intent.data?.schemeSpecificPart?.let(::onPackageChanged)
        }
    }

    // The broadcast covers this user, including packs without a launcher activity; this covers the
    // apps in a work profile, which the broadcast does not reach.
    private val launcherAppsCallback = object : LauncherApps.Callback() {
        override fun onPackageAdded(packageName: String, user: UserHandle) = onPackageChanged(packageName)

        override fun onPackageRemoved(packageName: String, user: UserHandle) = onPackageChanged(packageName)

        override fun onPackageChanged(packageName: String, user: UserHandle) = onPackageChanged(packageName)

        override fun onPackagesAvailable(packageNames: Array<String>, user: UserHandle, replacing: Boolean) {
            packageNames.forEach(::onPackageChanged)
        }

        override fun onPackagesUnavailable(packageNames: Array<String>, user: UserHandle, replacing: Boolean) {
            packageNames.forEach(::onPackageChanged)
        }
    }

    init {
        val eventHandler = Handler(eventThread.looper)
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(
            appContext,
            packageReceiver,
            filter,
            null,
            eventHandler,
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        launcherApps.registerCallback(launcherAppsCallback, eventHandler)
    }

    override val iconPacks: Flow<List<IconPack>> = packageChanges
        .map { }
        .onStart { emit(Unit) }
        .conflate()
        .map { queryIconPacks() }
        .flowOn(Dispatchers.IO)

    override fun cachedIcon(app: InstalledApp, sizePx: Int, style: IconStyle, override: IconRef?): ImageBitmap? =
        appIcons.get(appIconKey(app, sizePx, style, override))?.takeIf { it.isCurrentOn(today().dayOfMonth) }?.image

    override suspend fun loadIcon(app: InstalledApp, sizePx: Int, style: IconStyle, override: IconRef?): ImageBitmap? {
        if (sizePx <= 0) return null
        val key = appIconKey(app, sizePx, style, override)
        appIcons.get(key)?.takeIf { it.isCurrentOn(today().dayOfMonth) }?.let { return it.image }
        return sharedLoad(key) { orNullOnFailure { produceAppIcon(app, key) } }?.image
    }

    override suspend fun packIcons(packPackage: String): List<IconRef> {
        pickerLists[packPackage]?.let { return it }
        return withContext(Dispatchers.IO) {
            val generation = packageGeneration.get()
            val icons = orNullOnFailure { pickerNames(packPackage)?.map { name -> IconRef(packPackage, name) } }
                ?: return@withContext emptyList()
            synchronized(pickerLists) {
                if (packageGeneration.get() == generation) pickerLists[packPackage] = icons
            }
            icons
        }
    }

    override fun cachedPackIcon(icon: IconRef, sizePx: Int): ImageBitmap? = pickerIcons.get(PackIconKey(icon, sizePx))?.image

    override suspend fun loadPackIcon(icon: IconRef, sizePx: Int): ImageBitmap? {
        if (sizePx <= 0) return null
        cachedPackIcon(icon, sizePx)?.let { return it }
        return withContext(pickerRenderer) { orNullOnFailure { packIcon(icon, sizePx) } }?.image
    }

    /** Trims the disk cache to its budget, off the first-frame path. */
    fun trimDiskCache() {
        scope.launch { disk.trim() }
    }

    /** Stops listening for package changes and abandons loads in flight. */
    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        appContext.unregisterReceiver(packageReceiver)
        launcherApps.unregisterCallback(launcherAppsCallback)
        eventThread.quitSafely()
        scope.cancel()
    }

    private fun onPackageChanged(packageName: String) {
        // Order matters: a load that read the old pack either sees the new generation before it
        // caches, or caches first and is swept by removeIf, which runs after the bump.
        packs.invalidate(packageName)
        packVersions.remove(packageName)
        appVersions.keys.removeIf { key -> key.startsWith("$packageName@") }
        packageGeneration.incrementAndGet()
        synchronized(pickerLists) { pickerLists.remove(packageName) }
        appIcons.removeIf { key -> key.dependsOn(packageName) }
        pickerIcons.removeIf { key -> key.dependsOn(packageName) }
        packageChanges.tryEmit(packageName)
    }

    private fun today(): LocalDate = LocalDate.now(clock)

    private fun appIconKey(app: InstalledApp, sizePx: Int, style: IconStyle, override: IconRef?) =
        AppIconKey(app.id, app.component.packageName, sizePx, style, override)

    /**
     * Runs [produce] once for every caller asking for [key] at the same time. The load runs in
     * [scope], so a row scrolled away stops waiting without cancelling it for the warm-up.
     */
    private suspend fun sharedLoad(key: AppIconKey, produce: suspend () -> CachedIcon?): CachedIcon? {
        val created = scope.async(appRenderer, CoroutineStart.LAZY) { produce() }
        val running = appLoads.putIfAbsent(key, created)
        val pending = if (running != null) {
            created.cancel()
            running
        } else {
            created.invokeOnCompletion { appLoads.remove(key, created) }
            created.start()
            created
        }
        return try {
            pending.await()
        } catch (cancelled: CancellationException) {
            currentCoroutineContext().ensureActive()
            null
        }
    }

    private suspend fun produceAppIcon(app: InstalledApp, key: AppIconKey): CachedIcon? {
        val generation = packageGeneration.get()
        val today = today()
        val diskName = diskName(app, key)
        val stored = diskName?.let(disk::readIcon)?.takeIf { it.calendarDay == null || it.calendarDay == today.dayOfMonth }
        val icon = if (stored != null) {
            CachedIcon(stored.toBitmap(), stored.calendarDay)
        } else {
            val (bitmap, calendarDay) = renderAppIcon(app, key, today) ?: return null
            if (diskName != null && packageGeneration.get() == generation) {
                bitmap.toStoredIcon(calendarDay)?.let { disk.writeIcon(diskName, it) }
            }
            CachedIcon(bitmap, calendarDay)
        }
        // Starts the upload to the GPU now, so the first frame that shows the icon does not pay for it.
        icon.bitmap.prepareToDraw()
        appIcons.putIf(key, icon) { packageGeneration.get() == generation }
        return icon
    }

    /** Null when a version cannot be read, which leaves that icon out of the disk cache. */
    private fun diskName(app: InstalledApp, key: AppIconKey): String? {
        val appVersion = appVersion(app) ?: return null
        val packVersion = key.style.settings.iconPackPackage?.let { pack -> packVersion(pack) ?: return null }
        val overrideVersion = key.override?.let { override -> packVersion(override.packPackage) ?: return null }
        return IconDiskKeys.appIcon(key, IconSourceVersions(appVersion, packVersion, overrideVersion), environment())
    }

    private fun environment(): IconEnvironment {
        val configuration = appContext.resources.configuration
        return IconEnvironment(
            launcherBuild = appContext.applicationInfo.sourceDir,
            systemBuild = Build.FINGERPRINT,
            densityDpi = configuration.densityDpi,
            isNight = configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES,
        )
    }

    private fun appVersion(app: InstalledApp): String? {
        val key = "${app.component.packageName}@${app.userSerial}"
        appVersions[key]?.let { return it }
        val version = orNullOnFailure {
            launcherApps.getApplicationInfo(app.component.packageName, 0, app.user)?.sourceDir
        } ?: return null
        appVersions[key] = version
        return version
    }

    private fun packVersion(packPackage: String): String? {
        packVersions[packPackage]?.let { return it }
        val version = orNullOnFailure { packageManager.getApplicationInfo(packPackage, 0).sourceDir } ?: return null
        packVersions[packPackage] = version
        return version
    }

    /** The drawn icon and, for a pack's calendar icon, the day it shows. */
    private suspend fun renderAppIcon(app: InstalledApp, key: AppIconKey, today: LocalDate): Pair<Bitmap, Int?>? {
        val style = key.style
        val sizePx = key.sizePx
        val pack = style.settings.iconPackPackage?.let { packs.get(it) }
        val entry = pack?.index?.entryFor(app.component.packageName, app.component.className, today)

        // A pack drawable can also fail while drawing, so each step is drawn before the next is tried.
        val drawn = overrideArt(key.override, sizePx, style)?.let { renderOrNull(it, sizePx, style) }
            ?: packArt(app, pack, entry, sizePx, style)?.let { renderOrNull(it, sizePx, style) }
            ?: ownArt(app, pack, sizePx, style)?.let { renderOrNull(it, sizePx, style) }
            ?: return null
        // Badged in the theme's own colours, so the badge follows light and dark like a themed icon.
        val bitmap = orNullOnFailure {
            ProfileBadge.draw(drawn, app.profile, plateArgb = style.themedForegroundArgb, glyphArgb = style.themedBackgroundArgb)
        } ?: drawn
        return bitmap to (entry as? PackEntry.Calendar)?.dayOfMonth
    }

    private suspend fun renderOrNull(art: IconArt, sizePx: Int, style: IconStyle): Bitmap? {
        currentCoroutineContext().ensureActive()
        return orNullOnFailure { IconPainter.render(art, sizePx, style.settings.shape) }
    }

    /**
     * A picker cell's icon, from disk when it was drawn before. Reading a small PNG back is several
     * times faster than inflating a pack's vector drawable, so a second browse keeps up with a fling.
     */
    private suspend fun packIcon(icon: IconRef, sizePx: Int): CachedIcon? {
        val generation = packageGeneration.get()
        val key = PackIconKey(icon, sizePx)
        val diskName = packVersion(icon.packPackage)?.let { version ->
            IconDiskKeys.packIcon(icon, sizePx, version, environment())
        }
        val bitmap = diskName?.let(disk::readPickerIcon) ?: run {
            val drawable = packs.get(icon.packPackage)?.drawable(icon.drawableName, sizePx) ?: return null
            currentCoroutineContext().ensureActive()
            val drawn = IconPainter.render(drawable.toArt(), sizePx, IconShape.System)
            if (diskName != null && packageGeneration.get() == generation) disk.writePickerIcon(diskName, drawn)
            drawn
        }
        val cached = CachedIcon(bitmap, calendarDay = null)
        cached.bitmap.prepareToDraw()
        pickerIcons.putIf(key, cached) { packageGeneration.get() == generation }
        return cached
    }

    /**
     * The picker's drawables, from disk when this version of the pack was listed before. Listing
     * means checking that every name exists, which takes seconds on a pack of ten thousand.
     */
    private suspend fun pickerNames(packPackage: String): List<String>? {
        val fileName = packVersion(packPackage)?.let { version ->
            IconDiskKeys.pickerList(packPackage, version, appContext.applicationInfo.sourceDir)
        }
        fileName?.let(disk::readPickerList)?.let { return it }
        val generation = packageGeneration.get()
        val names = packs.get(packPackage)?.pickerDrawables ?: return null
        if (fileName != null && packageGeneration.get() == generation) disk.writePickerList(packPackage, fileName, names)
        return names
    }

    private suspend fun overrideArt(override: IconRef?, sizePx: Int, style: IconStyle): IconArt? {
        if (override == null) return null
        val pack = packs.get(override.packPackage) ?: return null
        val drawable = pack.drawable(override.drawableName, sizePx) ?: return null
        return orNullOnFailure { packDrawableArt(pack, drawable, style) }
    }

    private fun packArt(app: InstalledApp, pack: LoadedPack?, entry: PackEntry?, sizePx: Int, style: IconStyle): IconArt? {
        if (pack == null) return null
        val entryDrawable = entry?.let { pack.drawable(it.drawableName, sizePx) }
        if (entryDrawable != null) return orNullOnFailure { packDrawableArt(pack, entryDrawable, style) }
        // A themed pack also maps whole packages to a glyph, which catches activities its appfilter
        // does not name. Those glyphs only make sense tinted, so they apply only to themed icons.
        if (!style.settings.themedIcons) return null
        val glyph = pack.glyph(app.component.packageName, sizePx) ?: return null
        return orNullOnFailure { IconPainter.glyphArt(glyph, style) }
    }

    private fun ownArt(app: InstalledApp, pack: LoadedPack?, sizePx: Int, style: IconStyle): IconArt? {
        val icon = orNullOnFailure { ownIcon(app) } ?: return null
        if (style.settings.themedIcons) {
            orNullOnFailure { IconPainter.monochromeArt(icon, style) }?.let { return it }
        }
        val treatment = pack?.index?.treatment
        if (pack != null && treatment != null && !treatment.isEmpty) {
            orNullOnFailure { treatedArt(app, icon, pack, treatment, sizePx) }?.let { return it }
        }
        return icon.toArt()
    }

    private fun packDrawableArt(pack: LoadedPack, drawable: Drawable, style: IconStyle): IconArt = when {
        !style.settings.themedIcons -> drawable.toArt()
        pack.index.isThemedPack -> IconPainter.themedPackArt(drawable, style)
        else -> IconPainter.monochromeArt(drawable, style) ?: drawable.toArt()
    }

    private fun treatedArt(app: InstalledApp, icon: Drawable, pack: LoadedPack, treatment: IconTreatment, sizePx: Int): IconArt {
        fun pick(names: List<String>): Drawable? = names.pickFor(app.id)?.let { pack.drawable(it, sizePx) }
        val bitmap = IconPainter.applyTreatment(
            base = icon,
            sizePx = sizePx,
            scale = treatment.scale,
            back = pick(treatment.backs),
            mask = pick(treatment.masks),
            upon = pick(treatment.upons),
        )
        return IconArt.Legacy(pack.bitmapDrawable(bitmap))
    }

    /** The app's own icon without the work badge, which is added after shaping. */
    private fun ownIcon(app: InstalledApp): Drawable? {
        val intent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(app.component)
        val activity = launcherApps.resolveActivity(intent, app.user) ?: return null
        return activity.getIcon(appContext.resources.displayMetrics.densityDpi)
    }

    private fun queryIconPacks(): List<IconPack> = orNullOnFailure {
        ICON_PACK_ACTIONS
            .flatMap { action -> queryActivities(Intent(action)) }
            .map { resolved -> resolved.activityInfo.applicationInfo }
            .distinctBy { info -> info.packageName }
            .map { info -> IconPack(info.packageName, info.loadLabel(packageManager).toString()) }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { pack -> pack.label })
    }.orEmpty()

    private fun queryActivities(intent: Intent): List<ResolveInfo> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION") // The flags overload only exists from Android 13.
            packageManager.queryIntentActivities(intent, 0)
        }
}
