package com.vijayabaskar.nlauncher.notes

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import java.util.concurrent.Executors

/** The pictures of the pages in sight, read on a thread of its own. Belongs to the main thread. */
internal class NotePictures(private val images: NoteImages) {
    /** Grows with each picture that is ready, for whoever drew a page without it. */
    var ready by mutableIntStateOf(0)
        private set

    private val loaded = object : LruCache<String, Bitmap>(CACHE_BYTES) {
        override fun sizeOf(path: String, bitmap: Bitmap) = bitmap.byteCount
    }
    private val asked = mutableSetOf<String>()

    /** Whether every picture asked for has been read. For screenshots. */
    val areRead: Boolean get() = asked.isEmpty()

    fun has(path: String): Boolean = images.has(path)

    /** The picture at [path], or null while it is being read for a place [width] wide. */
    fun get(path: String, width: Int): Bitmap? {
        loaded.get(path)?.let { bitmap -> return bitmap }
        if (asked.add(path)) {
            Reader.execute {
                val bitmap = images.load(path, width)
                Handler(Looper.getMainLooper()).post {
                    // One that cannot be read stays asked for, so it is not tried again on every frame.
                    if (bitmap != null) {
                        loaded.put(path, bitmap)
                        asked -= path
                        ready++
                    }
                }
            }
        }
        return null
    }

    private companion object {
        val Reader = Executors.newSingleThreadExecutor()
        const val CACHE_BYTES = 48 * 1024 * 1024
    }
}
