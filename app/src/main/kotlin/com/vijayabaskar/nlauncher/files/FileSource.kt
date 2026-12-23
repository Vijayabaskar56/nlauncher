package com.vijayabaskar.nlauncher.files

import android.content.ContentResolver
import android.content.ContentUris
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.MediaStore.Files.FileColumns
import android.provider.MediaStore.MediaColumns
import com.vijayabaskar.nlauncher.localsearch.LIKE_ESCAPE_CLAUSE
import com.vijayabaskar.nlauncher.localsearch.LocalQuery
import com.vijayabaskar.nlauncher.localsearch.PermissionChecker
import com.vijayabaskar.nlauncher.system.systemCallOr
import com.vijayabaskar.nlauncher.localsearch.intOrNull
import com.vijayabaskar.nlauncher.localsearch.likeContains
import com.vijayabaskar.nlauncher.localsearch.longOrNull
import com.vijayabaskar.nlauncher.localsearch.queryOrNull
import com.vijayabaskar.nlauncher.localsearch.stringOrNull
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.time.Instant

/**
 * At most this many files, newest first, are read for one query. The name prefilter is a loose
 * `LIKE`, and a phone can hold tens of thousands of photos, so the cap keeps a keystroke quick.
 */
private const val MAX_SCANNED_FILES = 300

private const val EXTERNAL_VOLUME = "external"

/**
 * Whether the user turned on "access to all files" for this app; off until they do. Android answers
 * for the first storage volume and throws while it lists none, when there is nothing to read anyway.
 */
fun hasAllFilesAccess(): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && systemCallOr(fallback = false) { Environment.isExternalStorageManager() }

/**
 * Searches the files MediaStore indexes by name. Reads only the collections the granted
 * permissions cover (see [permittedCollections]), and nothing when none are granted; it never asks.
 */
