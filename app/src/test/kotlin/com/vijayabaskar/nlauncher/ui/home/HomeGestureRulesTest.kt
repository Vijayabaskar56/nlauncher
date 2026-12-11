package com.vijayabaskar.nlauncher.ui.home

import com.vijayabaskar.nlauncher.settings.GestureAction
import com.vijayabaskar.nlauncher.settings.HomeGesture
import com.vijayabaskar.nlauncher.settings.HomeSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeGestureRulesTest {
    private val slop = 10f
    private val threshold = 100f

    // Drag direction

    @Test
    fun aDragInsideTheTouchSlopIsUndecided() {
        assertEquals(DragAxis.Undecided, classifyDrag(dx = 6f, dy = 6f, touchSlop = slop))
        assertEquals(DragAxis.Undecided, classifyDrag(dx = 0f, dy = 0f, touchSlop = slop))
    }

    @Test
    fun aMostlyHorizontalDragIsHorizontalEitherWay() {
        assertEquals(DragAxis.Horizontal, classifyDrag(dx = 12f, dy = 2f, touchSlop = slop))
        assertEquals(DragAxis.Horizontal, classifyDrag(dx = -12f, dy = -5f, touchSlop = slop))
    }

    @Test
    fun aVerticalDragIsLeftToTheList() {
        assertEquals(DragAxis.Other, classifyDrag(dx = 0f, dy = 12f, touchSlop = slop))
        assertEquals(DragAxis.Other, classifyDrag(dx = 3f, dy = -12f, touchSlop = slop))
    }

    @Test
    fun aSlightlyDiagonalScrollStillScrolls() {
        // Forty-five degrees and steeper belong to the list.
        assertEquals(DragAxis.Other, classifyDrag(dx = 8f, dy = 8f, touchSlop = slop))
        assertEquals(DragAxis.Other, classifyDrag(dx = 10f, dy = 6f, touchSlop = slop))
    }

    // Swipes

    @Test
    fun aSwipePastTheThresholdNamesItsDirection() {
        assertEquals(HomeGesture.SwipeRight, swipeFor(dx = 100f, threshold = threshold))
        assertEquals(HomeGesture.SwipeLeft, swipeFor(dx = -140f, threshold = threshold))
    }

    @Test
    fun aShortSwipeIsNothing() {
        assertNull(swipeFor(dx = 99f, threshold = threshold))
        assertNull(swipeFor(dx = -40f, threshold = threshold))
        assertNull(swipeFor(dx = 0f, threshold = threshold))
    }

    // Pull down

    @Test
    fun aPullFromTheTopFiresOnceItPassesTheThreshold() {
        val pull = PullDownTracker(threshold)
        pull.onDown(isAtTop = true)
        assertFalse(pull.onScroll(consumedY = 0f, availableY = 60f))
        assertTrue(pull.onScroll(consumedY = 0f, availableY = 50f))
    }

    @Test
    fun aPullFiresOncePerDrag() {
        val pull = PullDownTracker(threshold)
        pull.onDown(isAtTop = true)
        assertTrue(pull.onScroll(consumedY = 0f, availableY = 120f))
        assertFalse(pull.onScroll(consumedY = 0f, availableY = 120f))
        assertFalse(pull.onScroll(consumedY = 0f, availableY = 120f))

        pull.onDown(isAtTop = true)
        assertTrue(pull.onScroll(consumedY = 0f, availableY = 120f))
    }

    @Test
    fun aScrollBackToTheTopDoesNotPull() {
        val pull = PullDownTracker(threshold)
        pull.onDown(isAtTop = false)
        assertFalse(pull.onScroll(consumedY = 300f, availableY = 0f))
        assertFalse(pull.onScroll(consumedY = 20f, availableY = 80f))
        assertFalse(pull.onScroll(consumedY = 0f, availableY = 200f))
    }

    @Test
    fun aDragThatScrollsTheListFirstIsNotAPull() {
        val pull = PullDownTracker(threshold)
        pull.onDown(isAtTop = true)
        assertFalse(pull.onScroll(consumedY = -40f, availableY = 0f))
        assertFalse(pull.onScroll(consumedY = 40f, availableY = 0f))
        assertFalse(pull.onScroll(consumedY = 0f, availableY = 200f))
    }

    @Test
    fun aSubPixelConsumptionAtTheTopIsStillAPull() {
        // A lazy list reports a delta of half a pixel or less as consumed even when it cannot move.
        val pull = PullDownTracker(threshold)
        pull.onDown(isAtTop = true)
        assertFalse(pull.onScroll(consumedY = 0.4f, availableY = 0f))
        assertTrue(pull.onScroll(consumedY = 0f, availableY = 120f))
    }

    @Test
    fun anUpwardDragAtTheTopTakesBackPullDistance() {
        val pull = PullDownTracker(threshold)
        pull.onDown(isAtTop = true)
        assertFalse(pull.onScroll(consumedY = 0f, availableY = 80f))
        assertFalse(pull.onScroll(consumedY = 0f, availableY = -60f))
        assertFalse(pull.onScroll(consumedY = 0f, availableY = 60f))
        assertTrue(pull.onScroll(consumedY = 0f, availableY = 30f))
    }

    @Test
    fun nothingPullsBeforeTheFirstTouch() {
        val pull = PullDownTracker(threshold)
        assertFalse(pull.onScroll(consumedY = 0f, availableY = 500f))
    }

    // Settings

    @Test
    fun onlyGesturesWithAnActionAreActive() {
        val home = HomeSettings(
            gestures = mapOf(
                HomeGesture.SwipeLeft to GestureAction.QuickSettings,
                HomeGesture.LongPress to GestureAction.None,
            ),
        )
        assertEquals(
            mapOf(
                HomeGesture.PullDown to GestureAction.Notifications,
                HomeGesture.SwipeLeft to GestureAction.QuickSettings,
            ),
            home.activeGestureActions(query = ""),
        )
    }

    @Test
    fun noGestureIsActiveWhileAQueryIsTyped() {
        val home = HomeSettings(gestures = mapOf(HomeGesture.SwipeLeft to GestureAction.QuickSettings))
        assertEquals(emptyMap<HomeGesture, GestureAction>(), home.activeGestureActions(query = "chr"))
    }

    @Test
    fun aQueryOfOnlySpacesKeepsTheGestures() {
        assertEquals(
            HomeSettings().activeGestureActions(query = ""),
            HomeSettings().activeGestureActions(query = "  "),
        )
    }

    @Test
    fun lockingTheScreenIsOfferedFromAndroid9() {
        assertFalse(GestureAction.LockScreen in gestureActionsOn(sdkInt = 27))
        assertEquals(GestureAction.entries, gestureActionsOn(sdkInt = 28))
    }

    @Test
    fun everyOtherActionIsOfferedOnTheOldestAndroid() {
        assertEquals(GestureAction.entries - GestureAction.LockScreen, gestureActionsOn(sdkInt = 26))
    }

    @Test
    fun choosingAnotherActionStoresIt() {
        val home = HomeSettings().withGestureAction(HomeGesture.DoubleTap, GestureAction.QuickSettings)
        assertEquals(mapOf(HomeGesture.DoubleTap to GestureAction.QuickSettings), home.gestures)
        assertEquals(GestureAction.QuickSettings, home.actionFor(HomeGesture.DoubleTap))
    }

    @Test
    fun choosingTheDefaultActionRemovesTheEntry() {
        val home = HomeSettings(gestures = mapOf(HomeGesture.PullDown to GestureAction.QuickSettings))
            .withGestureAction(HomeGesture.PullDown, GestureAction.Notifications)
        assertEquals(emptyMap<HomeGesture, GestureAction>(), home.gestures)
        assertEquals(GestureAction.Notifications, home.actionFor(HomeGesture.PullDown))
    }

    @Test
    fun turningOffAGestureWithAnActionByDefaultIsStored() {
        val home = HomeSettings().withGestureAction(HomeGesture.LongPress, GestureAction.None)
        assertEquals(mapOf(HomeGesture.LongPress to GestureAction.None), home.gestures)
    }
}
