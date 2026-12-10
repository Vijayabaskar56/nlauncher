package com.vijayabaskar.nlauncher.icons

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.os.UserHandle
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.settings.IconRef
import com.vijayabaskar.nlauncher.settings.IconShape
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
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
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/** Icon packs announce themselves with one of these; each also appears in the manifest's `<queries>`. */
private val ICON_PACK_ACTIONS = listOf(
    "org.adw.launcher.THEMES",
    "com.novalauncher.THEME",
    "com.gau.go.launcherex.theme",
)

/** The cache may hold this fraction of the heap: about 400 icons at 144px on a 256 MB heap. */
private const val CACHE_HEAP_DIVISOR = 8
private const val PACKAGE_EVENT_BUFFER = 64
private const val EVENT_THREAD_NAME = "icon-package-events"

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
    private val cache = ByteBoundedLruCache<IconCacheKey, Bitmap>(
        maxBytes = Runtime.getRuntime().maxMemory() / CACHE_HEAP_DIVISOR,
    ) { bitmap -> bitmap.allocationByteCount.toLong() }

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

    override suspend fun loadIcon(app: InstalledApp, sizePx: Int, style: IconStyle, override: IconRef?): ImageBitmap? {
        if (sizePx <= 0) return null
        val bitmap = withContext(Dispatchers.IO) { orNullOnFailure { appBitmap(app, sizePx, style, override) } }
        return bitmap?.asImageBitmap()
    }

    override suspend fun packIcons(packPackage: String): List<IconRef> = withContext(Dispatchers.IO) {
        orNullOnFailure {
            packs.get(packPackage)?.pickerDrawables?.map { name -> IconRef(packPackage, name) }
        }.orEmpty()
    }

    override suspend fun loadPackIcon(icon: IconRef, sizePx: Int): ImageBitmap? {
        if (sizePx <= 0) return null
        val bitmap = withContext(Dispatchers.IO) { orNullOnFailure { packIconBitmap(icon, sizePx) } }
        return bitmap?.asImageBitmap()
    }

    /** Stops listening for package changes and abandons pack loads in flight. */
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
        packageGeneration.incrementAndGet()
        cache.removeIf { key -> key.dependsOn(packageName) }
        packageChanges.tryEmit(packageName)
    }

    private suspend fun appBitmap(app: InstalledApp, sizePx: Int, style: IconStyle, override: IconRef?): Bitmap? {
        val generation = packageGeneration.get()
        val pack = style.settings.iconPackPackage?.let { packs.get(it) }
        val today = LocalDate.now(clock)
        val entry = pack?.index?.entryFor(app.component.packageName, app.component.className, today)
        val key = AppIconKey(
            appId = app.id,
            appPackage = app.component.packageName,
            sizePx = sizePx,
            style = style,
            override = override,
            calendarDay = (entry as? PackEntry.Calendar)?.dayOfMonth,
        )
        cache.get(key)?.let { return it }

        // A pack drawable can also fail while drawing, so each step is drawn before the next is tried.
        val drawn = overrideArt(override, sizePx, style)?.let { renderOrNull(it, sizePx, style) }
            ?: packArt(app, pack, entry, sizePx, style)?.let { renderOrNull(it, sizePx, style) }
            ?: ownArt(app, pack, sizePx, style)?.let { renderOrNull(it, sizePx, style) }
            ?: return null
        val bitmap = if (app.user == Process.myUserHandle()) {
            drawn
        } else {
            orNullOnFailure { IconPainter.badged(drawn, app.user, packageManager, appContext.resources) } ?: drawn
        }
        cache.putIf(key, bitmap) { packageGeneration.get() == generation }
        return bitmap
    }

    private suspend fun renderOrNull(art: IconArt, sizePx: Int, style: IconStyle): Bitmap? {
        currentCoroutineContext().ensureActive()
        return orNullOnFailure { IconPainter.render(art, sizePx, style.settings.shape) }
    }

    private suspend fun packIconBitmap(icon: IconRef, sizePx: Int): Bitmap? {
        val generation = packageGeneration.get()
        val key = PackIconKey(icon, sizePx)
        cache.get(key)?.let { return it }
        val drawable = packs.get(icon.packPackage)?.drawable(icon.drawableName, sizePx) ?: return null
        currentCoroutineContext().ensureActive()
        val bitmap = IconPainter.render(drawable.toArt(), sizePx, IconShape.System)
        cache.putIf(key, bitmap) { packageGeneration.get() == generation }
        return bitmap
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
        val glyph = pack.index.glyphFor(app.component.packageName)?.let { pack.drawable(it, sizePx) } ?: return null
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
