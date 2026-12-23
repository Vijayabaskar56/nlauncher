package com.vijayabaskar.nlauncher.files

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale

private val utc: ZoneId = ZoneOffset.UTC

/** Wednesday 26 February 2025, noon UTC. */
private val now: Instant = Instant.parse("2025-02-26T12:00:00Z")

private fun file(
    id: Long,
    name: String,
    modified: Instant? = now,
    mimeType: String? = null,
    collection: MediaCollection = MediaCollection.Other,
) = LocalFile(id = id, name = name, mimeType = mimeType, sizeBytes = 1, modified = modified, collection = collection)

private fun List<LocalFile>.names() = map(LocalFile::name)

class FileRulesTest {
    @Test
    fun `a name prefix beats a word start, and a match inside a word is no match`() {
        val files = listOf(
            file(1, "Prep notes.txt"),
            file(2, "Q1 report.pdf"),
            file(3, "Report 2024.pdf"),
        )

        assertEquals(listOf("Report 2024.pdf", "Q1 report.pdf"), rankFiles(files, "rep", limit = 10).names())
    }

    @Test
    fun `words split at underscores, dots and camel humps`() {
        val files = listOf(file(1, "IMG_2024_beach.jpg"), file(2, "TaxReturn.pdf"))

        assertEquals(listOf("IMG_2024_beach.jpg"), rankFiles(files, "beach", limit = 10).names())
        assertEquals(listOf("TaxReturn.pdf"), rankFiles(files, "return", limit = 10).names())
        assertEquals(listOf("TaxReturn.pdf"), rankFiles(files, "pdf", limit = 10).names())
    }

    @Test
    fun `of equal matches the most recently changed comes first`() {
        val files = listOf(
            file(1, "invoice old.pdf", modified = Instant.parse("2024-01-01T00:00:00Z")),
            file(2, "invoice unknown.pdf", modified = null),
            file(3, "invoice new.pdf", modified = Instant.parse("2025-02-01T00:00:00Z")),
        )

        assertEquals(
            listOf("invoice new.pdf", "invoice old.pdf", "invoice unknown.pdf"),
            rankFiles(files, "invoice", limit = 10).names(),
        )
    }

    @Test
    fun `hidden files are left out`() {
        assertTrue(rankFiles(listOf(file(1, ".report.pdf")), "report", limit = 10).isEmpty())
    }

    @Test
    fun `results stop at the limit and a blank query finds nothing`() {
        val files = (1L..5L).map { id -> file(id, "scan $id.pdf") }

        assertEquals(2, rankFiles(files, "scan", limit = 2).size)
        assertTrue(rankFiles(files, "  ", limit = 10).isEmpty())
    }

    @Test
    fun `android 13 and later grant each media type on its own`() {
        val imagesOnly = permittedCollections(33) { permission -> permission == READ_MEDIA_IMAGES }
        assertEquals(setOf(MediaCollection.Images), imagesOnly)

        val all = permittedCollections(33) { permission -> permission != READ_EXTERNAL_STORAGE }
        assertEquals(setOf(MediaCollection.Images, MediaCollection.Video, MediaCollection.Audio), all)

        assertEquals(emptySet<MediaCollection>(), permittedCollections(33) { permission -> permission == READ_EXTERNAL_STORAGE })
    }

    @Test
    fun `android 14 counts access to selected photos as photos and videos`() {
        val selected = { permission: String -> permission == READ_MEDIA_VISUAL_USER_SELECTED }

        assertEquals(setOf(MediaCollection.Images, MediaCollection.Video), permittedCollections(34, isGranted = selected))
        assertEquals(emptySet<MediaCollection>(), permittedCollections(33, isGranted = selected))
    }

    @Test
    fun `before android 13 storage access covers media, and before 10 every file`() {
        val storage = { permission: String -> permission == READ_EXTERNAL_STORAGE }

        assertEquals(setOf(MediaCollection.Images, MediaCollection.Video, MediaCollection.Audio), permittedCollections(30, isGranted = storage))
        assertEquals(MediaCollection.entries.toSet(), permittedCollections(28, isGranted = storage))
        assertEquals(emptySet<MediaCollection>(), permittedCollections(28) { false })
    }

    @Test
    fun `all-files access reaches every file from android 11, with no other permission`() {
        assertEquals(MediaCollection.entries.toSet(), permittedCollections(35, hasAllFiles = true) { false })
        assertEquals(MediaCollection.entries.toSet(), permittedCollections(30, hasAllFiles = true) { false })
        assertEquals(emptySet<MediaCollection>(), permittedCollections(29, hasAllFiles = true) { false })
    }

    @Test
    fun `file access names what search can read on each android version`() {
        fun access(sdkInt: Int, vararg granted: String, hasAllFiles: Boolean = false) =
            fileAccessOf(sdkInt, hasAllFiles) { permission -> permission in granted }

        assertEquals(FileAccess.None, access(35))
        assertEquals(FileAccess.Media, access(33, READ_MEDIA_IMAGES))
        assertEquals(FileAccess.Media, access(35, READ_MEDIA_AUDIO))
        assertEquals(FileAccess.Media, access(29, READ_EXTERNAL_STORAGE))
        assertEquals("before Android 10 storage access covers documents", FileAccess.MediaAndDocuments, access(28, READ_EXTERNAL_STORAGE))
        assertEquals(FileAccess.MediaAndDocuments, access(35, hasAllFiles = true))
        assertEquals(FileAccess.MediaAndDocuments, access(35, READ_MEDIA_VISUAL_USER_SELECTED, hasAllFiles = true))
    }

