package com.vijayabaskar.nlauncher.settings

import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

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
}
