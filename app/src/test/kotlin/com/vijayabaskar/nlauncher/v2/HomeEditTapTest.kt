package com.vijayabaskar.nlauncher.v2

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.TileKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * In edit mode a tap on an item selects it. Only the remove badge itself, or a drop on Remove,
 * takes the item off Home. The device QA lost the Work folder to a plain tap on it.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class HomeEditTapTest {
    @get:Rule
    val rule = createComposeRule()

    private var latest: HomeSettings? = null

    private fun showEditableHome(withWidget: Boolean = false) {
        rule.setContent {
            V2Screenshot.Frame(V2Screenshot.SCREEN_WIDTH_DP, V2Screenshot.SCREEN_HEIGHT_DP, wallpaper = false) {
                ProductionEditableHomeFixture(withWidget = withWidget) { home -> latest = home }
            }
        }
        rule.waitForIdle()
        // The widget fills columns 1-2 of rows 3-4; the cell under Work, at (0, 3), stays empty.
        val work = rule.onNodeWithContentDescription("Work").getUnclippedBoundsInRoot()
        val underWork = Offset(
            x = ((work.left + work.right) / 2).value,
            y = (work.bottom + (work.bottom - work.top) / 2).value,
        )
        enterEditMode(rule, emptyPoint = underWork)
    }

    private fun folderCount(home: HomeSettings?): Int? =
        home?.tiles?.count { tile -> tile.kind == TileKind.Folder }

    @Test
    fun tappingAFolderInEditModeKeepsIt() {
        showEditableHome()

        rule.onNodeWithContentDescription("Work").performTouchInput { click(center) }
        rule.waitForIdle()

        assertNull("a tap wrote a change: ${latest?.tiles}", latest)
        assertNotNull(rule.onNodeWithContentDescription("Work").fetchSemanticsNode())
    }

    @Test
    fun tappingAnAppInEditModeKeepsIt() {
        showEditableHome()

        rule.onNodeWithContentDescription("Chrome").performTouchInput { click(center) }
        rule.waitForIdle()

        assertNull("a tap wrote a change: ${latest?.tiles}", latest)
    }

    @Test
    fun tappingAWidgetInEditModeKeepsIt() {
        showEditableHome(withWidget = true)

        rule.onNodeWithContentDescription("Widget").performTouchInput { click(center) }
        rule.waitForIdle()

        assertNull("a tap wrote a change: ${latest?.widgets}", latest)
    }

    @Test
    fun tappingTheRemoveBadgeRemovesTheItem() {
        showEditableHome()

        // Page tiles come before the dock's in the tree; the first badge belongs to Work at (0, 2).
        rule.onAllNodesWithContentDescription("Remove")[0].performClick()
        rule.waitForIdle()

        assertNotNull("the badge tap wrote nothing", latest)
        assertEquals(0, folderCount(latest))
    }
}
