package com.vijayabaskar.nlauncher.files

import com.vijayabaskar.nlauncher.localsearch.FieldMatch
import com.vijayabaskar.nlauncher.localsearch.LocalQuery
import com.vijayabaskar.nlauncher.localsearch.RelativeDayWords
import com.vijayabaskar.nlauncher.localsearch.formatTimeOfDay
import com.vijayabaskar.nlauncher.localsearch.matchField
import com.vijayabaskar.nlauncher.localsearch.wordFor
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToLong

/** Which MediaStore collection a file belongs to. It decides which permission covers it and which URI opens it. */
enum class MediaCollection { Images, Video, Audio, Other }

/** What a file is, for its icon. */
enum class FileKind { Image, Video, Audio, Pdf, Document, Spreadsheet, Presentation, Archive, Apk, Other }

/** A file MediaStore indexes. */
data class LocalFile(
    /** The MediaStore id: stable while the file exists, and the key to remember it by. */
    val id: Long,
    val name: String,
    val mimeType: String?,
    val sizeBytes: Long?,
    val modified: Instant?,
    val collection: MediaCollection,
    /** How long a recording, song or video is; null when it has no length or MediaStore names none. */
    val durationMs: Long? = null,
) {
    val kind: FileKind get() = fileKindOf(mimeType, name)
}

/** Whether a file of this kind is shown as a picture, among the photos, rather than as a row of files. */
val FileKind.isPicture: Boolean get() = this == FileKind.Image || this == FileKind.Video

// Permission names, spelled out so these rules need no Android classes.
const val READ_EXTERNAL_STORAGE = "android.permission.READ_EXTERNAL_STORAGE"
const val READ_MEDIA_IMAGES = "android.permission.READ_MEDIA_IMAGES"
const val READ_MEDIA_VIDEO = "android.permission.READ_MEDIA_VIDEO"
const val READ_MEDIA_AUDIO = "android.permission.READ_MEDIA_AUDIO"
const val READ_MEDIA_VISUAL_USER_SELECTED = "android.permission.READ_MEDIA_VISUAL_USER_SELECTED"

private const val SDK_SCOPED_STORAGE = 29
private const val SDK_ALL_FILES_ACCESS = 30
private const val SDK_MEDIA_PERMISSIONS = 33
private const val SDK_SELECTED_PHOTOS = 34

/**
 * The collections this app may read on Android [sdkInt]. From Android 13 each media type has its
 * own permission, and from 14 the user may grant only some photos and videos, which MediaStore
 * then limits the query to. Before 13 storage access covers all media. Other apps' downloads and
 * documents are readable before Android 10, when scoped storage began, and from Android 11 only
 * with all-files access ([hasAllFiles]), which covers everything by itself. The user turns that on
 * from the row that offers it; the app never asks on its own. Android 10 has no way to them.
 */
fun permittedCollections(sdkInt: Int, hasAllFiles: Boolean = false, isGranted: (String) -> Boolean): Set<MediaCollection> {
    if (hasAllFiles && canGrantAllFiles(sdkInt)) return MediaCollection.entries.toSet()
    if (sdkInt >= SDK_MEDIA_PERMISSIONS) {
        val selectedPhotos = sdkInt >= SDK_SELECTED_PHOTOS && isGranted(READ_MEDIA_VISUAL_USER_SELECTED)
        return buildSet {
            if (selectedPhotos || isGranted(READ_MEDIA_IMAGES)) add(MediaCollection.Images)
            if (selectedPhotos || isGranted(READ_MEDIA_VIDEO)) add(MediaCollection.Video)
            if (isGranted(READ_MEDIA_AUDIO)) add(MediaCollection.Audio)
        }
    }
    if (!isGranted(READ_EXTERNAL_STORAGE)) return emptySet()
    val media = setOf(MediaCollection.Images, MediaCollection.Video, MediaCollection.Audio)
    return if (sdkInt < SDK_SCOPED_STORAGE) media + MediaCollection.Other else media
}

/** Whether Android [sdkInt] has a page where the user can give an app access to all files. */
fun canGrantAllFiles(sdkInt: Int): Boolean = sdkInt >= SDK_ALL_FILES_ACCESS

/** What file search may read. */
enum class FileAccess {
    None,

