package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.settings.GestureAction
import com.vijayabaskar.nlauncher.settings.HomeGesture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class HomeGesturesSwipeUpTest {
    @get:Rule
    val rule = createComposeRule()

    private var gestures = 0
    private var follows = mutableListOf<Float>()
    private var releases = mutableListOf<Boolean>()
    private var releaseSpeed = 0f
    private val haptics = mutableListOf<HapticFeedbackType>()

    private fun show() {
        val feedback = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                haptics += hapticFeedbackType
            }
        }
        rule.setContent {
            CompositionLocalProvider(LocalHapticFeedback provides feedback) {
                Box(
                    Modifier
                        .size(412.dp, 800.dp)
                        .testTag("page")
                        .homePageGestures(
                            gestures = mapOf(HomeGesture.SwipeUp to GestureAction.OpenSearch),
                            pxPerDp = 1f,
                            accessibilityActions = emptyList(),
                            onGesture = { _, _ -> gestures++ },
                            onSwipeUpFollow = { progress -> follows += progress },
                            onSwipeUpRelease = { commit, speed ->
                                releases += commit
                                releaseSpeed = speed
                            },
                        ),
                )
            }
        }
    }

    @Test
    fun goingPastTheHeightThatOpensSearchAnswersOnceEachTime() {
        show()
        val page = rule.onNodeWithTag("page")
        page.performTouchInput {
            down(Offset(width / 2f, 700f))
            repeat(6) { moveBy(Offset(0f, -15f), delayMillis = 50) }
        }
        rule.waitForIdle()
        assertEquals("not far enough yet", emptyList<HapticFeedbackType>(), haptics)
        page.performTouchInput { repeat(6) { moveBy(Offset(0f, -20f), delayMillis = 50) } }
        rule.waitForIdle()
        assertEquals(listOf(HapticFeedbackType.GestureThresholdActivate), haptics)
        page.performTouchInput { repeat(6) { moveBy(Offset(0f, 20f), delayMillis = 50) } }
        page.performTouchInput { repeat(6) { moveBy(Offset(0f, -20f), delayMillis = 50) } }
        rule.waitForIdle()
        assertEquals("back under it, then past it again", 2, haptics.size)
        page.performTouchInput { up() }
        rule.waitForIdle()
        assertEquals(listOf(true), releases)
        assertEquals("letting go adds nothing", 2, haptics.size)
    }

    @Test
    fun aLongSwipeUpFollowsTheFingerAndCommits() {
        show()
        rule.onNodeWithTag("page").performTouchInput {
            swipeUp(startY = height * 0.85f, endY = height * 0.25f, durationMillis = 300)
        }
        rule.waitForIdle()
        assertTrue("follow progress was reported, got $follows", follows.isNotEmpty())
        assertTrue("progress follows the finger, got ${follows.max()}", follows.max() > 0.5f)
        assertTrue("progress is monotonic near the end", follows.last() >= follows.first())
        assertEquals("only one release", 1, releases.size)
        assertTrue("a long swipe commits", releases.single())
        // 480 px in 300 ms, on a window 915 px tall.
        assertEquals("the speed is in the units of the progress it carries on", 1600f / 915f, releaseSpeed, 0.1f)
        assertEquals("Swipe up is driven by follow, not fired at the threshold", 0, gestures)
    }

    @Test
    fun aShortSlowSwipeUpFollowsThenCancels() {
        show()
        rule.onNodeWithTag("page").performTouchInput {
            swipe(
                start = Offset(width / 2f, height / 2f),
                end = Offset(width / 2f, height / 2f - 60f),
                durationMillis = 600,
            )
        }
        rule.waitForIdle()
        assertTrue("follow progress was reported, got $follows", follows.isNotEmpty())
        assertTrue("progress stayed small, got ${follows.max()}", follows.max() < 0.2f)
        assertEquals(1, releases.size)
        assertFalse("a short slow swipe cancels", releases.single())
        assertEquals(0, gestures)
    }
}
