package com.vijayabaskar.nlauncher

import android.content.Intent
import android.window.BackEvent
import androidx.activity.BackEventCompat
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.vijayabaskar.nlauncher.system.LaunchActions
import com.vijayabaskar.nlauncher.ui.LauncherViewModel
import com.vijayabaskar.nlauncher.ui.Surface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** How Search and its panels come and go in the real activity, which decides what cuts. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class SurfaceMotionWiringTest {
    @get:Rule
    val compose = createAndroidComposeRule<LauncherActivity>()

    private val viewModel by lazy { ViewModelProvider(compose.activity)[LauncherViewModel::class.java] }

    /** The stored settings load off the main thread, and until then nothing draws; see LauncherLaunchTest. */
    private fun waitForHome() = compose.waitUntil(timeoutMillis = 60_000) { homeAnswers() }

    private fun homeAnswers() = compose.onAllNodesWithContentDescription("Open search").fetchSemanticsNodes().isNotEmpty()

    /** Search's field is the only one on these screens. */
    private fun searchShows() = compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty()

    private fun fieldTop() = compose.onNode(hasSetTextAction()).getUnclippedBoundsInRoot().top.value

    private fun topOf(text: String) = compose.onNodeWithText(text).getUnclippedBoundsInRoot().top.value

    private fun openSearchAndHoldTheClock() {
        waitForHome()
        compose.runOnUiThread { viewModel.openSearch() }
        compose.waitForIdle()
        assertTrue("Search is open", searchShows())
        compose.mainClock.autoAdvance = false
    }

    /** One frame for the change to compose, one for its effects to be drawn. */
    private fun twoFrames() = repeat(2) {
        compose.waitForIdle()
        compose.mainClock.advanceTimeByFrame()
    }

    private fun send(intent: Intent) = compose.runOnUiThread {
        InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(compose.activity, intent)
    }

    private fun back(progress: Float) = BackEventCompat(touchX = 0f, touchY = 400f, progress = progress, swipeEdge = BackEvent.EDGE_LEFT)

    @Test
    fun aHomePressCutsToHome() {
        openSearchAndHoldTheClock()
        send(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME))
        twoFrames()
        assertFalse("Search has gone", searchShows())
        assertTrue("Home answers", homeAnswers())
    }

    @Test
    fun aHomePressDuringTheBackGestureStaysOnHome() {
        openSearchAndHoldTheClock()
        val dispatcher = compose.activity.onBackPressedDispatcher
        compose.runOnUiThread {
            dispatcher.dispatchOnBackStarted(back(0f))
            dispatcher.dispatchOnBackProgressed(back(0.4f))
        }
        twoFrames()
        send(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME))
        twoFrames()
        compose.mainClock.advanceTimeBy(1_000)
        assertFalse("the cancelled gesture does not bring Search back", searchShows())
        assertTrue("Home answers", homeAnswers())
    }

    @Test
    fun leavingForAnAppLeavesNoExitToPlayOnReturn() {
        openSearchAndHoldTheClock()
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        twoFrames()
        assertFalse("Search went while the launcher was out of sight", searchShows())
        assertTrue("Home answers", homeAnswers())
    }

    @Test
    fun searchAskedForOnTheWayBackFromAnAppShows() {
        openSearchAndHoldTheClock()
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        // The Search tile: Search closes and opens again before Home draws a frame.
        send(Intent(LaunchActions.OPEN_SEARCH))
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        repeat(3) { twoFrames() }
        assertEquals(Surface.Search, viewModel.surface)
        assertTrue("Search shows", searchShows())
        assertFalse("and Home is behind it", homeAnswers())
    }

    @Test
    fun searchsPanelsAreInPlaceOnTheirFirstFrame() {
        openSearchAndHoldTheClock()
        compose.runOnUiThread { viewModel.openTags() }
        twoFrames()
        assertFalse("Search gives way at once", searchShows())
        val first = topOf("New tag")
        compose.mainClock.advanceTimeBy(1_000)
        assertEquals("the tag manager does not travel", topOf("New tag"), first, 0.01f)
    }

    @Test
    fun aPanelLeftByTheBackGestureGivesWayToSearchAlreadyInPlace() {
        waitForHome()
        compose.runOnUiThread { viewModel.openSearch() }
        compose.waitForIdle()
        val rest = fieldTop()
        compose.runOnUiThread { viewModel.openTags() }
        compose.waitForIdle()
        val dispatcher = compose.activity.onBackPressedDispatcher
        compose.runOnUiThread {
            dispatcher.dispatchOnBackStarted(back(0f))
            dispatcher.dispatchOnBackProgressed(back(0.8f))
        }
        compose.waitForIdle()

        compose.mainClock.autoAdvance = false
        compose.runOnUiThread { dispatcher.onBackPressed() }
        twoFrames()
        assertEquals("Search does not spring up from where the panel was", rest, fieldTop(), 0.01f)
    }
}
