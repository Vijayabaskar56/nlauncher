package com.vijayabaskar.nlauncher

import android.window.BackEvent
import androidx.activity.BackEventCompat
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.ViewModelProvider
import com.vijayabaskar.nlauncher.ui.LauncherViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The tag manager's two places in the real activity, which owns how it opens and closes there. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class TagManagerWiringTest {
    @get:Rule
    val compose = createAndroidComposeRule<LauncherActivity>()

    private val viewModel by lazy { ViewModelProvider(compose.activity)[LauncherViewModel::class.java] }

    /** The stored settings load off the main thread, and until then nothing draws; see LauncherLaunchTest. */
    private fun waitForHome() = compose.waitUntil(timeoutMillis = 60_000) {
        compose.onAllNodesWithContentDescription("Open search").fetchSemanticsNodes().isNotEmpty()
    }

    private fun newTagTop() = compose.onNodeWithText("New tag").getUnclippedBoundsInRoot().top.value

    private fun back(progress: Float) = BackEventCompat(touchX = 0f, touchY = 400f, progress = progress, swipeEdge = BackEvent.EDGE_LEFT)

    @Test
    fun overSearchTheManagerFollowsTheBackGestureAndReturnsWhenItIsCancelled() {
        waitForHome()
        compose.runOnUiThread {
            viewModel.openSearch()
            viewModel.openTags()
        }
        compose.waitForIdle()
        val rest = newTagTop()
        val dispatcher = compose.activity.onBackPressedDispatcher

        compose.runOnUiThread { dispatcher.dispatchOnBackStarted(back(0f)) }
        val tops = listOf(0.1f, 0.5f, 0.9f).map { progress ->
            compose.runOnUiThread { dispatcher.dispatchOnBackProgressed(back(progress)) }
            compose.waitForIdle()
            newTagTop()
        }

        assertTrue("it moves on with the finger: $rest, then $tops", rest < tops[0] && tops[0] < tops[1] && tops[1] < tops[2])
        compose.runOnUiThread { dispatcher.dispatchOnBackCancelled() }
        compose.waitForIdle()
        assertEquals(rest, newTagTop(), 0.5f)
    }

    @Test
    fun overSettingsTheManagerSlidesAwayOnBackAndLeavesSettingsOpen() {
        waitForHome()
        compose.runOnUiThread {
            viewModel.openSettings()
            viewModel.openTagsFromSettings()
        }
        compose.waitForIdle()
        val rest = newTagTop()

        compose.mainClock.autoAdvance = false
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(64)
        assertTrue("it slides down as it leaves", newTagTop() > rest)

        compose.mainClock.advanceTimeBy(2_000)
        compose.onNodeWithText("New tag").assertDoesNotExist()
        assertFalse(viewModel.isTagManagerOverSettings)
        assertTrue(viewModel.isSettingsOpen)
    }
}