    @Test
    fun `only some photos is told from every photo, which grants the picked-photos permission too`() {
        fun access(sdkInt: Int, vararg granted: String) = fileAccessOf(sdkInt, hasAllFiles = false) { permission -> permission in granted }

        assertEquals(FileAccess.SomePhotos, access(34, READ_MEDIA_VISUAL_USER_SELECTED))
        assertEquals(FileAccess.SomePhotos, access(35, READ_MEDIA_VISUAL_USER_SELECTED, READ_MEDIA_AUDIO))
        assertEquals(FileAccess.Media, access(34, READ_MEDIA_VISUAL_USER_SELECTED, READ_MEDIA_IMAGES, READ_MEDIA_VIDEO))
        assertEquals("Android 13 has no such choice", FileAccess.None, access(33, READ_MEDIA_VISUAL_USER_SELECTED))
    }

    @Test
    fun `images and videos are pictures, and nothing else is`() {
        assertEquals(setOf(FileKind.Image, FileKind.Video), FileKind.entries.filter(FileKind::isPicture).toSet())
    }

    @Test
    fun `play times are minutes and seconds, with hours only when there are some`() {
        assertEquals("0:00", formatPlayTime(0, Locale.UK))
        assertEquals("0:07", formatPlayTime(7_999, Locale.UK))
        assertEquals("3:04", formatPlayTime(184_000, Locale.UK))
        assertEquals("59:59", formatPlayTime(3_599_000, Locale.UK))
        assertEquals("1:02:05", formatPlayTime(3_725_000, Locale.UK))
        assertEquals("0:00", formatPlayTime(-1, Locale.UK))
    }

    @Test
    fun `mime types map to icon kinds`() {
        assertEquals(FileKind.Image, fileKindOf("image/jpeg", "a.jpg"))
        assertEquals(FileKind.Video, fileKindOf("video/mp4", "a.mp4"))
        assertEquals(FileKind.Audio, fileKindOf("audio/mpeg", "a.mp3"))
        assertEquals(FileKind.Pdf, fileKindOf("application/pdf", "a.pdf"))
        assertEquals(FileKind.Document, fileKindOf("application/vnd.openxmlformats-officedocument.wordprocessingml.document", "a.docx"))
        assertEquals(FileKind.Document, fileKindOf("text/plain", "a.txt"))
        assertEquals(FileKind.Spreadsheet, fileKindOf("application/vnd.ms-excel", "a.xls"))
        assertEquals(FileKind.Spreadsheet, fileKindOf("text/csv", "a.csv"))
        assertEquals(FileKind.Presentation, fileKindOf("application/vnd.oasis.opendocument.presentation", "a.odp"))
        assertEquals(FileKind.Archive, fileKindOf("application/zip", "a.zip"))
        assertEquals(FileKind.Apk, fileKindOf("application/vnd.android.package-archive", "a.apk"))
        assertEquals(FileKind.Other, fileKindOf("application/x-unknown", "a.bin"))
    }

    @Test
    fun `a missing or generic mime type falls back to the extension`() {
        assertEquals(FileKind.Pdf, fileKindOf(null, "Scan.PDF"))
        assertEquals(FileKind.Archive, fileKindOf("application/octet-stream", "backup.7z"))
        assertEquals(FileKind.Other, fileKindOf(null, "README"))
    }

    @Test
    fun `sizes use decimal units with one decimal below ten`() {
        assertEquals("0 B", formatFileSize(0, Locale.UK))
        assertEquals("532 B", formatFileSize(532, Locale.UK))
        assertEquals("1.0 kB", formatFileSize(1_000, Locale.UK))
        assertEquals("1.2 kB", formatFileSize(1_234, Locale.UK))
        assertEquals("10 kB", formatFileSize(9_960, Locale.UK))
        assertEquals("532 kB", formatFileSize(532_000, Locale.UK))
        assertEquals("1.0 MB", formatFileSize(999_950, Locale.UK))
        assertEquals("12 MB", formatFileSize(12_345_678, Locale.UK))
        assertEquals("3.5 GB", formatFileSize(3_500_000_000, Locale.UK))
        assertEquals("1,2 MB", formatFileSize(1_200_000, Locale.GERMANY))
        assertNull(formatFileSize(-1, Locale.UK))
    }

    @Test
    fun `dates show today and yesterday with the time, other days by date`() {
        fun label(modified: String) = fileDateLabel(Instant.parse(modified), now, utc, Locale.UK, is24Hour = true)

        assertEquals("Today 09:05", label("2025-02-26T09:05:00Z"))
        assertEquals("Yesterday 18:00", label("2025-02-25T18:00:00Z"))
        assertEquals("3 Feb", label("2025-02-03T10:00:00Z"))
        assertEquals("3 Dec 2024", label("2024-12-03T10:00:00Z"))
    }
}
