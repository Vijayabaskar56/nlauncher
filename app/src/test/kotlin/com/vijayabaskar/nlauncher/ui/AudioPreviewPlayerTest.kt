package com.vijayabaskar.nlauncher.ui

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/** What the preview player shows and lets go of, with sounds that only pretend to play. */
@OptIn(ExperimentalCoroutinesApi::class)
class AudioPreviewPlayerTest {
    private class FakeSound(val uri: String, val ended: CompletableDeferred<Unit>, private val log: MutableList<String>) : PreviewSound {
        override val durationMs = 184_000L
        override var positionMs = 0L
        override fun start() { log += "start $uri" }
        override fun release() { log += "release $uri" }
    }

    private class FakeSounds : PreviewSounds {
        val log = mutableListOf<String>()
        val opened = mutableListOf<FakeSound>()
        var focusRefused = false
        var loseFocus: () -> Unit = {}

        override fun open(uri: String, ended: CompletableDeferred<Unit>): PreviewSound {
            if (uri == BROKEN) throw IOException("cannot open")
            return FakeSound(uri, ended, log).also(opened::add)
        }

        override fun takeFocus(onLost: () -> Unit): AutoCloseable? {
            if (focusRefused) return null
            loseFocus = onLost
            log += "focus"
            return AutoCloseable { log += "focus back" }
        }
    }

    private val sounds = FakeSounds()
    private var failures = 0

    private fun TestScope.player(): AudioPreviewPlayer {
        val dispatcher = StandardTestDispatcher(testScheduler)
        return AudioPreviewPlayer(sounds, onFailed = { failures++ }, CoroutineScope(SupervisorJob() + dispatcher), dispatcher)
    }

    private fun assertSilent(player: AudioPreviewPlayer) {
        assertNull(player.playingUri)
        assertEquals(0L, player.positionMs)
        assertEquals(0L, player.durationMs)
    }

    @Test
    fun theButtonAnswersAtOnceAndTheSoundStartsOnceItIsOpenAndHasTheFocus() = runTest {
        val player = player()

        player.toggle(SONG)
        assertEquals(SONG, player.playingUri)
        assertTrue(sounds.log.isEmpty())
        runCurrent()

        assertEquals(listOf("focus", "start $SONG"), sounds.log)
        assertEquals(184_000L, player.durationMs)
        player.release()
    }

    @Test
    fun thePositionMovesAboutFourTimesASecond() = runTest {
        val player = player()
        player.toggle(SONG)
        runCurrent()

        sounds.opened.single().positionMs = 200
        advanceTimeBy(200)
        assertEquals(0L, player.positionMs)
        advanceTimeBy(60)
        assertEquals(200L, player.positionMs)
        player.release()
    }

    @Test
    fun aSecondTapStopsAndLetsEverythingGo() = runTest {
        val player = player()
        player.toggle(SONG)
        runCurrent()

        player.toggle(SONG)
        assertSilent(player)
        runCurrent()

        assertEquals(listOf("focus", "start $SONG", "release $SONG", "focus back"), sounds.log)
        assertEquals(0, failures)
    }

    @Test
    fun anotherSoundStartsOnlyAfterTheFirstIsGone() = runTest {
        val player = player()
        player.toggle(SONG)
        runCurrent()

        player.toggle(MEMO)
        runCurrent()

        assertEquals(MEMO, player.playingUri)
        assertEquals(listOf("focus", "start $SONG", "release $SONG", "focus back", "focus", "start $MEMO"), sounds.log)
        player.release()
    }

    @Test
    fun aSoundStoppedBeforeItOpensIsNeverHeard() = runTest {
        val player = player()

        player.toggle(SONG)
        player.stop()
        runCurrent()

        assertSilent(player)
        assertFalse("start $SONG" in sounds.log)
    }

    @Test
    fun itStopsAtTheEnd() = runTest {
        val player = player()
        player.toggle(SONG)
        runCurrent()

        sounds.opened.single().ended.complete(Unit)
        runCurrent()

        assertSilent(player)
        assertEquals(listOf("release $SONG", "focus back"), sounds.log.takeLast(2))
        assertEquals(0, failures)
    }

    @Test
    fun itStopsQuietlyWhenAnotherAppTakesTheFocus() = runTest {
        val player = player()
        player.toggle(SONG)
        runCurrent()

        sounds.loseFocus()
        runCurrent()

        assertSilent(player)
        assertEquals(0, failures)
    }

    @Test
    fun aFileThatCannotPlayTellsTheUserAndNeverTakesTheFocus() = runTest {
        val player = player()

        player.toggle(BROKEN)
        runCurrent()

        assertSilent(player)
        assertEquals(1, failures)
        assertTrue(sounds.log.isEmpty())
    }

    @Test
    fun aSoundThatBreaksOffTellsTheUserAndIsReleased() = runTest {
        val player = player()
        player.toggle(SONG)
        runCurrent()

        sounds.opened.single().ended.completeExceptionally(IOException("broke off"))
        runCurrent()

        assertSilent(player)
        assertEquals(1, failures)
        assertEquals(listOf("release $SONG", "focus back"), sounds.log.takeLast(2))
    }

    @Test
    fun withoutTheFocusNothingPlays() = runTest {
        sounds.focusRefused = true
        val player = player()

        player.toggle(SONG)
        runCurrent()

        assertSilent(player)
        assertEquals(1, failures)
        assertEquals(listOf("release $SONG"), sounds.log)
    }

    @Test
    fun releasingWhileASoundPlaysLetsItGo() = runTest {
        val player = player()
        player.toggle(SONG)
        runCurrent()

        player.release()
        runCurrent()

        assertSilent(player)
        assertEquals(listOf("release $SONG", "focus back"), sounds.log.takeLast(2))
    }

    private companion object {
        const val SONG = "content://media/external/audio/media/1"
        const val MEMO = "content://media/external/audio/media/2"
        const val BROKEN = "content://media/external/audio/media/3"
    }
}
