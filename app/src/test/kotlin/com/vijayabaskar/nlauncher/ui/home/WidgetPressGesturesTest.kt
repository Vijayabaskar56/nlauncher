package com.vijayabaskar.nlauncher.ui.home

import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.vijayabaskar.nlauncher.settings.GestureAction
import com.vijayabaskar.nlauncher.settings.HomeGesture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * A hosted widget is an Android view that Compose hands touches to after its ancestors. These
 * drive a real clickable view inside the page gestures, the way a widget sits on Home.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class WidgetPressGesturesTest {
    @get:Rule
    val rule = createComposeRule()

    private val pageGestures = mutableListOf<HomeGesture>()
    private val follows = mutableListOf<Float>()
    private var held = false
    private var heldEver = false
    private var menus = 0
    private var dragStarts = 0
    private var dragMoves = 0
    private var dragEnds = 0
    private var dragCancels = 0
    private var viewClicks = 0

    private fun show() {
        rule.setContent {
            Box(
                Modifier
                    .size(412.dp, 800.dp)
                    .testTag("page")
                    .homePageGestures(
                        gestures = mapOf(
                            HomeGesture.SwipeUp to GestureAction.OpenSearch,
                            HomeGesture.DoubleTap to GestureAction.LockScreen,
                            HomeGesture.LongPress to GestureAction.HomeMenu,
                        ),
                        pxPerDp = 1f,
                        accessibilityActions = emptyList(),
                        onGesture = { gesture, _ -> pageGestures += gesture },
                        onSwipeUpFollow = { progress -> follows += progress },
                        onSwipeUpRelease = { _, _ -> },
                        isEmptySpace = { _, position -> position.y < 300f || position.y > 500f },
                        allowed = { !held },
                    ),
            ) {
                Box(
                    Modifier
                        .offset(y = 300.dp)
                        .size(412.dp, 200.dp)
                        .testTag("widget")
                        .widgetPressGestures(
                            WidgetPressCallbacks(
                                canStart = { true },
                                onHeld = { value ->
                                    held = value
                                    if (value) heldEver = true
                                },
                                onMenu = { menus++ },
                                onDragStart = {
                                    dragStarts++
                                    true
                                },
                                onDragMove = { dragMoves++ },
                                onDragEnd = { dragEnds++ },
                                onDragCancel = { dragCancels++ },
                            ),
                        ),
                ) {
                    AndroidView(
                        factory = { context ->
                            View(context).apply { setOnClickListener { viewClicks++ } }
                        },
                        modifier = Modifier.size(412.dp, 200.dp),
                    )
                }
            }
        }
    }

    @Test
    fun aTapReachesTheWidgetsOwnView() {
        show()
        rule.onNodeWithTag("widget").performTouchInput { click() }
        rule.waitForIdle()
        assertEquals(1, viewClicks)
        assertEquals(0, menus)
        assertTrue(pageGestures.isEmpty())
    }

    @Test
    fun aLongPressInPlaceOpensTheWidgetMenuNotTheHomeMenu() {
        show()
        rule.onNodeWithTag("widget").performTouchInput { longClick() }
        rule.waitForIdle()
        assertEquals(1, menus)
        assertTrue(heldEver)
        assertFalse(held)
        assertEquals(0, viewClicks)
        assertTrue("page gestures fired: $pageGestures", pageGestures.isEmpty())
    }

    @Test
    fun aLongPressWithStillMovesStillOpensTheMenu() {
        show()
        rule.onNodeWithTag("widget").performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            moveBy(Offset(0f, 0f))
            moveBy(Offset(1f, 0f))
            up()
        }
        rule.waitForIdle()
        assertEquals(1, menus)
        assertEquals(0, dragStarts)
    }

    @Test
    fun liftingThenSwipingUpDragsTheWidgetAndNeverOpensSearch() {
        show()
        rule.onNodeWithTag("widget").performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            repeat(10) {
                moveBy(Offset(0f, -40f))
                advanceEventTime(16)
            }
            up()
        }
        rule.waitForIdle()
        assertEquals(1, dragStarts)
        assertTrue(dragMoves > 0)
        assertEquals(1, dragEnds)
        assertEquals(0, dragCancels)
        assertEquals(0, menus)
        assertEquals(0, viewClicks)
        assertTrue("swipe-up followed the drag: $follows", follows.isEmpty())
        assertTrue("page gestures fired: $pageGestures", pageGestures.isEmpty())
    }

    @Test
    fun aQuickSwipeUpOnTheWidgetIsStillASwipeUp() {
        show()
        rule.onNodeWithTag("widget").performTouchInput {
            down(center)
            repeat(10) {
                moveBy(Offset(0f, -40f))
                advanceEventTime(16)
            }
            up()
        }
        rule.waitForIdle()
        assertTrue("swipe-up did not follow", follows.isNotEmpty())
        assertEquals(0, dragStarts)
        assertEquals(0, menus)
    }

    @Test
    fun aDoubleTapOnTheWidgetIsNotAPageDoubleTap() {
        show()
        rule.onNodeWithTag("widget").performTouchInput { doubleClick() }
        rule.waitForIdle()
        assertFalse(HomeGesture.DoubleTap in pageGestures)

        rule.onNodeWithTag("page").performTouchInput { doubleClick(Offset(100f, 100f)) }
        rule.waitForIdle()
        assertTrue(HomeGesture.DoubleTap in pageGestures)
    }

    @Test
    fun aDragUnderTheEditZoomReportsWhereTheFingerIsInTheWindow() {
        val starts = mutableListOf<Offset>()
        val moves = mutableListOf<Offset>()
        var rootOrigin = Offset.Zero
        rule.setContent {
            Box(
                Modifier
                    .size(400.dp, 800.dp)
                    .onGloballyPositioned { layout -> rootOrigin = layout.positionInWindow() }
                    .testTag("root"),
            ) {
                // Edit mode zooms the page about its centre, as the page card does.
                Box(Modifier.fillMaxSize().graphicsLayer { scaleX = 0.5f; scaleY = 0.5f }) {
                    Box(
                        Modifier
                            .offset(y = 400.dp)
                            .size(400.dp, 200.dp)
                            .widgetPressGestures(
                                WidgetPressCallbacks(
                                    canStart = { true },
                                    onHeld = {},
                                    onMenu = {},
                                    onDragStart = { position ->
                                        starts += position
                                        true
                                    },
                                    onDragMove = { position -> moves += position },
                                    onDragEnd = {},
                                    onDragCancel = {},
                                ),
                            ),
                    )
                }
            }
        }
        rule.onNodeWithTag("root").performTouchInput {
            down(Offset(250f, 450f))
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            moveTo(Offset(250f, 300f))
            advanceEventTime(16)
            moveTo(Offset(250f, 200f))
            advanceEventTime(16)
            up()
        }
        rule.waitForIdle()
        assertEquals(listOf(rootOrigin + Offset(250f, 300f)), starts)
        assertEquals(rootOrigin + Offset(250f, 200f), moves.last())
    }
}
