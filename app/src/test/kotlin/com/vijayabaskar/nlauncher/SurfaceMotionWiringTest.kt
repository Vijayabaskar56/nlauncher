package com.vijayabaskar.nlauncher

import android.content.Intent
import android.window.BackEvent
import androidx.activity.BackEventCompat
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.vijayabaskar.nlauncher.settingsearch.LauncherSettingsSection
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

/** How Search, its panels and Settings come and go in the real activity, which decides what cuts. */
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

    /** The search pill at the foot of Settings' main page, named by its description. */
    private fun settingsPill() = compose.onNodeWithContentDescription("Search settings")

    private fun settingsTop() = settingsPill().getUnclippedBoundsInRoot().top.value

    /** In the unmerged tree, which still holds what a screen reader is kept from under Settings. */
    private fun homeSearchButton() =
        compose.onAllNodesWithContentDescription("Open search", useUnmergedTree = true).fetchSemanticsNodes().first().boundsInRoot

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
        fun newTagTop() = compose.onNodeWithText("New tag").getUnclippedBoundsInRoot().top.value
        val first = newTagTop()
        compose.mainClock.advanceTimeBy(1_000)
        assertEquals("the tag manager does not travel", newTagTop(), first, 0.01f)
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

    @Test
    fun settingsRiseAShortWayOverAHomeThatStaysStill() {
        waitForHome()
        val home = homeSearchButton()
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread { viewModel.openSettings() }
        twoFrames()
        val first = settingsTop()
        compose.mainClock.advanceTimeBy(1_000)
        assertEquals("Home neither shrinks nor moves", home, homeSearchButton())
        val rest = settingsTop()
        assertTrue("it comes up from under its place, $first to $rest", first > rest)
        assertTrue("no further than a settings page travels, $first to $rest", first - rest <= 28f)

        compose.runOnUiThread { viewModel.closeSettings() }
        twoFrames()
        compose.mainClock.advanceTimeBy(120)
        compose.waitForIdle()
        settingsPill().assertDoesNotExist()
    }

    @Test
    fun aHomePressDuringTheBackGestureOnSettingsStillClosesThem() {
        waitForHome()
        compose.runOnUiThread { viewModel.openSettings() }
        compose.waitForIdle()
        settingsPill().assertExists()
        val dispatcher = compose.activity.onBackPressedDispatcher
        compose.runOnUiThread {
            dispatcher.dispatchOnBackStarted(back(0f))
            dispatcher.dispatchOnBackProgressed(back(0.4f))
        }
        compose.waitForIdle()
        send(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME))
        compose.waitForIdle()
        settingsPill().assertDoesNotExist()
    }

    @Test
    fun homeAnswersATapWhileSettingsAreStillLeaving() {
        waitForHome()
        val search = homeSearchButton().center
        // A page of Settings with nothing of its own that opens Search.
        compose.runOnUiThread { viewModel.openSettings(LauncherSettingsSection.Appearance) }
        compose.waitForIdle()

        compose.mainClock.autoAdvance = false
        compose.runOnUiThread { viewModel.closeSettings() }
        twoFrames()
        assertTrue("still leaving", compose.onAllNodesWithText("Appearance").fetchSemanticsNodes().isNotEmpty())
        compose.onRoot().performTouchInput { click(search) }
        assertEquals(Surface.Search, viewModel.surface)
    }
}
