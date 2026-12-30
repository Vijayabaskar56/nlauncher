package com.vijayabaskar.nlauncher.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class V2HomePreviewTest {
    @get:Rule
    val rule = createComposeRule()

    private fun grid(columns: Int, rows: Int, items: List<V2PreviewItem>) =
        V2PreviewGrid(columns, rows, cellWidth = 60.dp, cellHeight = 60.dp, gapX = 12.dp, gapY = 12.dp, iconSize = 48.dp, labelBlock = 0.dp, items = items)

    @Test
    fun aCellIsEmptyUnlessAnItemReachesOverIt() {
        val wide = V2PreviewItem(key = "widget", x = 0, y = 0, spanX = 2, spanY = 2)
        val icon = V2PreviewItem(key = "icon", x = 2, y = 1, isIcon = true)

        assertEquals(listOf(2 to 0, 0 to 2, 1 to 2, 2 to 2), grid(3, 3, listOf(wide, icon)).emptyCells())
    }

    @Test
    fun anItemMovesOverToItsNewCellAndTheMiniatureTakesNoTaps() {
        val item = mutableStateOf(V2PreviewItem(key = "icon", x = 0, y = 0, isIcon = true))
        var at = Offset.Zero
        var taps = 0
        rule.setContent {
            NLauncherTheme {
                V2HomePreview(
                    state = V2HomePreviewState(412.dp, 915.dp, grid(4, 5, listOf(item.value)), grid(4, 1, emptyList()), showStatusBar = true),
                    wallpaper = Color.Gray,
                    searchHint = "Search",
                    description = "Preview",
                    modifier = Modifier.size(400.dp, 300.dp),
                ) {
                    Box(Modifier.fillMaxSize().onGloballyPositioned { at = it.positionInRoot() }.clickable { taps++ })
                }
            }
        }
        rule.waitForIdle()
        val start = at
        rule.mainClock.autoAdvance = false
        item.value = item.value.copy(x = 3)
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(80)
        // The clock moves the spring; the layout it asks for runs when the thread is next idle.
        val onTheWay = rule.runOnIdle { at }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()

        assertTrue("started at $start, was at $onTheWay, came to $at", start.x < onTheWay.x && onTheWay.x < at.x)
        rule.onNodeWithContentDescription("Preview").performTouchInput { click(at + Offset(5f, 5f)) }
        assertEquals(0, taps)
        // The search bar's own words are part of the picture.
        rule.onAllNodesWithText("Search").assertCountEquals(0)
    }
}
