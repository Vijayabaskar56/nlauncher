package com.vijayabaskar.nlauncher

import android.view.ViewGroup
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.lifecycle.ViewModelProvider
import com.vijayabaskar.nlauncher.ui.LauncherViewModel
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** With a keyboard or a screen reader, Settings in the real activity hides Home and Search under it. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class SettingsFocusTest {
    @get:Rule
    val compose = createAndroidComposeRule<LauncherActivity>()

    private val viewModel by lazy { ViewModelProvider(compose.activity)[LauncherViewModel::class.java] }

    /** The stored settings load off the main thread, and until then nothing draws; see LauncherLaunchTest. */
    private fun waitForHome() = compose.waitUntil(timeoutMillis = 60_000) {
        compose.onAllNodesWithContentDescription("Open search").fetchSemanticsNodes().isNotEmpty()
    }

    private fun assertTabStaysInSettings() {
        leaveTouchMode()
        val visited = (1..20).map { step ->
            compose.onRoot().performKeyInput { pressKey(Key.Tab) }
            compose.waitForIdle()
            val focused = compose.onNode(isFocused(), useUnmergedTree = true).fetchSemanticsNode()
            // Only what is under Settings lies in a part of the screen whose semantics are cleared.
            val underSettings = generateSequence(focused.parent) { node -> node.parent }.any { node -> node.config.isClearingSemantics }
            assertFalse("Tab $step left Settings", underSettings)
            focused.id
        }
        assertTrue("Tab goes through the page, and saw ${visited.toSet().size} places", visited.toSet().size > 8)
    }

    /** On a phone the first key press does this; an injected one does not. */
    private fun leaveTouchMode() {
        compose.runOnUiThread {
            val content = compose.activity.findViewById<ViewGroup>(android.R.id.content)
            (content.getChildAt(0) as ViewGroup).getChildAt(0).requestFocusFromTouch()
        }
        compose.waitForIdle()
    }

    @Test
    fun overHomeTabStaysInSettingsAndHomeIsNotRead() {
        waitForHome()
        compose.runOnUiThread { viewModel.openSettings() }
        compose.waitForIdle()

        compose.onNodeWithContentDescription("Open search").assertDoesNotExist()
        assertTabStaysInSettings()

        compose.runOnUiThread { viewModel.closeSettings() }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Open search").assertExists()
    }

    @Test
    fun overSearchTabStaysInSettings() {
        waitForHome()
        compose.runOnUiThread { viewModel.openSearch() }
        compose.waitForIdle()
        compose.runOnUiThread { viewModel.openSettings() }
        compose.waitForIdle()

        assertTabStaysInSettings()
    }
}
