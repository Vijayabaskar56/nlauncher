package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A remove badge that is fading out is only a picture: a late tap must not remove the item. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class EditChromeVisibilityTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun aBadgeOnItsWayOutTakesNoTap() {
        var editing by mutableStateOf(true)
        var removals = 0
        rule.setContent {
            Box(Modifier.size(48.dp).testTag("tile")) {
                EditChromeVisibility(visible = editing, animationsDisabled = false) {
                    Box(Modifier.size(48.dp).testTag("badge").clickable { removals++ })
                }
            }
        }
        rule.onNodeWithTag("tile").performTouchInput { click() }
        rule.runOnIdle { assertEquals(1, removals) }

        rule.mainClock.autoAdvance = false
        rule.runOnUiThread { editing = false }
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
        rule.onNodeWithTag("tile").performTouchInput { click() }

        assertEquals(1, removals)
    }
}
