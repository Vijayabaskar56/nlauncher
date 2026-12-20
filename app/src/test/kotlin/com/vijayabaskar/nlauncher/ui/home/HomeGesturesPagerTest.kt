package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.settings.GestureAction
import com.vijayabaskar.nlauncher.settings.HomeGesture
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The page gestures inside a real three-page pager, with a tappable tile on each page: the pager
 * keeps its sideways swipes, slanted swipes up still fire, a last-page swipe fires only where the
 * pager cannot turn, and a second finger landing on a tile still makes a pinch.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class HomeGesturesPagerTest {
    @get:Rule
    val rule = createComposeRule()

    private val fired = mutableListOf<HomeGesture>()
    private var tileTaps = 0
    private lateinit var pager: PagerState

    private val gestures = mapOf(
        HomeGesture.SwipeUp to GestureAction.LauncherSettings,
        HomeGesture.PullDown to GestureAction.Notifications,
        HomeGesture.EdgeSwipeLeft to GestureAction.OpenSearch,
        HomeGesture.PinchIn to GestureAction.WidgetPicker,
    )

    private fun show(initialPage: Int = 1) {
        rule.setContent {
            pager = rememberPagerState(initialPage = initialPage) { PAGES }
            HorizontalPager(state = pager, modifier = Modifier.fillMaxSize().testTag("pager")) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .homePageGestures(
                            gestures = gestures,
                            pxPerDp = 1f,
                            accessibilityActions = emptyList(),
                            onGesture = { gesture, _ -> fired += gesture },
                            pagerRoom = { PagerRoom(back = pager.canScrollBackward, forward = pager.canScrollForward) },
                        ),
                ) {
                    // A tile in the lower right, where a pinch's second finger lands.
                    Box(Modifier.offset(260.dp, 560.dp).size(96.dp).clickable { tileTaps++ })
                }
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun aSidewaysSwipeTurnsThePageAndFiresNothing() {
        show()
        rule.onNodeWithTag("pager").performTouchInput {
            swipe(Offset(330f, 400f), Offset(60f, 430f), durationMillis = 250)
        }
        rule.waitForIdle()
        assertEquals(2, pager.currentPage)
        assertEquals(emptyList<HomeGesture>(), fired)
    }

    @Test
    fun aSlantedSwipeUpFiresAndThePageStays() {
        show()
        rule.onNodeWithTag("pager").performTouchInput {
            // 46° off vertical: a thumb's arc, under the 50° the pager concedes.
            swipe(Offset(150f, 600f), Offset(150f + 124f, 600f - 120f), durationMillis = 350)
        }
        rule.waitForIdle()
        assertEquals(1, pager.currentPage)
        assertEquals(listOf(HomeGesture.SwipeUp), fired)
    }

    @Test
    fun aSwipeLeftOnTheLastPageFires() {
        show(initialPage = PAGES - 1)
        rule.onNodeWithTag("pager").performTouchInput {
            swipe(Offset(330f, 300f), Offset(150f, 305f), durationMillis = 250)
        }
        rule.waitForIdle()
        assertEquals(PAGES - 1, pager.currentPage)
        assertEquals(listOf(HomeGesture.EdgeSwipeLeft), fired)
    }

    @Test
    fun aPinchWhoseSecondFingerLandsOnATileFires() {
        show()
        rule.onNodeWithTag("pager").performTouchInput {
            down(0, Offset(80f, 200f))
            advanceEventTime(16)
            down(1, Offset(300f, 600f))
            repeat(12) { step ->
                advanceEventTime(16)
                updatePointerTo(0, Offset(80f + step * 8f, 200f + step * 16f))
                updatePointerTo(1, Offset(300f - step * 8f, 600f - step * 16f))
                move()
            }
            up(1)
            up(0)
        }
        rule.waitForIdle()
        assertEquals(listOf(HomeGesture.PinchIn), fired)
        assertEquals("the tile under the second finger was not tapped", 0, tileTaps)
        assertEquals(1, pager.currentPage)
    }

    private companion object {
        const val PAGES = 3
    }
}
