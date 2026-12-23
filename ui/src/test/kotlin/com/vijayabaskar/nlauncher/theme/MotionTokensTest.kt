package com.vijayabaskar.nlauncher.theme

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionTokensTest {
    @Test
    fun leavingIsFasterThanArrivingAndNothingBounces() {
        assertTrue(V2Motion.fastMs < V2Motion.enterMs)
        assertTrue(V2Motion.enterMs <= 150)
        assertEquals(V2Motion.fastMs, V2Motion.fast<Float>().durationMillis)
        assertEquals(V2Motion.enterMs, V2Motion.enter<Float>().durationMillis)
        assertEquals("nothing waits before it starts", 0, V2Motion.fast<Float>().delay + V2Motion.enter<Float>().delay)
        assertEquals(1f, V2Motion.settle().dampingRatio, 0f)
        assertEquals(1f, V2Motion.settleOffset.dampingRatio, 0f)
        assertEquals(1f, V2Motion.settleSize.dampingRatio, 0f)
    }

    @Test
    fun aPressTakesFourDpOffTheLongestSideWithinBounds() {
        assertEquals("a 48 dp button would lose more than 5%", 0.95f, V2Motion.pressScaleFor(48.dp), 0.0001f)
        assertEquals(0.96f, V2Motion.pressScaleFor(100.dp), 0.0001f)
        assertEquals("a full-width card would barely move", 0.98f, V2Motion.pressScaleFor(388.dp), 0.0001f)
        assertEquals("an unmeasured control stays within bounds", 0.95f, V2Motion.pressScaleFor(0.dp), 0.0001f)
    }

    @Test
    fun aWideItemLiftsLessThanASmallOne() {
        assertEquals(V2Motion.dragLiftScale, V2Motion.dragLiftScaleFor(60.dp), 0f)
        assertEquals(1.02f, V2Motion.dragLiftScaleFor(400.dp), 0.0001f)
    }
}
