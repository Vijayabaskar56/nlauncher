package com.vijayabaskar.nlauncher.ui.home

import com.vijayabaskar.nlauncher.homegrid.HomeItemKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LaunchLandingRulesTest {
    private val icon = HomeItemKey.App("com.example.mail")
    private val other = HomeItemKey.App("com.example.maps")

    @Test
    fun returningFromTheOpenedAppLandsFromItsIcon() {
        val rules = LaunchLandingRules()
        rules.onLaunch(icon, nowMs = 1_000)

        assertEquals(LaunchLanding(icon), rules.onHomeReturned(nowMs = 5_000, homeShowing = true, motionAllowed = true))
    }

    @Test
    fun itLandsOnceOnlyAndOnlyAfterALaunch() {
        val rules = LaunchLandingRules()
        assertNull(rules.onHomeReturned(nowMs = 5_000, homeShowing = true, motionAllowed = true))

        rules.onLaunch(icon, nowMs = 1_000)
        assertEquals(LaunchLanding(icon), rules.onHomeReturned(nowMs = 5_000, homeShowing = true, motionAllowed = true))
        assertNull(rules.onHomeReturned(nowMs = 5_100, homeShowing = true, motionAllowed = true))
    }

    @Test
    fun aReturnLongAfterTheLaunchDoesNotLand() {
        val rules = LaunchLandingRules(windowMs = 60_000)
        rules.onLaunch(icon, nowMs = 1_000)

        assertNull(rules.onHomeReturned(nowMs = 61_001, homeShowing = true, motionAllowed = true))
        assertNull("the old launch is gone", rules.onHomeReturned(nowMs = 61_002, homeShowing = true, motionAllowed = true))
    }

    @Test
    fun aReturnAtTheEndOfTheWindowStillLands() {
        val rules = LaunchLandingRules(windowMs = 60_000)
        rules.onLaunch(icon, nowMs = 1_000)

        assertEquals(LaunchLanding(icon), rules.onHomeReturned(nowMs = 61_000, homeShowing = true, motionAllowed = true))
    }

    @Test
    fun withMotionOffThereIsNoLanding() {
        val rules = LaunchLandingRules()
        rules.onLaunch(icon, nowMs = 1_000)

        assertNull(rules.onHomeReturned(nowMs = 5_000, homeShowing = true, motionAllowed = false))
        assertNull("the launch is consumed", rules.onHomeReturned(nowMs = 5_100, homeShowing = true, motionAllowed = true))
    }

    @Test
    fun whileAnotherSurfaceShowsHomeDoesNotLand() {
        val rules = LaunchLandingRules()
        rules.onLaunch(icon, nowMs = 1_000)

        assertNull(rules.onHomeReturned(nowMs = 5_000, homeShowing = false, motionAllowed = true))
        assertNull("and it does not wait for a later return", rules.onHomeReturned(nowMs = 5_100, homeShowing = true, motionAllowed = true))
    }

    @Test
    fun aHomeButtonInsideTheLauncherIsNotAReturnFromTheApp() {
        val rules = LaunchLandingRules()
        rules.onLaunch(icon, nowMs = 1_000)
        rules.onHomeButton()

        assertNull(rules.onHomeReturned(nowMs = 5_000, homeShowing = true, motionAllowed = true))
    }

    @Test
    fun aNewerLaunchTakesThePlaceOfTheOlderOne() {
        val rules = LaunchLandingRules()
        rules.onLaunch(icon, nowMs = 1_000)
        rules.onLaunch(other, nowMs = 2_000)

        assertEquals(LaunchLanding(other), rules.onHomeReturned(nowMs = 5_000, homeShowing = true, motionAllowed = true))
    }

    @Test
    fun aFocusRegainWithoutAStopDoesNotConsumeTheLanding() {
        val rules = LaunchLandingRules()
        rules.onLaunch(icon, nowMs = 1_000)

        assertNull(rules.onFocusGained(nowMs = 5_000, homeShowing = true, motionAllowed = true))
        assertEquals(
            "the pending launch still lands on resume",
            LaunchLanding(icon),
            rules.onHomeReturned(nowMs = 5_100, homeShowing = true, motionAllowed = true),
        )
    }

    @Test
    fun aFocusRegainAfterTheLauncherStoppedLands() {
        val rules = LaunchLandingRules()
        rules.onLaunch(icon, nowMs = 1_000)
        rules.onStop()

        assertEquals(LaunchLanding(icon), rules.onFocusGained(nowMs = 5_000, homeShowing = true, motionAllowed = true))
    }

    @Test
    fun aStopBeforeTheLaunchIsNotAReturnFromIt() {
        val rules = LaunchLandingRules()
        rules.onStop()
        rules.onLaunch(icon, nowMs = 1_000)

        assertNull(rules.onFocusGained(nowMs = 5_000, homeShowing = true, motionAllowed = true))
    }
}
