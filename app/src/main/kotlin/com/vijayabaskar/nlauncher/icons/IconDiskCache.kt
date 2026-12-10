package com.vijayabaskar.nlauncher.icons

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer

private const val TEMP_SUFFIX = ".tmp"
private const val NAME_SEPARATOR = "\n"

/** PNG ignores the quality argument; it is always lossless. */
private const val PNG_QUALITY = 100

/**
 * Rendered icons and icon-pack picker lists kept across process restarts, so a cold start shows
 * icons without parsing an icon pack. Every name already encodes the versions it was made from,
 * so a stale file is never read; it just ages out once its folder passes its byte limit.
 *
 * App icons are raw pixels, the fastest to read back, because the list needs them at once.
 * Picker icons are PNGs: a pack holds thousands, and a line-art glyph compresses about twentyfold.
 * Each kind has its own folder and limit, so browsing packs never pushes out the list's icons.
 */
internal class IconDiskCache(
    private val iconDirectory: File,
    private val iconMaxBytes: Long,
    private val pickerIconDirectory: File,
    private val pickerIconMaxBytes: Long,
    private val pickerListDirectory: File,
) {
    fun readIcon(name: String): StoredIcon? = orNullOnFailure {
        File(iconDirectory, name).takeIf(File::isFile)?.readBytes()?.let(IconFileCodec::decode)
    }

    fun writeIcon(name: String, icon: StoredIcon) {
        orNullOnFailure { writeAtomically(iconDirectory, name, IconFileCodec.encode(icon)) }
    }

    fun readPickerIcon(name: String): Bitmap? = orNullOnFailure {
        File(pickerIconDirectory, name).takeIf(File::isFile)?.let { file -> BitmapFactory.decodeFile(file.path) }
    }

    fun writePickerIcon(name: String, bitmap: Bitmap) {
        orNullOnFailure {
            val png = ByteArrayOutputStream()
            if (bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, png)) {
                writeAtomically(pickerIconDirectory, name, png.toByteArray())
            }
        }
    }

    fun readPickerList(name: String): List<String>? = orNullOnFailure {
        File(pickerListDirectory, name).takeIf(File::isFile)?.readText()?.split(NAME_SEPARATOR)?.filter(String::isNotEmpty)
    }

    /** Stores [names] and deletes every older list of [packPackage]. */
    fun writePickerList(packPackage: String, name: String, names: List<String>) {
        orNullOnFailure {
            writeAtomically(pickerListDirectory, name, names.joinToString(NAME_SEPARATOR).toByteArray(Charsets.UTF_8))
            pickerListDirectory.listFiles()
                ?.filter { file -> file.name.startsWith("$packPackage-") && file.name != name }
                ?.forEach(File::delete)
        }
    }

    /** Clears out other builds' folders and half-written files, then the oldest files over each limit. */
    fun trim() {
        trimBuildFolder(iconDirectory, iconMaxBytes)
        trimBuildFolder(pickerIconDirectory, pickerIconMaxBytes)
    }

    private fun trimBuildFolder(directory: File, maxBytes: Long) {
        orNullOnFailure {
            // Each build writes its own folder; no name this build makes can reach another's.
            directory.parentFile?.listFiles()
                ?.filter { sibling -> sibling != directory }
                ?.forEach(File::deleteRecursively)
            val (temporary, files) = directory.listFiles().orEmpty().partition { file -> file.name.endsWith(TEMP_SUFFIX) }
            temporary.forEach(File::delete)
            var total = files.sumOf(File::length)
            for (file in files.sortedBy(File::lastModified)) {
                if (total <= maxBytes) break
                total -= file.length()
                file.delete()
            }
        }
    }

    // Written beside the target and renamed over it, so a reader never sees half a file.
    private fun writeAtomically(directory: File, name: String, bytes: ByteArray) {
        directory.mkdirs()
        val temp = File.createTempFile(name.take(MAX_TEMP_PREFIX), TEMP_SUFFIX, directory)
        try {
            temp.writeBytes(bytes)
            if (!temp.renameTo(File(directory, name))) temp.delete()
        } catch (failure: Exception) {
            temp.delete()
            throw failure
        }
    }

    private companion object {
        const val MAX_TEMP_PREFIX = 32
    }
}

/** Null for a bitmap the file format cannot hold, which is then drawn again next time instead. */
internal fun Bitmap.toStoredIcon(calendarDay: Int?): StoredIcon? {
    if (config != Bitmap.Config.ARGB_8888 || byteCount != width * height * Int.SIZE_BYTES) return null
    val buffer = ByteBuffer.allocate(byteCount)
    copyPixelsToBuffer(buffer)
    return StoredIcon(width, height, calendarDay, buffer.array())
}

internal fun StoredIcon.toBitmap(): Bitmap =
    Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
        copyPixelsFromBuffer(ByteBuffer.wrap(pixels))
    }
