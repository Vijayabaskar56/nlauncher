package com.vijayabaskar.nlauncher.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private fun candidate(
    id: Int,
    status: PlaybackStatus = PlaybackStatus.Playing,
    lastUpdatedAt: Long = 0L,
    hasTitle: Boolean = true,
    packageName: String = "com.example.music",
) = SessionCandidate(id = id, packageName = packageName, status = status, lastUpdatedAt = lastUpdatedAt, hasTitle = hasTitle)

private fun actions(
    canPlay: Boolean = false,
    canPause: Boolean = false,
    canPlayPause: Boolean = false,
    canSkipPrevious: Boolean = false,
    canSkipNext: Boolean = false,
) = SessionActions(
    canPlay = canPlay,
    canPause = canPause,
    canPlayPause = canPlayPause,
    canSkipPrevious = canSkipPrevious,
    canSkipNext = canSkipNext,
)

class MediaRulesTest {
    @Test
    fun `no sessions choose nothing`() {
        assertNull(chooseSession(emptyList()))
    }

    @Test
    fun `playing beats paused even when the paused one is newer`() {
        val chosen = chooseSession(
            listOf(
                candidate(id = 1, status = PlaybackStatus.Paused, lastUpdatedAt = 900L),
                candidate(id = 2, status = PlaybackStatus.Playing, lastUpdatedAt = 100L),
            ),
        )

        assertEquals(2, chosen?.id)
    }

    @Test
    fun `among equals the most recently updated wins`() {
        val chosen = chooseSession(
            listOf(
                candidate(id = 1, status = PlaybackStatus.Paused, lastUpdatedAt = 100L),
                candidate(id = 2, status = PlaybackStatus.Paused, lastUpdatedAt = 500L),
            ),
        )

        assertEquals(2, chosen?.id)
    }

    @Test
    fun `a full tie keeps the system's order`() {
        val chosen = chooseSession(listOf(candidate(id = 7), candidate(id = 3)))

        assertEquals(7, chosen?.id)
    }

    @Test
    fun `stopped sessions and sessions without a title are never shown`() {
        val chosen = chooseSession(
            listOf(
                candidate(id = 1, status = PlaybackStatus.Stopped, lastUpdatedAt = 900L),
                candidate(id = 2, hasTitle = false, lastUpdatedAt = 800L),
            ),
        )

        assertNull(chosen)
    }

    @Test
    fun `a paused session is shown when nothing plays`() {
        val chosen = chooseSession(
            listOf(candidate(id = 1, status = PlaybackStatus.Stopped), candidate(id = 2, status = PlaybackStatus.Paused)),
        )

        assertEquals(2, chosen?.id)
    }

    @Test
    fun `an ignored player never takes the card from one that is followed`() {
        val candidates = listOf(
            candidate(id = 1, packageName = "com.example.video", lastUpdatedAt = 900L),
            candidate(id = 2, status = PlaybackStatus.Paused, lastUpdatedAt = 100L),
        )

        assertEquals(1, chooseSession(candidates)?.id)
        assertEquals(2, chooseSession(candidates, ignoredPlayers = setOf("com.example.video"))?.id)
    }

    @Test
    fun `with every playing app ignored nothing is shown`() {
        assertNull(chooseSession(listOf(candidate(id = 1)), ignoredPlayers = setOf("com.example.music")))
    }

    @Test
    fun `controls follow the session's actions`() {
        val controls = controlsFor(actions(canPause = true, canSkipNext = true), isPlaying = true)

        assertEquals(MediaControls(previous = false, playPause = true, next = true), controls)
    }

    @Test
    fun `a playing session that cannot pause offers no play or pause`() {
        assertEquals(MediaControls(), controlsFor(actions(canPlay = true), isPlaying = true))
    }

    @Test
    fun `a paused session that can only play offers play`() {
        val controls = controlsFor(actions(canPlay = true, canSkipPrevious = true), isPlaying = false)

        assertEquals(MediaControls(previous = true, playPause = true, next = false), controls)
    }

    @Test
    fun `play-pause serves both states`() {
        assertEquals(true, controlsFor(actions(canPlayPause = true), isPlaying = true).playPause)
        assertEquals(true, controlsFor(actions(canPlayPause = true), isPlaying = false).playPause)
    }
}
