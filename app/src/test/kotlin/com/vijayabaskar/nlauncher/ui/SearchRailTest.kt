package com.vijayabaskar.nlauncher.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A letter on the A-Z rail takes its list there at once, however near it is. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class SearchRailTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun aNearJumpLandsInOneFrame() {
        rule.mainClock.autoAdvance = false
        val list = LazyListState()
        lateinit var rail: RailJumpState
        rule.setContent {
            rail = rememberRailJumpState()
            LazyColumn(state = list) { items(200) { Box(Modifier.height(56.dp)) } }
        }
        rule.mainClock.advanceTimeByFrame()
        rule.runOnUiThread { rail.jump('B', list, index = 5) }
        rule.waitForIdle()
        rule.mainClock.advanceTimeByFrame()
        assertEquals(5, list.firstVisibleItemIndex)
        assertEquals(0, list.firstVisibleItemScrollOffset)
        assertEquals('B', rail.letter)
    }
}
