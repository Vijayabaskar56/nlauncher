package com.vijayabaskar.nlauncher.ui

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.util.Log
import android.util.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.vijayabaskar.nlauncher.icons.ByteBoundedLruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.min

// Pictures for contact and file rows: a contact's photo thumbnail and the system's thumbnail of a
// photo or video. Each comes back square and uncropped; the row crops it to its own shape.

/** Enough for a screen of the photo grid, whose squares take about 0.7 MB each on a dense screen. */
private const val PICTURE_CACHE_BYTES = 12L * 1024 * 1024

private const val TAG = "ResultImages"

private data class PictureKey(val uri: String, val sizePx: Int)

/** Loads one picture per content URI at a size, and keeps it while there is room. */
private class ContentPictureLoader(
    private val uriOf: (ProviderResult) -> String?,
    private val read: (uri: Uri, sizePx: Int) -> Bitmap?,
) : ResultImageLoader {
    private val cache = ByteBoundedLruCache<PictureKey, ImageBitmap>(PICTURE_CACHE_BYTES) { picture ->
        picture.width.toLong() * picture.height * BYTES_PER_PIXEL
    }

    override fun cached(result: ProviderResult, sizePx: Int): ImageBitmap? =
        uriOf(result)?.let { uri -> cache.get(PictureKey(uri, sizePx)) }

    override suspend fun load(result: ProviderResult, sizePx: Int): ImageBitmap? {
        val uri = uriOf(result) ?: return null
        val key = PictureKey(uri, sizePx)
        cache.get(key)?.let { picture -> return picture }
        val picture = withContext(Dispatchers.IO) { readOrNull(Uri.parse(uri), sizePx) } ?: return null
        cache.put(key, picture)
        return picture
    }

    private fun readOrNull(uri: Uri, sizePx: Int): ImageBitmap? = try {
        read(uri, sizePx)?.let { bitmap -> squareOf(bitmap, sizePx).asImageBitmap() }
    } catch (error: Exception) {
        // A photo deleted since the search, or a revoked permission: the row keeps its glyph.
        Log.w(TAG, "Picture failed: ${error.javaClass.name}")
        null
    }

    private companion object {
        const val BYTES_PER_PIXEL = 4L
    }
}

/** The middle square of [bitmap], scaled to [sizePx]. */
private fun squareOf(bitmap: Bitmap, sizePx: Int): Bitmap {
    val side = min(bitmap.width, bitmap.height)
    val square = if (bitmap.width == bitmap.height) {
        bitmap
    } else {
        Bitmap.createBitmap(bitmap, (bitmap.width - side) / 2, (bitmap.height - side) / 2, side, side)
    }
    return if (side == sizePx) square else Bitmap.createScaledBitmap(square, sizePx, sizePx, true)
}

/** A contact's photo thumbnail, decoded no larger than needed. */
private fun readContactPhoto(resolver: ContentResolver, uri: Uri, sizePx: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    // Reading only the bounds always returns null, so the stream is what says whether there is a photo.
    val header = resolver.openInputStream(uri) ?: return null
    header.use { stream -> BitmapFactory.decodeStream(stream, null, bounds) }
    var sample = 1
    while (min(bounds.outWidth, bounds.outHeight) / (sample * 2) >= sizePx) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    return resolver.openInputStream(uri)?.use { stream -> BitmapFactory.decodeStream(stream, null, options) }
}

/** The system's thumbnail of a photo or video; Android 10 added the call, so older phones keep the glyph. */
private fun readMediaThumbnail(resolver: ContentResolver, uri: Uri, sizePx: Int): Bitmap? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) resolver.loadThumbnail(uri, Size(sizePx, sizePx), null) else null

internal fun contactPhotoLoader(resolver: ContentResolver): ResultImageLoader = ContentPictureLoader(
    uriOf = { result -> (result as? ContactResult)?.contact?.photoUri },
    read = { uri, sizePx -> readContactPhoto(resolver, uri, sizePx) },
)

internal fun fileThumbnailLoader(resolver: ContentResolver): ResultImageLoader = ContentPictureLoader(
    uriOf = { result -> (result as? FileResult)?.takeIf(FileResult::hasImage)?.file?.contentUri },
    read = { uri, sizePx -> readMediaThumbnail(resolver, uri, sizePx) },
)
