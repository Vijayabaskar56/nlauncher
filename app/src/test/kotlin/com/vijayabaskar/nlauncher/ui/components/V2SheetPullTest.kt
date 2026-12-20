package com.vijayabaskar.nlauncher.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.settings.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Surface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The reported bug: a sheet whose content scrolls closed only from its drag handle. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class V2SheetPullTest {
    @get:Rule
    val rule = createComposeRule()

    private fun setSheet(onDismiss: () -> Unit): LazyListState {
        lateinit var listState: LazyListState
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                listState = rememberLazyListState()
                V2BottomSheet(onDismiss = onDismiss) {
                    LazyColumn(state = listState, modifier = Modifier.fillMaxWidth().testTag("list")) {
                        items(60) { index ->
                            Box(Modifier.fillMaxWidth().height(48.dp)) { Text("Row $index") }
                        }
                    }
                }
            }
        }
        rule.waitForIdle()
        return listState
    }

    @Test
    fun aSwipeDownOnAListAtItsTopClosesTheSheet() {
        var dismissed = 0
        setSheet { dismissed++ }
        rule.onNodeWithTag("list").performTouchInput {
            swipeDown(startY = top + 10f, endY = top + 400f, durationMillis = 300)
        }
        rule.waitForIdle()
        assertEquals(1, dismissed)
    }

    @Test
    fun aSwipeDownOnAScrolledListScrollsItInstead() {
        var dismissed = 0
        val listState = setSheet { dismissed++ }
        rule.onNodeWithTag("list").performTouchInput {
            swipeUp(startY = bottom - 10f, endY = top + 10f, durationMillis = 600)
        }
        rule.waitForIdle()
        assertTrue("the list scrolled down first", listState.firstVisibleItemIndex > 3)
        rule.onNodeWithTag("list").performTouchInput {
            swipeDown(startY = top + 10f, endY = top + 110f, durationMillis = 600)
        }
        rule.waitForIdle()
        assertEquals("the swipe scrolled the list, the sheet stays", 0, dismissed)
    }

    @Test
    fun aFlingThatRunsIntoTheTopDoesNotCloseTheSheet() {
        var dismissed = 0
        val listState = setSheet { dismissed++ }
        rule.onNodeWithTag("list").performTouchInput {
            swipeUp(startY = top + 130f, endY = top + 10f, durationMillis = 600)
        }
        rule.waitForIdle()
        assertTrue("the list scrolled a little", listState.firstVisibleItemScrollOffset > 0 || listState.firstVisibleItemIndex > 0)
        rule.onNodeWithTag("list").performTouchInput {
            swipeDown(startY = top + 10f, endY = top + 90f, durationMillis = 40)
        }
        rule.waitForIdle()
        assertEquals("only a finger pull closes; the fling's leftover does not", 0, dismissed)
        assertEquals(0, listState.firstVisibleItemIndex)
    }
}
