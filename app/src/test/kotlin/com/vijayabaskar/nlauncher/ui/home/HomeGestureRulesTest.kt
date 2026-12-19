package com.vijayabaskar.nlauncher.ui.home

import com.vijayabaskar.nlauncher.settings.GestureAction
import com.vijayabaskar.nlauncher.settings.HomeGesture
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.ui.Surface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeGestureRulesTest {
    private val bothVertical = setOf(HomeGesture.SwipeUp, HomeGesture.PullDown)

    @Test
    fun aVerticalDragFiresSwipeUpOncePastTheThreshold() {
        val tracker = VerticalSwipeTracker(threshold = 72f, enabled = bothVertical)
        tracker.onDown()
        assertNull(tracker.onMove(-40f))
        assertEquals(HomeGesture.SwipeUp, tracker.onMove(-32f))
        assertNull(tracker.onMove(-200f))
    }

    @Test
    fun aDownwardDragFiresPullDown() {
        val tracker = VerticalSwipeTracker(threshold = 72f, enabled = bothVertical)
        tracker.onDown()
        assertNull(tracker.onMove(40f))
        assertEquals(HomeGesture.PullDown, tracker.onMove(32f))
        assertNull(tracker.onMove(200f))
    }

    @Test
    fun travelAgainstTheDirectionSubtractsFromTheThreshold() {
        val tracker = VerticalSwipeTracker(threshold = 72f, enabled = bothVertical)
        tracker.onDown()
        assertNull(tracker.onMove(40f))
        assertNull(tracker.onMove(-80f))
        assertEquals(HomeGesture.SwipeUp, tracker.onMove(-32f))
    }

    @Test
    fun aGestureThatDoesNothingIsNeverFired() {
        val upOnly = VerticalSwipeTracker(threshold = 72f, enabled = setOf(HomeGesture.SwipeUp))
        upOnly.onDown()
        assertNull(upOnly.onMove(100f))

        val noneEnabled = VerticalSwipeTracker(threshold = 72f, enabled = emptySet())
        noneEnabled.onDown()
        assertNull(noneEnabled.onMove(-100f))
        assertNull(noneEnabled.onMove(100f))
    }

    @Test
    fun aNewDragCanFireAgainAfterTheFingerWentDown() {
        val tracker = VerticalSwipeTracker(threshold = 72f, enabled = bothVertical)
        tracker.onDown()
        assertEquals(HomeGesture.SwipeUp, tracker.onMove(-100f))
        assertNull(tracker.onMove(200f))
        tracker.onDown()
        assertEquals(HomeGesture.PullDown, tracker.onMove(100f))
    }

    @Test
    fun onlyGesturesWithAnActionAreActiveOnHome() {
        val home = HomeSettings(
            gestures = mapOf(
                HomeGesture.PullDown to GestureAction.QuickSettings,
                HomeGesture.SwipeUp to GestureAction.QuickSettings,
                HomeGesture.LongPress to GestureAction.None,
            ),
        )
        assertEquals(
            mapOf(
                HomeGesture.PullDown to GestureAction.QuickSettings,
                HomeGesture.SwipeUp to GestureAction.QuickSettings,
            ),
            home.activeGestureActions(surface = Surface.Home),
        )
    }

    @Test
    fun theHomeDefaultsHaveSearchOnSwipeUpAndTheMenuOnLongPress() {
        assertEquals(
            mapOf(
                HomeGesture.PullDown to GestureAction.Notifications,
                HomeGesture.SwipeUp to GestureAction.OpenSearch,
                HomeGesture.LongPress to GestureAction.HomeMenu,
            ),
            HomeSettings().activeGestureActions(surface = Surface.Home),
        )
    }

    @Test
    fun theSearchSurfaceHasNoHomeGestures() {
        val home = HomeSettings(gestures = mapOf(HomeGesture.PullDown to GestureAction.QuickSettings))
        assertEquals(emptyMap<HomeGesture, GestureAction>(), home.activeGestureActions(surface = Surface.Search))
    }

    @Test
    fun lockingTheScreenIsOfferedFromAndroid9() {
        assertFalse(GestureAction.LockScreen in gestureActionsOn(sdkInt = 27))
        assertEquals(readyGestureActions, gestureActionsOn(sdkInt = 28))
    }

    @Test
    fun everyOtherActionIsOfferedOnTheOldestAndroid() {
        assertEquals(readyGestureActions - GestureAction.LockScreen, gestureActionsOn(sdkInt = 26))
    }

    @Test
    fun actionsThatDoNotRunYetAreNeverOffered() {
        val waiting = listOf(GestureAction.PowerMenu, GestureAction.Recents, GestureAction.LaunchResult, GestureAction.WidgetPanel)
        assertTrue(waiting.none { action -> action in gestureActionsOn(sdkInt = 36) })
    }

    @Test
    fun gesturesWithNoDetectorYetDoNothingEvenWhenSet() {
        val home = HomeSettings(gestures = mapOf(HomeGesture.EdgeSwipeLeft to GestureAction.OpenSearch, HomeGesture.HomeButton to GestureAction.QuickSettings))
        val active = home.activeGestureActions(surface = Surface.Home)
        assertFalse(HomeGesture.EdgeSwipeLeft in active)
        assertFalse(HomeGesture.HomeButton in active)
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
    fun anUntouchedSwipeUpToOpenSearchIsNeverStored() {
        val home = HomeSettings().withGestureAction(HomeGesture.SwipeUp, GestureAction.OpenSearch)
        assertEquals(emptyMap<HomeGesture, GestureAction>(), home.gestures)
    }

    @Test
    fun turningOffAGestureWithAnActionByDefaultIsStored() {
        val home = HomeSettings().withGestureAction(HomeGesture.LongPress, GestureAction.None)
        assertEquals(mapOf(HomeGesture.LongPress to GestureAction.None), home.gestures)
    }
}
