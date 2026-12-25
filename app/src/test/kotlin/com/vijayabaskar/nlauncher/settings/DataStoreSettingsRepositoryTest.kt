package com.vijayabaskar.nlauncher.settings

import java.io.File
import java.io.IOException
import java.nio.file.Files
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import androidx.datastore.core.DataStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DataStoreSettingsRepositoryTest {
    private val defaults = LauncherSettings(home = HomeSettings(tiles = emptyList())).sanitized()
    private val directory: File = Files.createTempDirectory("settings-test").toFile()
    private val file = File(directory, "settings.json")

    private fun TestScope.repository() = DataStoreSettingsRepository(
        createSettingsDataStore(scope = backgroundScope, produceFile = { file }),
    )

    @Test
    fun missingFileReadsAsDefaults() = runTest {
        assertEquals(defaults, repository().settings.first())
    }

    @Test
    fun corruptFileReadsAsDefaultsAndIsReplaced() = runTest {
        file.writeBytes(byteArrayOf(0x7B, 0x22, 0xFF.toByte(), 0x00))

        assertEquals(defaults, repository().settings.first())
        assertEquals(defaults, SettingsJson.decode(file.readText()))
    }

    @Test
    fun concurrentUpdatesAreAllApplied() = runTest {
        val repository = repository()
        val updateCount = 20

        (1..updateCount).map { index ->
            async {
                repository.update { current ->
                    current.copy(appOverrides = current.appOverrides + ("app$index" to AppOverride(label = "$index")))
                }
            }
        }.awaitAll()

        assertEquals(updateCount, repository.settings.first().appOverrides.size)
    }

    @Test
    fun updatesPersistAcrossInstances() = runTest {
        repository().update { current -> current.copy(icons = current.icons.copy(themedIcons = true)) }

        assertEquals(true, SettingsJson.decode(file.readText()).icons.themedIcons)
    }

    @Test
    fun equalUpdateDoesNotReemit() = runTest {
        val repository = repository()
        val seen = mutableListOf<LauncherSettings>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) { repository.settings.collect { seen += it } }
        repository.update { it }
        testScheduler.advanceUntilIdle()

        assertEquals(1, seen.size)
        job.cancel()
    }

    @Test
    fun everyWriteReportsTheWidgetListBeforeAndAfter() = runTest {
        val reports = mutableListOf<Pair<List<Int>, List<Int>>>()
        val repository = DataStoreSettingsRepository(
            createSettingsDataStore(scope = backgroundScope, produceFile = { file }),
            onWidgetsWritten = { before, after ->
                reports += before.map { widget -> widget.appWidgetId } to after.map { widget -> widget.appWidgetId }
            },
        )
        val widget = PlacedWidget(appWidgetId = 7, provider = "search/.Widget", page = 0, x = 0, y = 3, spanX = 4, spanY = 1)
        repository.update { current -> current.copy(home = current.home.copy(widgets = listOf(widget))) }
        // A duplicate id is dropped by sanitizing, which the report shows too.
        repository.update { current -> current.copy(home = current.home.copy(widgets = current.home.widgets + widget.copy(x = 1))) }
        repository.update { current -> current.copy(home = current.home.copy(widgets = emptyList())) }

        // A new install starts with the clock.
        assertEquals(listOf(listOf(-1) to listOf(7), listOf(7) to listOf(7), listOf(7) to emptyList()), reports)
    }

    @Test
    fun aStoredFileWithOldSnapshotsIsWrittenAgainWithoutThemOnFirstRead() = runTest {
        file.writeText(
            """{"favoriteResults":["1:contact:k1"],"savedResults":{"1:contact:k1":{"title":"Ada","subtitle":"+44 20 7946 0102","uri":"content://contacts/k1"}}}""",
        )

        val read = repository().settings.first()

        assertEquals(mapOf("1:contact:k1" to SavedResult(title = "Ada")), read.savedResults)
        val stored = file.readText()
        assertFalse("the number is still on disk", "7946" in stored)
        assertFalse("the contact URI is still on disk", "content://contacts" in stored)
    }

    @Test
    fun storedOrNullReadsTheStoredSettings() = runTest {
        val repository = repository()
        repository.update { current -> current.copy(icons = current.icons.copy(themedIcons = true)) }

        assertEquals(true, repository.storedOrNull()?.icons?.themedIcons)
    }

    @Test
    fun storedOrNullReturnsNullWhenTheStoreCannotBeRead() = runTest {
        val repository = DataStoreSettingsRepository(fakeStore { throw IOException("disk") })

        assertNull(repository.storedOrNull())
    }

    @Test
    fun transientReadErrorIsRetriedInsteadOfShowingDefaults() = runTest {
        val stored = LauncherSettings(icons = IconSettings(themedIcons = true))
        var reads = 0
        val repository = DataStoreSettingsRepository(
            fakeStore {
                if (reads++ == 0) throw IOException("transient")
                stored
            },
        )

        assertEquals(stored, repository.settings.first())
        assertEquals(2, reads)
    }

    @Test
    fun aDiskThatStaysBrokenShowsDefaultsAndRecoversOnceItReads() = runTest {
        val stored = LauncherSettings(icons = IconSettings(themedIcons = true))
        var broken = true
        val repository = DataStoreSettingsRepository(
            fakeStore {
                if (broken) throw IOException("disk")
                stored
            },
        )

        val seen = repository.settings.onEach { broken = false }.take(2).toList()

        assertEquals(listOf(LauncherSettings().sanitized(), stored), seen)
    }

    private fun fakeStore(read: () -> LauncherSettings): DataStore<LauncherSettings> =
        object : DataStore<LauncherSettings> {
            override val data: Flow<LauncherSettings> = flow { emit(read()) }

            override suspend fun updateData(transform: suspend (t: LauncherSettings) -> LauncherSettings): LauncherSettings =
                transform(read())
        }
}
