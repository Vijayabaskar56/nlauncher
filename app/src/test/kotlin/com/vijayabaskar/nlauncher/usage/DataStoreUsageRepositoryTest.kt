package com.vijayabaskar.nlauncher.usage

import com.vijayabaskar.nlauncher.search.UsageHistory
import com.vijayabaskar.nlauncher.search.recordingLaunch
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class DataStoreUsageRepositoryTest {
    private val directory: File = Files.createTempDirectory("usage-test").toFile()
    private val file = File(directory, "usage.json")

    private fun TestScope.repository() = DataStoreUsageRepository(
        createUsageDataStore(scope = backgroundScope, produceFile = { file }),
    )

    @Test
    fun missingFileReadsAsAnEmptyHistory() = runTest {
        assertEquals(UsageHistory(), repository().history.first())
    }

    @Test
    fun corruptFileReadsAsAnEmptyHistory() = runTest {
        file.writeText("{\"items\": [")

        assertEquals(UsageHistory(), repository().history.first())
    }

    @Test
    fun aRecordedLaunchIsWrittenToTheFile() = runTest {
        val launched = UsageHistory().recordingLaunch("maps", query = "ma", nowMs = 10)

        repository().update { history -> history.recordingLaunch("maps", query = "ma", nowMs = 10) }

        assertEquals(launched, UsageHistorySerializer.readFrom(file.inputStream()))
    }

    @Test
    fun clearingWipesTheStoredHistoryAndLeavesAnEmptyOne() = runTest {
        val repository = repository()
        repository.update { history -> history.recordingLaunch("maps", query = "ma", nowMs = 10) }

        repository.update { UsageHistory() }

        assertEquals(UsageHistory(), repository.history.first())
        assertEquals(UsageHistory(), UsageHistorySerializer.readFrom(file.inputStream()))
    }
}
