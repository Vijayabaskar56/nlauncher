package com.vijayabaskar.nlauncher.ui

import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsCompat.Type
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Home hides its status bar without moving: what is laid out below the bar stays where it was. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class RestingSystemBarsTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var view: View

    /** The insets the system sends: a hidden bar takes no space, and still reports the space it would take. */
    private fun statusBar(isVisible: Boolean) {
        val bar = Insets.of(0, STATUS_BAR, 0, 0)
        val insets = WindowInsetsCompat.Builder()
            .setInsets(Type.statusBars(), if (isVisible) bar else Insets.NONE)
            .setInsetsIgnoringVisibility(Type.statusBars(), bar)
            .setVisible(Type.statusBars(), isVisible)
            .build()
        rule.runOnUiThread { ViewCompat.dispatchApplyWindowInsets(view, insets) }
        rule.waitForIdle()
    }

    private fun contentTop(): Dp = rule.onNodeWithTag("content").getUnclippedBoundsInRoot().top

    @Test
    fun `content keeps its place as the status bar hides and returns`() {
        rule.setContent {
            view = LocalView.current
            Box(Modifier.fillMaxSize().windowInsetsPadding(restingSystemBars())) {
                Box(Modifier.fillMaxSize().testTag("content"))
            }
        }
        rule.waitForIdle()

        statusBar(isVisible = true)
        assertEquals(STATUS_BAR.dp, contentTop())
        statusBar(isVisible = false)
        assertEquals(STATUS_BAR.dp, contentTop())
        statusBar(isVisible = true)
        assertEquals(STATUS_BAR.dp, contentTop())
    }

    private companion object {
        /** In pixels, which are dp at mdpi. */
        const val STATUS_BAR = 32
    }
}
