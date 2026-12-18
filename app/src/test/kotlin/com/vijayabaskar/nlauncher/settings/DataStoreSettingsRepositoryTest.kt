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
import org.junit.Test

class DataStoreSettingsRepositoryTest {
    private val defaults = LauncherSettings(home = HomeSettings(tiles = emptyList()))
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
}
