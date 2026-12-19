package com.vijayabaskar.nlauncher.files

import android.provider.MediaStore
import android.provider.MediaStore.Files.FileColumns
import com.vijayabaskar.nlauncher.localsearch.PermissionChecker
import com.vijayabaskar.nlauncher.localsearch.RecordingProvider
import com.vijayabaskar.nlauncher.localsearch.cursorOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FileSourceTest {
    private lateinit var provider: RecordingProvider
    private val context = RuntimeEnvironment.getApplication()

    private val columns = listOf(
        FileColumns._ID, FileColumns.DISPLAY_NAME, FileColumns.MIME_TYPE, FileColumns.SIZE,
        FileColumns.DATE_MODIFIED, FileColumns.MEDIA_TYPE,
    )

    @Before
    fun setUp() {
        provider = RecordingProvider.install(MediaStore.AUTHORITY)
        provider.answer = {
            cursorOf(
                columns,
                listOf(
                    mapOf(
                        FileColumns._ID to 5L,
                        FileColumns.DISPLAY_NAME to "Beach day.jpg",
                        FileColumns.MIME_TYPE to "image/jpeg",
                        FileColumns.SIZE to 2_400_000L,
                        FileColumns.DATE_MODIFIED to 1_740_000_000L,
                        FileColumns.MEDIA_TYPE to FileColumns.MEDIA_TYPE_IMAGE,
                    ),
                    mapOf(
                        FileColumns._ID to 6L,
                        FileColumns.DISPLAY_NAME to "beach.mp3",
                        FileColumns.MIME_TYPE to "audio/mpeg",
                        FileColumns.DATE_MODIFIED to 1_730_000_000L,
                        FileColumns.MEDIA_TYPE to FileColumns.MEDIA_TYPE_AUDIO,
                    ),
                ),
            )
        }
    }

    private fun source(sdkInt: Int = 35, permissions: PermissionChecker) =
        FileSource(context.contentResolver, permissions, sdkInt)

    @Test
    fun `files come back ranked with their fields and a viewable uri`() = runTest {
        val files = source { true }.search("beach", limit = 10)

        assertEquals(listOf(5L, 6L), files.map(LocalFile::id))
        val photo = files.first()
        assertEquals("image/jpeg", photo.mimeType)
        assertEquals(2_400_000L, photo.sizeBytes)
        assertEquals(Instant.ofEpochSecond(1_740_000_000L), photo.modified)
        assertEquals(FileKind.Image, photo.kind)
        assertEquals("content://media/external/images/media/5", photo.contentUri.toString())
        assertEquals("content://media/external/audio/media/6", files.last().contentUri.toString())
    }

    @Test
    fun `only the permitted media types are read`() = runTest {
        source { permission -> permission == READ_MEDIA_IMAGES }.search("beach", limit = 10)

        val query = provider.queries.single()
        assertTrue(query.selection.orEmpty().contains("media_type IN (${FileColumns.MEDIA_TYPE_IMAGE})"))
        assertEquals(listOf("%beach%"), query.selectionArgs)
    }

    @Test
    fun `without any media permission nothing is read`() = runTest {
        assertTrue(source { false }.search("beach", limit = 10).isEmpty())
        assertTrue(source(sdkInt = 35) { permission -> permission == READ_EXTERNAL_STORAGE }.search("beach", limit = 10).isEmpty())
        assertTrue(provider.queries.isEmpty())
    }
}