    /** Only the photos and videos the user picked (Android 14 and later), with or without audio. */
    SomePhotos,

    /** Photos, videos and audio, or those of them the user allowed. */
    Media,

    /** Documents too. */
    MediaAndDocuments,
}

/** The state of file access, from the same facts as [permittedCollections]. */
fun fileAccessOf(sdkInt: Int, hasAllFiles: Boolean, isGranted: (String) -> Boolean): FileAccess {
    val readable = permittedCollections(sdkInt, hasAllFiles, isGranted)
    // Granting every photo grants the picked-photos permission too, so that one alone decides nothing.
    val onlyPicked = sdkInt >= SDK_SELECTED_PHOTOS && isGranted(READ_MEDIA_VISUAL_USER_SELECTED) &&
        !isGranted(READ_MEDIA_IMAGES) && !isGranted(READ_MEDIA_VIDEO)
    return when {
        readable.isEmpty() -> FileAccess.None
        MediaCollection.Other in readable -> FileAccess.MediaAndDocuments
        onlyPicked -> FileAccess.SomePhotos
        else -> FileAccess.Media
    }
}

private class RankedFile(val file: LocalFile, val match: FieldMatch)

private val rankedOrder: Comparator<RankedFile> = compareBy<RankedFile> { ranked -> ranked.match }
    .thenByDescending { ranked -> ranked.file.modified ?: Instant.MIN }
    .thenBy { ranked -> ranked.file.name.lowercase() }
    .thenBy { ranked -> ranked.file.id }

/**
 * The files [query] finds by name, best first, at most [limit]. A match at the start of the name
 * beats one at the start of a later word ("report" in "Q1 report.pdf"); a match inside a word is
 * no match, since file names are full of stray letters. Then the most recently changed comes
 * first. Hidden files (a name starting with a dot) are left out.
 */
fun rankFiles(files: List<LocalFile>, query: String, limit: Int): List<LocalFile> {
    if (limit <= 0) return emptyList()
    val localQuery = LocalQuery.of(query) ?: return emptyList()
    return files.asSequence()
        .filterNot { file -> file.name.startsWith('.') }
        .mapNotNull { file -> matchField(file.name, localQuery, allowContains = false)?.let { match -> RankedFile(file, match) } }
        .sortedWith(rankedOrder)
        .take(limit)
        .map(RankedFile::file)
        .toList()
}

private val kindsByMimeType: Map<String, FileKind> = mapOf(
    "application/pdf" to FileKind.Pdf,
    "application/msword" to FileKind.Document,
    "application/vnd.openxmlformats-officedocument.wordprocessingml.document" to FileKind.Document,
    "application/vnd.oasis.opendocument.text" to FileKind.Document,
    "application/rtf" to FileKind.Document,
    "application/vnd.ms-excel" to FileKind.Spreadsheet,
    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" to FileKind.Spreadsheet,
    "application/vnd.oasis.opendocument.spreadsheet" to FileKind.Spreadsheet,
    "text/csv" to FileKind.Spreadsheet,
    "application/vnd.ms-powerpoint" to FileKind.Presentation,
    "application/vnd.openxmlformats-officedocument.presentationml.presentation" to FileKind.Presentation,
    "application/vnd.oasis.opendocument.presentation" to FileKind.Presentation,
    "application/zip" to FileKind.Archive,
    "application/x-7z-compressed" to FileKind.Archive,
    "application/x-rar-compressed" to FileKind.Archive,
    "application/vnd.rar" to FileKind.Archive,
    "application/gzip" to FileKind.Archive,
    "application/x-tar" to FileKind.Archive,
    "application/vnd.android.package-archive" to FileKind.Apk,
)

private val kindsByExtension: Map<String, FileKind> = buildMap {
    listOf("jpg", "jpeg", "png", "gif", "webp", "heic", "heif", "bmp").forEach { put(it, FileKind.Image) }
    listOf("mp4", "mkv", "webm", "mov", "3gp", "avi").forEach { put(it, FileKind.Video) }
    listOf("mp3", "m4a", "aac", "ogg", "opus", "flac", "wav").forEach { put(it, FileKind.Audio) }
    put("pdf", FileKind.Pdf)
    listOf("doc", "docx", "odt", "rtf", "txt", "md").forEach { put(it, FileKind.Document) }
    listOf("xls", "xlsx", "ods", "csv").forEach { put(it, FileKind.Spreadsheet) }
    listOf("ppt", "pptx", "odp").forEach { put(it, FileKind.Presentation) }
    listOf("zip", "7z", "rar", "gz", "tar").forEach { put(it, FileKind.Archive) }
    put("apk", FileKind.Apk)
}

