package com.vijayabaskar.nlauncher.search

import org.junit.Assert.assertEquals
import org.junit.Test

class UsageHistoryTest {
    @Test
    fun aLaunchIsCountedAndTimed() {
        val history = UsageHistory().recordingLaunch("maps", query = "", nowMs = 10).recordingLaunch("maps", query = "", nowMs = 20)

        assertEquals(ItemUsage(launches = 2, lastLaunchedAtMs = 20), history.items["maps"])
    }

    @Test
    fun aLaunchAfterTypingRecordsThePickForThatQuery() {
        val history = UsageHistory().recordingLaunch("maps", query = " Ma ", nowMs = 10)

        assertEquals(mapOf("ma" to mapOf("maps" to 1)), history.queryPicks)
    }

    @Test
    fun aLaunchWithNothingTypedRecordsNoPick() {
        val history = UsageHistory().recordingLaunch("maps", query = "  ", nowMs = 10)

        assertEquals(emptyMap<String, Map<String, Int>>(), history.queryPicks)
    }

    @Test
    fun mostUsedListsTheMostOpenedFirstUpToTheLimit() {
        val history = UsageHistory()
            .recordingLaunch("camera", query = "", nowMs = 1)
            .recordingLaunch("maps", query = "", nowMs = 2)
            .recordingLaunch("maps", query = "", nowMs = 3)
            .recordingLaunch("clock", query = "", nowMs = 4)

        assertEquals(listOf("maps", "clock"), history.mostUsed(nowMs = 5, limit = 2))
    }
}
