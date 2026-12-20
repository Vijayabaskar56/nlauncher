package com.vijayabaskar.nlauncher.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MediaProgressTest {
    private val progress = MediaProgress(positionMs = 30_000, durationMs = 120_000, updatedAtMs = 1_000, speed = 1f)

    @Test
    fun `the position runs on from the last update at the playback speed`() {
        assertEquals(40_000L, progress.positionAt(11_000, isPlaying = true))
        assertEquals(50_000L, progress.copy(speed = 2f).positionAt(11_000, isPlaying = true))
    }

    @Test
    fun `a paused session stays where it stopped`() {
        assertEquals(30_000L, progress.positionAt(60_000, isPlaying = false))
    }

    @Test
    fun `the position never passes the end or goes below zero`() {
        assertEquals(120_000L, progress.positionAt(10_000_000, isPlaying = true))
        assertEquals(0L, progress.copy(positionMs = 5_000, speed = -4f).positionAt(11_000, isPlaying = true))
    }

    @Test
    fun `the fraction is the position over the duration`() {
        assertEquals(0.25f, progress.fractionAt(1_000, isPlaying = true)!!, 0.0001f)
    }

    @Test
    fun `no duration or no position gives no line`() {
        assertNull(progress.copy(durationMs = 0).fractionAt(1_000, isPlaying = true))
        assertNull(mediaProgressOf(positionMs = -1, durationMs = 100_000, updatedAtMs = 0, speed = 1f))
        assertNull(mediaProgressOf(positionMs = 100, durationMs = 0, updatedAtMs = 0, speed = 1f))
    }
}
