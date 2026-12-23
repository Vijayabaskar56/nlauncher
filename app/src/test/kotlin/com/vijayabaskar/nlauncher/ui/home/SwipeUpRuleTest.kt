package com.vijayabaskar.nlauncher.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SwipeUpRuleTest {
    @Test
    fun progressTracksDistanceOverHeight() {
        assertEquals(0f, SwipeUpRule.progress(0f, 800f), 0.0001f)
        assertEquals(0.25f, SwipeUpRule.progress(200f, 800f), 0.0001f)
        assertEquals(1f, SwipeUpRule.progress(800f, 800f), 0.0001f)
    }

    @Test
    fun progressRubberBandsPastTheEnd() {
        val past = SwipeUpRule.progress(1600f, 800f)
        assertTrue("past the end keeps following, was $past", past > 1f)
        assertTrue("rubber band damps the excess, was $past", past < 1.5f)
        assertTrue(SwipeUpRule.progress(2400f, 800f) > past)
        assertTrue(SwipeUpRule.progress(1_000_000f, 800f) <= 1f + SwipeUpRule.MaxOverdrag)
    }

    @Test
    fun progressIsZeroForBadInputs() {
        assertEquals(0f, SwipeUpRule.progress(100f, 0f), 0.0001f)
        assertEquals(0f, SwipeUpRule.progress(-50f, 800f), 0.0001f)
    }

    @Test
    fun commitsPastAboutASixthOfTheHeight() {
        val height = 900f
        assertFalse(SwipeUpRule.shouldCommit(134f, height, 0f, 1000f))
        assertTrue(SwipeUpRule.shouldCommit(135f, height, 0f, 1000f))
        assertTrue(SwipeUpRule.shouldCommit(200f, height, 0f, 1000f))
    }

    @Test
    fun theCommitPointIsWhereDistanceAloneCommits() {
        assertFalse(SwipeUpRule.isPastCommitPoint(134f, 900f))
        assertTrue(SwipeUpRule.isPastCommitPoint(135f, 900f))
        assertFalse("no height yet", SwipeUpRule.isPastCommitPoint(100f, 0f))
    }

    @Test
    fun commitsOnAHighUpwardVelocityBelowTheDistanceThreshold() {
        assertTrue(SwipeUpRule.shouldCommit(100f, 900f, 1200f, 1000f))
        assertFalse(SwipeUpRule.shouldCommit(100f, 900f, 900f, 1000f))
    }

    @Test
    fun aFlickBackDownCancelsHoweverFarTheDragWent() {
        assertFalse(SwipeUpRule.shouldCommit(600f, 900f, -1001f, 1000f))
        assertTrue("a slow drift down is no flick", SwipeUpRule.shouldCommit(600f, 900f, -1000f, 1000f))
    }
}
