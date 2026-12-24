package com.vijayabaskar.nlauncher.notes

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Size
import java.io.File
import java.io.IOException
import java.util.UUID

/**
 * The pictures in the notes, copied into [folder] in the app's own storage. A note names one by its path,
 * "images/<id>-<width>x<height>", so the editor knows the room it needs before the file is read.
 */
class NoteImages(private val folder: File) {
    private fun file(path: String) = File(folder, path.substringAfterLast('/'))

    fun paths(): Set<String> = folder.list().orEmpty().mapTo(mutableSetOf()) { name -> "$PREFIX$name" }

    fun has(path: String): Boolean = file(path).exists()

    fun delete(path: String) {
        file(path).delete()
    }

    /** Copies the picture at [uri] and returns its path, or null when it cannot be read as one. Takes a while. */
    fun add(resolver: ContentResolver, uri: Uri): String? {
        folder.mkdirs()
        val copy = File(folder, "${UUID.randomUUID()}")
        val size = try {
            resolver.openInputStream(uri)?.use { input -> copy.outputStream().use(input::copyTo) }
            sizeOf(copy)
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        }
        val named = size?.let { File(folder, "${copy.name}-${it.width}x${it.height}") }
        if (named != null && copy.renameTo(named)) return "$PREFIX${named.name}"
        copy.delete()
        return null
    }

    /** The picture at [path], no wider than it has to be for [width] pixels. Null when it is gone. Takes a while. */
    fun load(path: String, width: Int): Bitmap? {
        val size = imageSize(path) ?: return null
        val sample = (size.width / width.coerceAtLeast(1)).coerceAtLeast(1)
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(file(path))) { decoder, _, _ -> decoder.setTargetSampleSize(sample) }
            } else {
                BitmapFactory.decodeFile(file(path).path, BitmapFactory.Options().apply { inSampleSize = sample })
            }
        } catch (_: IOException) {
            null
        }
    }

    private fun sizeOf(file: File): Size? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            var size: Size? = null
            // The size as it is shown, with the camera's rotation, which BitmapFactory leaves out.
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
                size = info.size
                decoder.setTargetSize(1, 1)
            }
            return size
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        return if (bounds.outWidth > 0 && bounds.outHeight > 0) Size(bounds.outWidth, bounds.outHeight) else null
    }

    private companion object {
        const val PREFIX = "images/"
    }
}

private val SizeInName = Regex("""-([0-9]{1,5})x([0-9]{1,5})$""")

/** The size a picture's path says it has. Null for a path no picture was copied to. */
internal fun imageSize(path: String): Size? =
    SizeInName.find(path)?.destructured?.let { (width, height) -> Size(width.toInt(), height.toInt()) }?.takeIf { it.width > 0 && it.height > 0 }