class FileSource(
    private val contentResolver: ContentResolver,
    private val permissions: PermissionChecker,
    private val sdkInt: Int = Build.VERSION.SDK_INT,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val hasAllFiles: () -> Boolean = ::hasAllFilesAccess,
) {
    private val projection = projectionFor(sdkInt)

    private fun readableCollections(): Set<MediaCollection> = permittedCollections(sdkInt, hasAllFiles(), permissions::isGranted)

    /** The files [query] finds, best first, at most [limit]. See [rankFiles] for the order. */
    suspend fun search(query: String, limit: Int): List<LocalFile> {
        if (limit <= 0) return emptyList()
        val localQuery = LocalQuery.of(query) ?: return emptyList()
        return withContext(ioDispatcher) {
            val collections = readableCollections()
            if (collections.isEmpty()) emptyList() else rankFiles(readFiles(localQuery, collections), query, limit)
        }
    }

    /**
     * The files among [ids] (MediaStore ids) that still exist in a collection the user allowed, in
     * no set order. For the files the user tagged or starred, so they show as they are now.
     */
    suspend fun byIds(ids: Collection<Long>): List<LocalFile> {
        if (ids.isEmpty()) return emptyList()
        val collections = readableCollections()
        if (collections.isEmpty()) return emptyList()
        // Ids are longs and media types are this file's own constants, so inlining them is safe.
        val mediaTypes = collections.flatMap(::mediaTypesOf).joinToString()
        return withContext(ioDispatcher) {
            contentResolver.queryOrNull(
                uri = MediaStore.Files.getContentUri(EXTERNAL_VOLUME),
                projection = projection,
                selection = "${FileColumns._ID} IN (${ids.distinct().joinToString()}) AND ${FileColumns.MEDIA_TYPE} IN ($mediaTypes)",
                selectionArgs = null,
                sortOrder = null,
            ) { cursor ->
                val files = ArrayList<LocalFile>()
                while (cursor.moveToNext()) {
                    currentCoroutineContext().ensureActive()
                    cursor.toFile()?.let(files::add)
                }
                files
            }.orEmpty()
        }
    }

    private suspend fun readFiles(localQuery: LocalQuery, collections: Set<MediaCollection>): List<LocalFile> {
        val mediaTypes = collections.flatMap(::mediaTypesOf).joinToString()
        return contentResolver.queryOrNull(
            uri = MediaStore.Files.getContentUri(EXTERNAL_VOLUME),
            projection = projection,
            // Media types are this file's own constants, so inlining them is safe. A folder has no mime type.
            selection = "${FileColumns.DISPLAY_NAME} LIKE ? $LIKE_ESCAPE_CLAUSE" +
                " AND ${FileColumns.MIME_TYPE} IS NOT NULL" +
                " AND ${FileColumns.MEDIA_TYPE} IN ($mediaTypes)",
            selectionArgs = arrayOf(likeContains(localQuery.longestRawWord)),
            sortOrder = "${FileColumns.DATE_MODIFIED} DESC",
        ) { cursor ->
            val files = ArrayList<LocalFile>()
            while (files.size < MAX_SCANNED_FILES && cursor.moveToNext()) {
                currentCoroutineContext().ensureActive()
                cursor.toFile()?.let(files::add)
            }
            files
        }.orEmpty()
    }

    private fun Cursor.toFile(): LocalFile? = LocalFile(
        id = longOrNull(FileColumns._ID) ?: return null,
        name = stringOrNull(FileColumns.DISPLAY_NAME)?.takeIf(String::isNotBlank) ?: return null,
        mimeType = stringOrNull(FileColumns.MIME_TYPE),
        sizeBytes = longOrNull(FileColumns.SIZE),
        // MediaStore keeps seconds.
        modified = longOrNull(FileColumns.DATE_MODIFIED)?.takeIf { seconds -> seconds > 0 }?.let(Instant::ofEpochSecond),
        collection = collectionOf(intOrNull(FileColumns.MEDIA_TYPE)),
        durationMs = longOrNull(MediaColumns.DURATION)?.takeIf { ms -> ms > 0 },
    )

    private companion object {
        /** The files table names a length from Android 10; asking an older one for it fails the whole query. */
        fun projectionFor(sdkInt: Int): Array<String> =
            if (sdkInt >= Build.VERSION_CODES.Q) BASE_PROJECTION + MediaColumns.DURATION else BASE_PROJECTION

        val BASE_PROJECTION = arrayOf(
            FileColumns._ID,
            FileColumns.DISPLAY_NAME,
            FileColumns.MIME_TYPE,
            FileColumns.SIZE,
            FileColumns.DATE_MODIFIED,
            FileColumns.MEDIA_TYPE,
        )

        /** Android 11 gave PDFs, sheets and the like a type of their own; before, and for archives still, they have none. */
        fun mediaTypesOf(collection: MediaCollection): List<Int> = when (collection) {
            MediaCollection.Images -> listOf(FileColumns.MEDIA_TYPE_IMAGE)
            MediaCollection.Video -> listOf(FileColumns.MEDIA_TYPE_VIDEO)
            MediaCollection.Audio -> listOf(FileColumns.MEDIA_TYPE_AUDIO)
            MediaCollection.Other -> listOf(FileColumns.MEDIA_TYPE_NONE, FileColumns.MEDIA_TYPE_DOCUMENT)
        }

        fun collectionOf(mediaType: Int?): MediaCollection = when (mediaType) {
            FileColumns.MEDIA_TYPE_IMAGE -> MediaCollection.Images
            FileColumns.MEDIA_TYPE_VIDEO -> MediaCollection.Video
            FileColumns.MEDIA_TYPE_AUDIO -> MediaCollection.Audio
            else -> MediaCollection.Other
        }
    }
}

/**
 * A content URI that opens the file with `ACTION_VIEW` (add `FLAG_GRANT_READ_URI_PERMISSION`).
 * Media files use their own collection's URI, which viewer apps handle more reliably than a
 * generic file URI.
 */
val LocalFile.contentUri: Uri
    get() {
        val collectionUri = when (collection) {
            MediaCollection.Images -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            MediaCollection.Video -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            MediaCollection.Audio -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            MediaCollection.Other -> MediaStore.Files.getContentUri(EXTERNAL_VOLUME)
        }
        return ContentUris.withAppendedId(collectionUri, id)
    }
