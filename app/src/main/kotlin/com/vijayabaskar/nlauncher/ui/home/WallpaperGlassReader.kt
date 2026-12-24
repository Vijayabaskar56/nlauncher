package com.vijayabaskar.nlauncher.ui.home

import android.Manifest
import android.app.WallpaperManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.system.Os
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.vijayabaskar.nlauncher.files.hasAllFilesAccess
import com.vijayabaskar.nlauncher.system.systemCallOr
import com.vijayabaskar.nlauncher.theme.WALLPAPER_GLASS_HEIGHT
import com.vijayabaskar.nlauncher.theme.WallpaperGlass
import com.vijayabaskar.nlauncher.theme.wallpaperGlassFrom
import java.io.FileDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Whether Android gives this app the wallpaper's picture. From Android 13 only access to all files
 * does; without it Android can hand over its default wallpaper instead, so ask here first.
 */
fun canReadWallpaper(context: Context): Boolean = hasAllFilesAccess() ||
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU &&
    ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

/**
 * The glass for Home's widget plates, or null for the ordinary plates: while [enabled] is off, and
 * whenever the wallpaper has no picture to read (see [readGlass]). It lives in memory only.
 */
@Composable
fun rememberWallpaperGlass(enabled: Boolean, dimPercent: Int): WallpaperGlass? {
    if (!enabled) return null
    val glass = rememberStoredGlass()?.glass ?: return null
    return remember(glass, dimPercent) { glass.copy(dim = wallpaperDimAlpha(dimPercent)) }
}

/** Looks at the wallpaper each time Home resumes, and when Android reports a new one while it shows. */
@Composable
private fun rememberStoredGlass(): StoredGlass? {
    val context = LocalContext.current
    var looks by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(context) {
        looks++
        onPauseOrDispose {}
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
        DisposableEffect(context) {
            val manager = WallpaperManager.getInstance(context)
            val listener = WallpaperManager.OnColorsChangedListener { _, which ->
                if (which and WallpaperManager.FLAG_SYSTEM != 0) looks++
            }
            systemCallOr(Unit) { manager.addOnColorsChangedListener(listener, Handler(Looper.getMainLooper())) }
            onDispose { systemCallOr(Unit) { manager.removeOnColorsChangedListener(listener) } }
        }
    }
    var stored by remember { mutableStateOf<StoredGlass?>(null) }
    LaunchedEffect(context, looks) {
        if (looks == 0) return@LaunchedEffect
        val current = stored
        stored = withContext(Dispatchers.IO) { readGlass(context, current) }
    }
    return stored
}

/** Tells one wallpaper file from the next. Its id will not do: that changes before the new file is written. */
internal data class WallpaperFileVersion(val inode: Long, val modifiedAt: Long, val size: Long)

internal class StoredGlass(val version: WallpaperFileVersion, val glass: WallpaperGlass)

/**
 * The home wallpaper's glass, or [current] while its file is the same. Null without access, for a
 * live wallpaper, whose picture moves on from any copy, and for a phone still on its default one.
 */
internal fun readGlass(context: Context, current: StoredGlass?): StoredGlass? = systemCallOr(null) {
    val manager = WallpaperManager.getInstance(context)
    if (!canReadWallpaper(context) || manager.wallpaperInfo != null) return null
    manager.getWallpaperFile(WallpaperManager.FLAG_SYSTEM)?.use { file ->
        val stat = Os.fstat(file.fileDescriptor)
        val version = WallpaperFileVersion(stat.st_ino, stat.st_mtime, stat.st_size)
        if (version == current?.version) return current
        decodeSmall(file.fileDescriptor)?.let { picture -> StoredGlass(version, wallpaperGlassFrom(picture)) }
    }
}

/** The picture at no more than four times the height the glass is made at, so a huge one is never held in memory. */
private fun decodeSmall(file: FileDescriptor): Bitmap? {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFileDescriptor(file, null, options)
    var sample = 1
    while (options.outHeight / (sample * 2) >= WALLPAPER_GLASS_HEIGHT * 2) sample *= 2
    options.inJustDecodeBounds = false
    options.inSampleSize = sample
    return BitmapFactory.decodeFileDescriptor(file, null, options)
}
