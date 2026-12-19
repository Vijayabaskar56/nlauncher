package com.vijayabaskar.nlauncher.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PullDismissTest {
    private val extent = 1000f
    private val fling = 2000f

    @Test
    fun aPullPastTheThresholdCloses() {
        assertTrue(shouldDismissPull(offsetPx = 250f, extentPx = extent, velocityPxPerSecond = 0f, flingThresholdPxPerSecond = fling, fraction = 0.2f))
    }

    @Test
    fun aShortSlowPullSpringsBack() {
        assertFalse(shouldDismissPull(offsetPx = 150f, extentPx = extent, velocityPxPerSecond = 300f, flingThresholdPxPerSecond = fling, fraction = 0.2f))
    }

    @Test
    fun aDownwardFlickClosesFromAShortPull() {
        assertTrue(shouldDismissPull(offsetPx = 20f, extentPx = extent, velocityPxPerSecond = 2500f, flingThresholdPxPerSecond = fling))
    }

    @Test
    fun aFlickBackUpKeepsTheSurfaceOpenEvenPastTheThreshold() {
        assertFalse(shouldDismissPull(offsetPx = 600f, extentPx = extent, velocityPxPerSecond = -2500f, flingThresholdPxPerSecond = fling))
    }

    @Test
    fun withoutAPullNothingCloses() {
        assertFalse(
            "a list flung into its top must not close the sheet",
            shouldDismissPull(offsetPx = 0f, extentPx = extent, velocityPxPerSecond = 9000f, flingThresholdPxPerSecond = fling),
        )
    }

    @Test
    fun anUnmeasuredSurfaceClosesOnlyOnAFling() {
        assertFalse(shouldDismissPull(offsetPx = 400f, extentPx = 0f, velocityPxPerSecond = 0f, flingThresholdPxPerSecond = fling))
        assertTrue(shouldDismissPull(offsetPx = 400f, extentPx = 0f, velocityPxPerSecond = 2500f, flingThresholdPxPerSecond = fling))
    }

    @Test
    fun thePullNeverGoesAboveRestAndReportsWhatItUsed() {
        val state = V2PullDismissState()
        assertEquals(40f, state.pull(40f), 0.001f)
        assertEquals("an upward move gives back only what was pulled", -40f, state.pull(-100f), 0.001f)
        assertEquals(0f, state.offsetPx, 0.001f)
        state.extentPx = 200f
        state.pull(50f)
        assertEquals(0.25f, state.fraction, 0.001f)
    }

    @Test
    fun aPullStartedLowNeedsOnlyHalfTheRoomBelowIt() {
        // Search's field sits 50 px above the bottom of a 1000 px screen: 20% of the screen is out of reach.
        val distance = pullDistanceToDismiss(extentPx = extent, roomBelowPx = 120f, minPullPx = 32f, fraction = 0.2f)
        assertEquals(60f, distance, 0.001f)
        assertTrue(shouldDismissPull(offsetPx = 61f, extentPx = extent, velocityPxPerSecond = 0f, flingThresholdPxPerSecond = fling, distancePx = distance))
        assertFalse(shouldDismissPull(offsetPx = 59f, extentPx = extent, velocityPxPerSecond = 0f, flingThresholdPxPerSecond = fling, distancePx = distance))
    }

    @Test
    fun aPullStartedLowStillNeedsADeliberateDistance() {
        assertEquals(32f, pullDistanceToDismiss(extentPx = extent, roomBelowPx = 20f, minPullPx = 32f, fraction = 0.2f), 0.001f)
    }

    @Test
    fun aPullWithRoomUsesTheUsualShareOfTheSurface() {
        assertEquals(200f, pullDistanceToDismiss(extentPx = extent, roomBelowPx = 900f, minPullPx = 32f, fraction = 0.2f), 0.001f)
        assertEquals(200f, pullDistanceToDismiss(extentPx = extent, roomBelowPx = Float.POSITIVE_INFINITY, minPullPx = 32f, fraction = 0.2f), 0.001f)
    }
}
