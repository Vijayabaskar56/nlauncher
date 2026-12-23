package com.vijayabaskar.nlauncher.ui

import android.Manifest
import android.provider.CalendarContract
import android.provider.CalendarContract.Instances
import android.provider.MediaStore
import android.provider.MediaStore.Files.FileColumns
import android.provider.MediaStore.MediaColumns
import com.vijayabaskar.nlauncher.files.FileKind
import com.vijayabaskar.nlauncher.localsearch.RecordingProvider
import com.vijayabaskar.nlauncher.localsearch.cursorOf
import com.vijayabaskar.nlauncher.search.ProviderOutput
import com.vijayabaskar.nlauncher.search.ResultCaps
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Instant

/** The rows files and events become: which list, how many, and what each one says. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LocalSearchProvidersTest {
    private val context = RuntimeEnvironment.getApplication()

    private fun media(id: Long, name: String, mimeType: String, mediaType: Int, durationMs: Long? = null) = mapOf(
        FileColumns._ID to id,
        FileColumns.DISPLAY_NAME to name,
        FileColumns.MIME_TYPE to mimeType,
        FileColumns.SIZE to 2_400_000L,
        // Noon on 3 December 2024 UTC, the same day in every zone a test is likely to run in.
        FileColumns.DATE_MODIFIED to 1_733_227_200L,
        FileColumns.MEDIA_TYPE to mediaType,
        MediaColumns.DURATION to durationMs,
    )

    private fun filesProvider(rows: List<Map<String, Any?>>): FilesSearchProvider {
        shadowOf(context).grantPermissions(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO,
            Manifest.permission.READ_MEDIA_AUDIO,
        )
        RecordingProvider.install(MediaStore.AUTHORITY).answer = { query -> cursorOf(query.projection, rows) }
        return FilesSearchProvider(context)
    }

    private fun ProviderOutput<LauncherResult>.parts() = (this as ProviderOutput.Split).parts

    @Test
    fun aFilesRowCarriesItsKindSizeDateAndLength() = runTest {
        val provider = filesProvider(listOf(media(6, "beach.mp3", "audio/mpeg", FileColumns.MEDIA_TYPE_AUDIO, durationMs = 184_000)))

        val sound = (provider.search("beach").parts()[1].items.single() as FileResult).file

        assertEquals(FileKind.Audio, sound.kind)
        assertEquals("2.4 MB", sound.sizeLabel)
        assertEquals("3 Dec 2024", sound.dateLabel)
        assertEquals(184_000L, sound.durationMs)
        assertEquals("2.4 MB · 3 Dec 2024", sound.detail)
    }

    @Test
    fun picturesAndOtherFilesAreCappedApartAndCountedInFull() = runTest {
        val pictures = (1L..6L).map { id -> media(id, "beach $id.jpg", "image/jpeg", FileColumns.MEDIA_TYPE_IMAGE) }
        val sounds = (7L..9L).map { id -> media(id, "beach $id.mp3", "audio/mpeg", FileColumns.MEDIA_TYPE_AUDIO) }
        val provider = filesProvider(pictures + sounds)

        val mixed = provider.search("beach", ResultCaps.Mixed).parts()
        val alone = provider.search("beach", ResultCaps.Alone).parts()

        assertEquals(listOf(4 to 6, 2 to 3), mixed.map { part -> part.items.size to part.total })
        assertEquals(listOf(6 to 6, 3 to 3), alone.map { part -> part.items.size to part.total })
    }

    @Test
    fun anEventCarriesItsPlaceAndEventsAreCountedInFull() = runTest {
        shadowOf(context).grantPermissions(Manifest.permission.READ_CALENDAR)
        val begin = Instant.now().plusSeconds(3_600)
        RecordingProvider.install(CalendarContract.AUTHORITY).answer = { query ->
            cursorOf(
                query.projection,
                (1L..3L).map { id ->
                    mapOf(
                        Instances.EVENT_ID to id,
                        Instances.CALENDAR_ID to 1L,
                        Instances.TITLE to "Dentist $id",
                        Instances.EVENT_LOCATION to "12 Example Street",
                        Instances.BEGIN to begin.plusSeconds(id).toEpochMilli(),
                        Instances.END to begin.plusSeconds(3_600).toEpochMilli(),
                        Instances.ALL_DAY to 0,
                    )
                },
            )
        }

        val found = CalendarSearchProvider(context).search("dentist") as ProviderOutput.Ranked

        assertEquals(2 to 3, found.items.size to found.total)
        assertEquals("12 Example Street", (found.items.first() as EventResult).event.place)
    }
}
