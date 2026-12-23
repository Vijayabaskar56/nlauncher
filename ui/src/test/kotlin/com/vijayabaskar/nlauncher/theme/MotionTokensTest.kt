package com.vijayabaskar.nlauncher.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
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
        assertEquals(V2Motion.EaseOut, V2Motion.enter<Float>().easing)
        assertEquals(1f, V2Motion.settle().dampingRatio, 0f)
        assertEquals(1f, V2Motion.settleOffset.dampingRatio, 0f)
        assertEquals(1f, V2Motion.settleSize.dampingRatio, 0f)
    }

    @Test
    fun theThreeCurvesAreTheStrongCustomCurvesFromTheGuidance() {
        assertEquals(CubicBezierEasing(0.23f, 1f, 0.32f, 1f), V2Motion.EaseOut)
        assertEquals(CubicBezierEasing(0.77f, 0f, 0.175f, 1f), V2Motion.EaseInOut)
        assertEquals(CubicBezierEasing(0.32f, 0.72f, 0f, 1f), V2Motion.SheetCurve)
    }

    @Test
    fun easesMatchTheirUse() {
        assertEquals(V2Motion.EaseOut, V2Motion.pressEasing)
        assertEquals(V2Motion.EaseOut, V2Motion.smallStateEasing)
        assertEquals(V2Motion.EaseOut, V2Motion.surfaceEasing)
        assertEquals(V2Motion.SheetCurve, V2Motion.sheetEasing)
        assertEquals(V2Motion.EaseOut, V2Motion.menuEasing)
        assertEquals(V2Motion.EaseOut, V2Motion.folderEasing)
        assertEquals(V2Motion.EaseInOut, V2Motion.pageChangeEasing)
        assertEquals(V2Motion.EaseOut, V2Motion.dragLiftEasing)
        assertEquals(V2Motion.EaseOut, V2Motion.dragSettleEasing)
        assertEquals(V2Motion.EaseOut, V2Motion.listEnterEasing)
    }

    @Test
    fun pressFeedbackStaysInThe100To160msTierWithASubtleScale() {
        assertTrue(V2Motion.pressDurationMs in 100..160)
        assertTrue(V2Motion.pressAlpha in 0f..1f)
    }

    @Test
    fun aPressTakesFourDpOffTheLongestSideWithinBounds() {
        assertEquals("a 48 dp button would lose more than 5%", 0.95f, V2Motion.pressScaleFor(48.dp), 0.0001f)
        assertEquals(0.96f, V2Motion.pressScaleFor(100.dp), 0.0001f)
        assertEquals("a full-width card would barely move", 0.98f, V2Motion.pressScaleFor(388.dp), 0.0001f)
        assertEquals("an unmeasured control stays within bounds", 0.95f, V2Motion.pressScaleFor(0.dp), 0.0001f)
    }

    @Test
    fun smallStateChangesAreFastAndUnder200ms() {
        assertTrue(V2Motion.smallStateDurationMs in 100..200)
        assertTrue(V2Motion.indicatorMs in 100..200)
    }

    @Test
    fun surfacesStayUnder300msAndExitsAreFasterThanEnters() {
        assertTrue(V2Motion.surfaceEnterMs in 150..300)
        assertTrue(V2Motion.surfaceExitMs in 100..V2Motion.surfaceEnterMs)
        assertTrue(V2Motion.surfaceExitMs < V2Motion.surfaceEnterMs)

        assertTrue(V2Motion.scrimEnterMs in 100..300)
        assertTrue(V2Motion.scrimExitMs < V2Motion.scrimEnterMs)
    }

    @Test
    fun sheetsUseTheModalExceptionRangeWithAFasterExit() {
        assertTrue(V2Motion.sheetEnterMs in 200..500)
        assertTrue(V2Motion.sheetExitMs in 150..V2Motion.sheetEnterMs)
        assertTrue(V2Motion.sheetExitMs < V2Motion.sheetEnterMs)
    }

    @Test
    fun menusEnterInTheDropdownRangeAndExitFaster() {
        assertTrue(V2Motion.menuEnterMs in 150..250)
        assertTrue(V2Motion.menuExitMs in 100..V2Motion.menuEnterMs)
        assertTrue(V2Motion.menuExitMs < V2Motion.menuEnterMs)
        assertEquals(0.95f, V2Motion.menuInitialScale, 0.0001f)
        assertTrue("never scale(0)", V2Motion.menuInitialScale > 0.9f)
        assertEquals(0f, V2Motion.menuInitialAlpha, 0.0001f)
    }

    @Test
    fun folderOpenAndCloseExitFaster() {
        assertTrue(V2Motion.folderOpenMs in 150..300)
        assertTrue(V2Motion.folderCloseMs in 100..V2Motion.folderOpenMs)
        assertTrue(V2Motion.folderCloseMs < V2Motion.folderOpenMs)
    }

    @Test
    fun pageChangeUsesEaseInOutUnder300ms() {
        assertTrue(V2Motion.pageChangeMs in 150..300)
        assertEquals(V2Motion.EaseInOut, V2Motion.pageChangeEasing)
    }

    @Test
    fun dragLiftAndSettleHaveTheirFeedbackValues() {
        assertTrue(V2Motion.dragLiftMs in 100..160)
        assertTrue(V2Motion.dragSettleMs in 100..250)
        assertTrue(V2Motion.dragLiftScale > 1f && V2Motion.dragLiftScale < 1.15f)
        assertEquals(12.dp, V2Motion.dragLiftElevation)
    }

    @Test
    fun aWideItemLiftsLessThanASmallOne() {
        assertEquals(V2Motion.dragLiftScale, V2Motion.dragLiftScaleFor(60.dp), 0f)
        assertEquals(1.02f, V2Motion.dragLiftScaleFor(400.dp), 0.0001f)
    }

    @Test
    fun gestureSpringsAreTunedForTheirRole() {
        assertEquals(0.8f, V2Motion.flingSpring.dampingRatio, 0.0001f)
        assertEquals(Spring.StiffnessMedium, V2Motion.flingSpring.stiffness, 0.001f)

        assertEquals(1f, V2Motion.dragSettleSpring.dampingRatio, 0.0001f)
        assertEquals(Spring.StiffnessMedium, V2Motion.dragSettleSpring.stiffness, 0.001f)

        assertEquals(1f, V2Motion.rubberBandSpring.dampingRatio, 0.0001f)
        assertEquals(Spring.StiffnessLow, V2Motion.rubberBandSpring.stiffness, 0.001f)

        assertEquals(0.9f, V2Motion.pressReleaseSpring.dampingRatio, 0.0001f)
        assertEquals(Spring.StiffnessMedium, V2Motion.pressReleaseSpring.stiffness, 0.001f)
    }

    @Test
    fun placementSpringsUseTheSameNonBouncySpecForRowsAndListItems() {
        assertEquals(0.9f, V2Motion.placementSpring.dampingRatio, 0.0001f)
        assertEquals(Spring.StiffnessMediumLow, V2Motion.placementSpring.stiffness, 0.001f)
        assertEquals(V2Motion.placementSpring.dampingRatio, V2Motion.itemPlacementSpring.dampingRatio, 0.0001f)
        assertEquals(V2Motion.placementSpring.stiffness, V2Motion.itemPlacementSpring.stiffness, 0.001f)
    }

    @Test
    fun listStaggerIsInTheChoreographRangeAndCappedUnder300ms() {
        assertTrue(V2Motion.listStaggerMs in 30..80)
        assertTrue(V2Motion.listStaggerCap * V2Motion.listStaggerMs + V2Motion.listEnterMs <= 300)
        assertEquals(0, V2Motion.listStaggerDelayMs(-3))
        assertEquals(0, V2Motion.listStaggerDelayMs(0))
        assertEquals(40, V2Motion.listStaggerDelayMs(1))
        assertEquals(120, V2Motion.listStaggerDelayMs(3))
        assertEquals(120, V2Motion.listStaggerDelayMs(4))
        assertEquals(120, V2Motion.listStaggerDelayMs(99))
        assertEquals(V2Motion.listEnterOffset, 8.dp)
    }

    @Test
    fun swapsAddsAndRemovesLeaveFasterThanTheyArrive() {
        assertTrue(V2Motion.glyphSwapOutMs < V2Motion.glyphSwapInMs)
        assertTrue(V2Motion.contentFadeOutMs < V2Motion.contentFadeInMs)
        assertTrue(V2Motion.removeMs < V2Motion.addMs)
    }

    @Test
    fun theSignatureMomentsLastWhatTheDesignSays() {
        val clockRows = 7
        val checkDots = 7
        assertEquals(238, (clockRows - 1) * V2Motion.clockRowDelayMs + V2Motion.clockDotInMs)
        assertEquals(200, (V2Motion.dropCellRings - 1) * V2Motion.dropCellRingDelayMs + V2Motion.dropCellRingMs)
        assertEquals(
            252,
            V2Motion.dotCheckDelayMs + (checkDots - 1) * V2Motion.dotCheckDotDelayMs + V2Motion.dotCheckDotMs,
        )
    }

    @Test
    fun legacyLauncherMotionStillMatchesTheV2Tokens() {
        assertEquals(V2Motion.surfaceEnterMs, LauncherMotion.searchEnterMs)
        assertEquals(V2Motion.surfaceExitMs, LauncherMotion.searchExitMs)
        assertEquals(V2Motion.folderOpenMs, LauncherMotion.folderOpenMs)
        assertEquals(V2Motion.folderCloseMs, LauncherMotion.folderCloseMs)
        assertEquals(V2Motion.scrimEnterMs, LauncherMotion.scrimInMs)
        assertEquals(V2Motion.scrimExitMs, LauncherMotion.scrimOutMs)
        assertEquals(V2Motion.indicatorMs, LauncherMotion.indicatorMs)
        assertEquals(V2Motion.pageFlipDwellMs, LauncherMotion.pageFlipDwellMs)
    }
}
