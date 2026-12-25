package com.vijayabaskar.nlauncher.system

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FrameHintsTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private var active by mutableStateOf(false)

    private fun hintThreads(): Int = Thread.getAllStackTraces().keys.count { thread -> thread.name == "frame-hints" && thread.isAlive }

    private fun assertHintThreads(expected: Int) {
        rule.waitForIdle()
        val deadline = System.nanoTime() + 5_000_000_000L
        while (hintThreads() != expected && System.nanoTime() < deadline) Thread.sleep(10)
        assertEquals(expected, hintThreads())
    }

    @Test
    fun theMainThreadGetsHalfOfAFrame() {
        assertEquals(4_166_666L, mainThreadTargetNanos(120f))
        assertEquals(8_333_333L, mainThreadTargetNanos(60f))
        assertEquals("a display that does not say runs at 60 Hz", 8_333_333L, mainThreadTargetNanos(0f))
    }

    @Test
    fun itRunsOnlyWhileActiveAndStartedAndLeavesNoThreadBehind() {
        rule.setContent { FrameHints(rule.activity, active) }
        assertHintThreads(0)
        active = true
        assertHintThreads(1)
        rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        assertHintThreads(0)
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        assertHintThreads(1)
        active = false
        assertHintThreads(0)
    }
}