private const val GENERIC_MIME_TYPE = "application/octet-stream"

/** The icon kind for a file: by its mime type, or by its extension when the type is missing or generic. */
fun fileKindOf(mimeType: String?, name: String): FileKind {
    val type = mimeType?.lowercase()?.substringBefore(';')?.trim()
    val byType = when {
        type == null || type == GENERIC_MIME_TYPE -> null
        type.startsWith("image/") -> FileKind.Image
        type.startsWith("video/") -> FileKind.Video
        type.startsWith("audio/") -> FileKind.Audio
        else -> kindsByMimeType[type] ?: if (type.startsWith("text/")) FileKind.Document else FileKind.Other
    }
    if (byType != null && byType != FileKind.Other) return byType
    val extension = name.substringAfterLast('.', missingDelimiterValue = "").lowercase()
    return kindsByExtension[extension] ?: FileKind.Other
}

private const val SIZE_STEP = 1000.0
private const val ONE_DECIMAL_BELOW = 9.95

/** SI symbols, as Android's own file sizes use. Pass localized ones where a language writes them differently. */
val DEFAULT_SIZE_UNITS = listOf("B", "kB", "MB", "GB", "TB")

/**
 * A short size in decimal units, as Android's settings show it: "532 kB", "1.2 MB", with one
 * decimal below ten. Null for a negative size, which MediaStore uses for unknown.
 */
fun formatFileSize(bytes: Long, locale: Locale, units: List<String> = DEFAULT_SIZE_UNITS): String? {
    if (bytes < 0) return null
    var value = bytes.toDouble()
    var unit = 0
    while (true) {
        val oneDecimal = unit > 0 && value < ONE_DECIMAL_BELOW
        val shown = if (oneDecimal) (value * 10).roundToLong() / 10.0 else value.roundToLong().toDouble()
        val needsNextUnit = shown >= SIZE_STEP && unit < units.lastIndex
        if (needsNextUnit) {
            value /= SIZE_STEP
            unit++
            continue
        }
        val number = if (oneDecimal) String.format(locale, "%.1f", shown) else shown.toLong().toString()
        return "$number ${units[unit]}"
    }
}

private const val SECONDS_PER_MINUTE = 60L
private const val SECONDS_PER_HOUR = 3_600L

/** A length or a place in a sound, in whole seconds: "0:07", "3:04", "1:02:05". */
fun formatPlayTime(ms: Long, locale: Locale): String {
    val seconds = ms.coerceAtLeast(0) / 1_000
    val hours = seconds / SECONDS_PER_HOUR
    val minutes = seconds / SECONDS_PER_MINUTE % SECONDS_PER_MINUTE
    val rest = seconds % SECONDS_PER_MINUTE
    return if (hours > 0) String.format(locale, "%d:%02d:%02d", hours, minutes, rest) else String.format(locale, "%d:%02d", minutes, rest)
}

private const val DATE_PATTERN = "d MMM"
private const val DATE_WITH_YEAR_PATTERN = "d MMM yyyy"

/** When a file last changed: "Today 09:05", "Yesterday 18:00", "3 Feb", or "3 Dec 2024" outside this year. */
fun fileDateLabel(
    modified: Instant,
    now: Instant,
    zone: ZoneId,
    locale: Locale,
    is24Hour: Boolean,
    words: RelativeDayWords = RelativeDayWords(),
): String {
    val changed = modified.atZone(zone)
    val today = now.atZone(zone).toLocalDate()
    words.wordFor(changed.toLocalDate(), today)?.let { word ->
        return "$word ${formatTimeOfDay(changed.toLocalTime(), locale, is24Hour)}"
    }
    val pattern = if (changed.year == today.year) DATE_PATTERN else DATE_WITH_YEAR_PATTERN
    return DateTimeFormatter.ofPattern(pattern, locale).format(changed)
}
