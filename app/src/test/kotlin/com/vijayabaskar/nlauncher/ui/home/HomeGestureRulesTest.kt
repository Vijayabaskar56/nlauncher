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
    @Test
    fun onlyGesturesWithAnActionAreActiveOnHome() {
        val home = HomeSettings(
            gestures = mapOf(
                HomeGesture.PullDown to GestureAction.QuickSettings,
                HomeGesture.SwipeUp to GestureAction.QuickSettings,
                HomeGesture.LongPress to GestureAction.None,
                HomeGesture.HomeButton to GestureAction.None,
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
    fun theHomeDefaultsHaveSearchOnSwipeUpAndHomeButtonAndTheMenuOnLongPress() {
        assertEquals(
            mapOf(
                HomeGesture.SwipeUp to GestureAction.OpenSearch,
                HomeGesture.PullDown to GestureAction.Notifications,
                HomeGesture.LongPress to GestureAction.HomeMenu,
                HomeGesture.HomeButton to GestureAction.OpenSearch,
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
    fun everyGestureIsListed() {
        assertEquals(HomeGesture.entries.toSet(), readyGestures.toSet())
        assertEquals(readyGestures.size, readyGestures.distinct().size)
    }

    @Test
    fun lockingTheScreenIsGreyedOutBeforeAndroid9() {
        val old = gestureActionChoices(sdkInt = 27).single { choice -> choice.action == GestureAction.LockScreen }
        assertEquals(GestureActionBlock.NeedsAndroid9, old.block)
        val new = gestureActionChoices(sdkInt = 28).single { choice -> choice.action == GestureAction.LockScreen }
        assertNull(new.block)
    }

    @Test
    fun everyOtherActionCanBeChosenOnTheOldestAndroid() {
        val blocked = gestureActionChoices(sdkInt = 26).filter { choice -> choice.block != null }.map { it.action }
        assertEquals(listOf(GestureAction.LockScreen), blocked)
    }

    @Test
    fun theWidgetPanelIsNotOfferedUntilItExists() {
        assertTrue(gestureActionChoices(sdkInt = 36).none { choice -> choice.action == GestureAction.WidgetPanel })
        val home = HomeSettings(gestures = mapOf(HomeGesture.DoubleTap to GestureAction.WidgetPanel))
        assertFalse(HomeGesture.DoubleTap in home.activeGestureActions(surface = Surface.Home))
    }

    @Test
    fun theAccessServiceRunsLockRecentsAndThePowerMenu() {
        val needing = GestureAction.entries.filter { action -> action.needsAccessService }
        assertEquals(listOf(GestureAction.LockScreen, GestureAction.PowerMenu, GestureAction.Recents), needing)
    }

    @Test
    fun newSlotsRunOnceSet() {
        val home = HomeSettings(
            gestures = mapOf(
                HomeGesture.EdgeSwipeLeft to GestureAction.OpenSearch,
                HomeGesture.PinchIn to GestureAction.WidgetPicker,
                HomeGesture.TwoFingerSwipeDown to GestureAction.QuickSettings,
            ),
        )
        val active = home.activeGestureActions(surface = Surface.Home)
        assertEquals(GestureAction.OpenSearch, active[HomeGesture.EdgeSwipeLeft])
        assertEquals(GestureAction.WidgetPicker, active[HomeGesture.PinchIn])
        assertEquals(GestureAction.QuickSettings, active[HomeGesture.TwoFingerSwipeDown])
    }

    @Test
    fun openAnAppWithNoTargetDoesNothing() {
        val home = HomeSettings(gestures = mapOf(HomeGesture.DoubleTap to GestureAction.LaunchResult))
        assertFalse(HomeGesture.DoubleTap in home.activeGestureActions(surface = Surface.Home))
    }

    @Test
    fun choosingAnAppStoresTheActionAndItsTarget() {
        val home = HomeSettings().withGestureTarget(HomeGesture.DoubleTap, "1:app:com.example/.Main@0")
        assertEquals(GestureAction.LaunchResult, home.actionFor(HomeGesture.DoubleTap))
        assertEquals("1:app:com.example/.Main@0", home.gestureTargets[HomeGesture.DoubleTap])
        assertEquals(GestureAction.LaunchResult, home.activeGestureActions(surface = Surface.Home)[HomeGesture.DoubleTap])
    }

    @Test
    fun choosingAnotherActionDropsTheAppTarget() {
        val home = HomeSettings()
            .withGestureTarget(HomeGesture.DoubleTap, "1:app:com.example/.Main@0")
            .withGestureAction(HomeGesture.DoubleTap, GestureAction.LockScreen)
        assertEquals(emptyMap<HomeGesture, String>(), home.gestureTargets)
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
