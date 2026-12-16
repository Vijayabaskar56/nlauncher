package com.vijayabaskar.nlauncher.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageHistoryTest {
    @Test
    fun aLaunchIsCountedAndTimed() {
        val history = UsageHistory().recordingLaunch("maps", query = "", nowMs = 10).recordingLaunch("maps", query = "", nowMs = 20)

        val maps = history.items.getValue("maps")
        assertEquals(2, maps.launches)
        assertEquals(20L, maps.lastLaunchedAtMs)
    }

    @Test
    fun aLaunchAfterTypingRecordsThePickForThatQuery() {
        val history = UsageHistory().recordingLaunch("maps", query = " Ma ", nowMs = 10)

        assertEquals(mapOf("ma" to mapOf("maps" to 1)), history.queryPicks)
        assertEquals(mapOf("ma" to LastPick("maps", atMs = 10)), history.lastPicks)
    }

    @Test
    fun aLaunchWithNothingTypedRecordsNoPick() {
        val history = UsageHistory().recordingLaunch("maps", query = "  ", nowMs = 10)

        assertEquals(emptyMap<String, Map<String, Int>>(), history.queryPicks)
    }

    @Test
    fun anAbsurdlyLongQueryIsNotRemembered() {
        val history = UsageHistory().recordingLaunch("maps", query = "m".repeat(MAX_REMEMBERED_QUERY_LENGTH + 1), nowMs = 10)

        assertEquals(1, history.items.getValue("maps").launches)
        assertEquals(emptyMap<String, Map<String, Int>>(), history.queryPicks)
    }

    @Test
    fun rememberedQueriesAreCappedByDroppingTheLongestUnused() {
        var history = UsageHistory()
        for (index in 0 until MAX_REMEMBERED_QUERIES) history = history.recordingLaunch("maps", query = "query $index", nowMs = index.toLong())
        // The oldest query is picked again, so it is the second oldest that goes.
        history = history.recordingLaunch("maps", query = "query 0", nowMs = 1_000)
        history = history.recordingLaunch("clock", query = "a new query", nowMs = 1_001)

        assertEquals(MAX_REMEMBERED_QUERIES, history.queryPicks.size)
        assertTrue("query 0" in history.queryPicks)
        assertTrue("a new query" in history.queryPicks)
        assertFalse("query 1" in history.queryPicks)
        assertEquals(history.queryPicks.keys, history.lastPicks.keys)
    }

    @Test
    fun picksForOneQueryAreCappedByDroppingTheLeastPicked() {
        var history = UsageHistory().recordingLaunch("favourite", query = "a", nowMs = 0).recordingLaunch("favourite", query = "a", nowMs = 1)
        for (index in 0 until MAX_PICKS_PER_QUERY) history = history.recordingLaunch("app $index", query = "a", nowMs = 10L + index)

        val picks = history.queryPicks.getValue("a")
        assertEquals(MAX_PICKS_PER_QUERY, picks.size)
        assertEquals(2, picks["favourite"])
        assertTrue("app ${MAX_PICKS_PER_QUERY - 1}" in picks)
    }

    @Test
    fun rememberedItemsAreCappedByDroppingTheLeastUsed() {
        var history = UsageHistory().recordingLaunch("favourite", query = "", nowMs = 0).recordingLaunch("favourite", query = "", nowMs = 0)
        for (index in 0 until MAX_REMEMBERED_ITEMS) history = history.recordingLaunch("app $index", query = "", nowMs = 0)

        assertEquals(MAX_REMEMBERED_ITEMS, history.items.size)
        assertTrue("favourite" in history.items)
        assertTrue("app ${MAX_REMEMBERED_ITEMS - 1}" in history.items)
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

    @Test
    fun recentOrdersByLastLaunchNewestFirst() {
        val history = UsageHistory()
            .recordingLaunch("maps", query = "", nowMs = 100)
            .recordingLaunch("camera", query = "", nowMs = 300)
            .recordingLaunch("clock", query = "", nowMs = 200)

        assertEquals(listOf("camera", "clock", "maps"), history.recent(nowMs = 400, limit = 4))
    }

    @Test
    fun recentIsEmptyUntilSomethingWasLaunched() {
        assertEquals(emptyList<String>(), UsageHistory().recent(nowMs = NOW, limit = 4))
    }

    @Test
    fun recentStopsAtTheLimit() {
        var history = UsageHistory()
        for (index in 0 until 6) history = history.recordingLaunch("app $index", query = "", nowMs = 10L + index)

        assertEquals(listOf("app 5", "app 4"), history.recent(nowMs = 100, limit = 2))
        assertEquals(emptyList<String>(), history.recent(nowMs = 100, limit = 0))
    }

    @Test
    fun recentBreaksEqualLastLaunchTimesByFrecencyThenId() {
        val history = UsageHistory(
            items = mapOf(
                "beta" to ItemUsage(launches = 2, lastLaunchedAtMs = 100, frecency = 2.0),
                "alpha" to ItemUsage(launches = 2, lastLaunchedAtMs = 100, frecency = 2.0),
                "gamma" to ItemUsage(launches = 1, lastLaunchedAtMs = 100, frecency = 1.0),
                "never" to ItemUsage(launches = 0, lastLaunchedAtMs = 0, frecency = 0.0),
            ),
        )

        assertEquals(listOf("alpha", "beta", "gamma"), history.recent(nowMs = 100, limit = 10))
    }

    @Test
    fun recentKeepsANewerLaunchAheadOfAnOlderFavourite() {
        var history = UsageHistory()
        for (index in 0 until 10) history = history.recordingLaunch("old favourite", query = "", nowMs = 10L + index)
        history = history.recordingLaunch("fresh", query = "", nowMs = 1_000)

        assertEquals(listOf("fresh", "old favourite"), history.recent(nowMs = 1_000, limit = 2))
    }

    @Test
    fun mostUsedFavoursThisWeekOverAMonthAgo() {
        var history = UsageHistory()
        for (day in 30 until 60) history = history.recordingLaunch("calendar", query = "", nowMs = NOW - day * DAY_MS)
        for (day in 0 until 7) history = history.recordingLaunch("camera", query = "", nowMs = NOW - day * DAY_MS)

        assertEquals(listOf("camera", "calendar"), history.mostUsed(nowMs = NOW, limit = 2))
    }

    @Test
    fun entriesFromAnOlderFileStillCount() {
        val history = UsageHistory(
            items = mapOf(
                "camera" to ItemUsage(launches = 2, lastLaunchedAtMs = NOW),
                "maps" to ItemUsage(launches = 9, lastLaunchedAtMs = NOW),
            ),
        )

        assertEquals(listOf("maps", "camera"), history.mostUsed(nowMs = NOW, limit = 2))
        assertEquals(10, history.recordingLaunch("maps", query = "", nowMs = NOW).items.getValue("maps").launches)
    }

    @Test
    fun aClockThatWentBackwardsDoesNotInflateUse() {
        val history = UsageHistory()
            .recordingLaunch("camera", query = "", nowMs = NOW)
            .recordingLaunch("maps", query = "", nowMs = NOW - DAY_MS)

        val camera = history.items.getValue("camera")
        assertTrue(camera.frecencyAt(NOW - 30 * DAY_MS) <= 1.0)
    }

    @Test
    fun retainingDropsWhatNoLongerExists() {
        val history = UsageHistory()
            .recordingLaunch("maps", query = "ma", nowMs = 1)
            .recordingLaunch("gone", query = "ma", nowMs = 2)
            .recordingLaunch("gone", query = "go", nowMs = 3)

        val kept = history.retaining(setOf("maps"))

        assertEquals(setOf("maps"), kept.items.keys)
        assertEquals(mapOf("ma" to mapOf("maps" to 1)), kept.queryPicks)
        assertEquals(emptyMap<String, LastPick>(), kept.lastPicks)
    }

    private companion object {
        const val DAY_MS = 24 * 60 * 60 * 1000L
        const val NOW = 400 * DAY_MS
    }
}
