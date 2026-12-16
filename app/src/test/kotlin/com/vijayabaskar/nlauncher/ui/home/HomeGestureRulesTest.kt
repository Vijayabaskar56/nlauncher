package com.vijayabaskar.nlauncher.ui.home

import com.vijayabaskar.nlauncher.settings.GestureAction
import com.vijayabaskar.nlauncher.settings.HomeGesture
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.ui.Surface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class HomeGestureRulesTest {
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
