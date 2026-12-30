package com.vijayabaskar.nlauncher.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class V2BackRulesTest {
    private fun card(progress: Float, away: Float = 0f, edge: V2BackEdge = V2BackEdge.Left, dragPx: Float = 0f) =
        v2BackCardPose(progress, away, edge, dragPx, widthPx = 400f, heightPx = 900f)

    @Test
    fun aPageIsInItsPlaceBeforeTheSwipeMoves() {
        assertEquals(V2BackCardPose(scale = 1f, offsetXPx = 0f, offsetYPx = 0f, cornerShare = 0f), card(progress = 0f, dragPx = 200f))
    }

    @Test
    fun aWholeSwipeLeavesThePageATenthSmallerAndFullyRound() {
        val pose = card(progress = 1f)
        assertEquals(0.9f, pose.scale, 0.0001f)
        assertEquals(1f, pose.cornerShare, 0f)
        assertEquals(48f, pose.offsetXPx, 0.01f)
    }

    @Test
    fun thePageMovesAwayFromTheEdgeTheFingerCameFrom() {
        assertTrue(card(progress = 0.5f, edge = V2BackEdge.Left).offsetXPx > 0f)
        assertEquals(-card(0.5f, edge = V2BackEdge.Left).offsetXPx, card(0.5f, edge = V2BackEdge.Right).offsetXPx, 0.0001f)
    }

    @Test
    fun mostOfTheChangeComesEarlyInTheSwipe() {
        assertEquals(0.75f, v2BackEase(0.5f), 0.0001f)
        assertTrue(v2BackEase(0.2f) - v2BackEase(0f) > v2BackEase(1f) - v2BackEase(0.8f))
    }

    @Test
    fun progressOutsideTheSwipeIsHeldAtItsEnds() {
        assertEquals(card(progress = 0f), card(progress = -0.3f))
        assertEquals(card(progress = 1f), card(progress = 1.4f))
    }

    @Test
    fun thePageFollowsTheFingerUpAndDownButOnlySoFar() {
        val down = card(progress = 1f, dragPx = 200f).offsetYPx
        assertTrue(down > 0f)
        assertEquals(-down, card(progress = 1f, dragPx = -200f).offsetYPx, 0.0001f)
        assertTrue("further, but less for each pixel", card(1f, dragPx = 400f).offsetYPx in down..down * 2f)
        assertTrue(card(progress = 1f, dragPx = 90_000f).offsetYPx <= 900f * 0.08f)
        assertEquals("before it is measured", 0f, v2BackVerticalOffset(dragPx = 100f, heightPx = 0f), 0f)
    }

    @Test
    fun lettingGoCarriesOnFromTheFingerUntilThePageIsOffTheScreen() {
        val held = card(progress = 0.5f, dragPx = 100f)
        assertEquals(held, card(progress = 0.5f, away = 0f, dragPx = 100f))
        val gone = card(progress = 0.5f, away = 1f, dragPx = 100f)
        assertEquals("the size it was let go at", held.scale, gone.scale, 0f)
        assertEquals(held.offsetYPx, gone.offsetYPx, 0f)
        val leftEdge = gone.offsetXPx + 400f * (1f - gone.scale) / 2f
        assertTrue("its left edge at $leftEdge is past the screen", leftEdge >= 400f)
    }

    @Test
    fun thePageBehindComesForwardWithTheFingerAndClearsWhenItIsLetGo() {
        val covered = v2BackBeneathPose(progress = 0f, away = 0f)
        assertEquals(V2BackBeneathPose(scale = 0.95f, dimShare = 1f, blurShare = 1f), covered)
        val held = v2BackBeneathPose(progress = 1f, away = 0f)
        assertTrue(held.scale > covered.scale && held.scale < 1f)
        assertTrue(held.dimShare in 0.01f..0.99f)
        assertEquals("the blur keeps one radius under the finger", 1f, held.blurShare, 0f)
        assertEquals(V2BackBeneathPose(scale = 1f, dimShare = 0f, blurShare = 0f), v2BackBeneathPose(progress = 0.3f, away = 1f))
    }

    @Test
    fun aPageCaughtOnItsWayBackGoesOnFromThere() {
        assertEquals(0.4f, v2BackCaughtProgress(caughtAt = 0.4f, progress = 0f), 0f)
        assertEquals(0.7f, v2BackCaughtProgress(caughtAt = 0.4f, progress = 0.5f), 0.0001f)
        assertEquals(1f, v2BackCaughtProgress(caughtAt = 0.4f, progress = 1f), 0f)
    }
}
