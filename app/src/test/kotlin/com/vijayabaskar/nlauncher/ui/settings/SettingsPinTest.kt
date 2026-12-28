package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.components.V2CollapsedHeaderGap
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A pinned item and the page's collapsing header, which share one scroll. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class SettingsPinTest {
    @get:Rule
    val rule = createComposeRule()

    private val scroll = ScrollState(0)
    private val underTheBar = V2Spacing.pageTopPadding + V2Spacing.touchTarget + V2CollapsedHeaderGap

    @Before
    fun showPage() = rule.setContent {
        NLauncherTheme(ThemeSettings(), surface = V2Surface.Page) {
            val pin = remember { SettingsPin(scroll) }
            SettingsScrollPage(title = "Page", onBack = {}, scrollState = scroll, pin = pin) {
                Box(Modifier.pinned(pin).fillMaxWidth().height(180.dp).testTag("pinned"))
                Box(Modifier.fillMaxWidth().height(2000.dp))
            }
        }
    }

    private fun pinnedTop(): Dp = rule.onNodeWithTag("pinned").getUnclippedBoundsInRoot().top

    private fun scrollTo(offset: Int) {
        rule.runOnIdle { runBlocking { scroll.scrollTo(offset) } }
        rule.waitForIdle()
    }

    /** Drags the page up by [distance] and holds still before letting go, so there is no fling. */
    private fun dragUp(distance: Float) {
        rule.onRoot().performTouchInput {
            down(Offset(centerX, 700f))
            repeat(10) { moveBy(Offset(0f, -distance / 10), delayMillis = 30) }
            repeat(5) { moveBy(Offset.Zero, delayMillis = 50) }
            up()
        }
        rule.waitForIdle()
    }

    @Test
    fun itScrollsWithTheTitleAndThenRestsUnderTheBar() {
        val start = pinnedTop()

        scrollTo(20)
        assertEquals(start.value - 20f, pinnedTop().value, 0.5f)

        scrollTo(900)
        assertEquals(underTheBar.value, pinnedTop().value, 0.5f)
    }

    @Test
    fun aPageLetGoPartWayComesToRestWithTheItemInItsPlace() {
        dragUp(distance = 55f)

        val collapsedAt = scroll.value
        assertTrue("scrolled by $collapsedAt", collapsedAt > 0)
        assertEquals(underTheBar.value, pinnedTop().value, 0.5f)

        // The header rests at the very offset the item starts to hold: one pixel on, it has not moved.
        scrollTo(collapsedAt + 1)
        assertEquals(underTheBar.value, pinnedTop().value, 0.5f)
        scrollTo(collapsedAt - 1)
        assertEquals(underTheBar.value + 1f, pinnedTop().value, 0.5f)
    }

    @Test
    fun aPageBarelyMovedGoesBackToItsTop() {
        val start = pinnedTop()

        dragUp(distance = 22f)

        assertEquals(0, scroll.value)
        assertEquals(start.value, pinnedTop().value, 0.5f)
    }
}
