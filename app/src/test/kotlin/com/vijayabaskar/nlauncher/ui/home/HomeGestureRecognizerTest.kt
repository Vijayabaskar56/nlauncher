package com.vijayabaskar.nlauncher.ui.home

import com.vijayabaskar.nlauncher.settings.HomeGesture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.tan

/**
 * Touch sequences shaped like real fingers, in dp on a 3x phone (1080 x 2400 px): slow drags,
 * slanted and curved starts, wobble, short flicks and fingers that stop before they lift. Samples
 * come every 8 ms, as a 120 Hz screen reports them.
 */
class HomeGestureRecognizerTest {
    private val vertical = setOf(HomeGesture.SwipeUp, HomeGesture.PullDown)
    private val onlyPage = PagerRoom.None
    private val middlePage = PagerRoom(back = true, forward = true)
    private val firstOfTwo = PagerRoom(back = false, forward = true)
    private val lastOfTwo = PagerRoom(back = true, forward = false)

    private fun recognizer(
        enabled: Set<HomeGesture>,
        room: PagerRoom = onlyPage,
        followsSwipeUp: Boolean = false,
    ) = HomeGestureRecognizer(
        enabled = enabled,
        followsSwipeUp = followsSwipeUp,
        pxPerDp = PX_PER_DP,
        touchSlopPx = SLOP_DP * PX_PER_DP,
        widthPx = WIDTH_DP * PX_PER_DP,
        heightPx = HEIGHT_DP * PX_PER_DP,
        pagerRoom = { room },
    )

    /** A finger's path in dp, one point per sample. */
    private data class Point(val x: Float, val y: Float)

    /**
     * A drag from [from] by ([dx], [dy]) dp over [durationMs], easing out as fingers do; [wobbleDp]
     * sways it sideways, [bowDp] bends it into an arc, and [holdMs] rests at the end before lifting.
     */
    private fun path(
        from: Point,
        dx: Float,
        dy: Float,
        durationMs: Long,
        wobbleDp: Float = 0f,
        bowDp: Float = 0f,
        holdMs: Long = 0,
    ): List<Point> {
        val steps = (durationMs / STEP_MS).toInt().coerceAtLeast(1)
        val moving = (1..steps).map { step ->
            val t = step.toFloat() / steps
            val eased = 1f - (1f - t) * (1f - t)
            val sway = wobbleDp * sin(t * 4f * PI.toFloat())
            val bow = bowDp * sin(t * PI.toFloat())
            Point(from.x + dx * eased + sway + bow, from.y + dy * eased)
        }
        val rest = List((holdMs / STEP_MS).toInt()) { moving.last() }
        return listOf(from) + moving + rest
    }

    /** Runs one finger along [points] and returns every step past the down. */
    private fun HomeGestureRecognizer.drag(points: List<Point>): List<GestureStep> {
        var time = 0L
        val first = points.first()
        val steps = mutableListOf(down(FINGER, first.x * PX_PER_DP, first.y * PX_PER_DP, time))
        points.drop(1).forEach { point ->
            time += STEP_MS
            steps += move(FINGER, point.x * PX_PER_DP, point.y * PX_PER_DP, time)
        }
        val last = points.last()
        steps += up(FINGER, last.x * PX_PER_DP, last.y * PX_PER_DP, time + STEP_MS)
        return steps
    }

    /** Two fingers moving together, each along its own path of the same length. */
    private fun HomeGestureRecognizer.twoFingerDrag(first: List<Point>, second: List<Point>): List<GestureStep> {
        var time = 0L
        val steps = mutableListOf(down(FINGER, first[0].x * PX_PER_DP, first[0].y * PX_PER_DP, time))
        time += STEP_MS
        steps += down(SECOND_FINGER, second[0].x * PX_PER_DP, second[0].y * PX_PER_DP, time)
        first.indices.drop(1).forEach { index ->
            time += STEP_MS
            steps += move(FINGER, first[index].x * PX_PER_DP, first[index].y * PX_PER_DP, time)
            steps += move(SECOND_FINGER, second[index].x * PX_PER_DP, second[index].y * PX_PER_DP, time)
        }
        steps += up(SECOND_FINGER, second.last().x * PX_PER_DP, second.last().y * PX_PER_DP, time + STEP_MS)
        steps += up(FINGER, first.last().x * PX_PER_DP, first.last().y * PX_PER_DP, time + STEP_MS)
        return steps
    }

    private fun List<GestureStep>.fired(): List<HomeGesture> = filterIsInstance<GestureStep.Fire>().map { it.gesture }

    private fun List<GestureStep>.letGo(): Boolean = GestureStep.LetGo in this

    private fun List<GestureStep>.endFollow(): GestureStep.EndFollow = last() as GestureStep.EndFollow

    /** dx for a drag of [dy] that leans [degrees] off vertical. */
    private fun slant(dy: Float, degrees: Float): Float = kotlin.math.abs(dy) * tan(degrees * PI.toFloat() / 180f)

    private val centre = Point(WIDTH_DP / 2f, HEIGHT_DP / 2f)

    @Test
    fun aSlowSwipeDownFires() {
        val steps = recognizer(vertical).drag(path(centre, dx = 0f, dy = 80f, durationMs = 900))
        assertEquals(listOf(HomeGesture.PullDown), steps.fired())
    }

    @Test
    fun aShortQuickFlickDownFiresOnRelease() {
        val steps = recognizer(vertical).drag(path(centre, dx = 0f, dy = 36f, durationMs = 64))
        assertEquals(listOf(HomeGesture.PullDown), steps.fired())
        assertTrue("it fired on the up, not on a move", steps.last() == GestureStep.Fire(HomeGesture.PullDown))
    }

    @Test
    fun aShortDragThatStopsBeforeLiftingFiresNothing() {
        val steps = recognizer(vertical).drag(path(centre, dx = 0f, dy = 36f, durationMs = 300, holdMs = 160))
        assertEquals(emptyList<HomeGesture>(), steps.fired())
    }

    @Test
    fun aSlantedSwipeUpOnTheOnlyPageFires() {
        val dy = -90f
        val steps = recognizer(vertical).drag(path(centre, dx = slant(dy, 60f), dy = dy, durationMs = 350))
        assertEquals(listOf(HomeGesture.SwipeUp), steps.fired())
    }

    @Test
    fun theSameSlantIsLeftToThePagerWhenItCanTurn() {
        val dy = -90f
        val steps = recognizer(vertical, room = middlePage).drag(path(centre, dx = slant(dy, 60f), dy = dy, durationMs = 350))
        assertTrue(steps.letGo())
        assertEquals(emptyList<HomeGesture>(), steps.fired())
    }

    @Test
    fun aThumbSwipeUpLeaningUnderFiftyDegreesBeatsThePager() {
        val dy = -100f
        val steps = recognizer(vertical, room = middlePage).drag(path(centre, dx = slant(dy, 46f), dy = dy, durationMs = 400))
        assertEquals(listOf(HomeGesture.SwipeUp), steps.fired())
    }

    @Test
    fun aPageSwipeIsNeverAVerticalGesture() {
        val steps = recognizer(vertical, room = middlePage).drag(path(centre, dx = -140f, dy = -slant(140f, 25f), durationMs = 220))
        assertTrue(steps.letGo())
        assertEquals(emptyList<HomeGesture>(), steps.fired())
    }

    @Test
    fun aWobblyCurvedSwipeUpFires() {
        val steps = recognizer(vertical, room = middlePage)
            .drag(path(centre, dx = 0f, dy = -120f, durationMs = 450, wobbleDp = 6f, bowDp = 18f))
        assertEquals(listOf(HomeGesture.SwipeUp), steps.fired())
    }

    @Test
    fun travelBackAgainstTheDirectionCounts() {
        val recognizer = recognizer(vertical)
        val down = path(centre, dx = 0f, dy = 40f, durationMs = 200)
        val back = path(down.last(), dx = 0f, dy = -100f, durationMs = 300).drop(1)
        assertEquals(listOf(HomeGesture.SwipeUp), recognizer.drag(down + back).fired())
    }

    @Test
    fun aDragFiresAtMostOnce() {
        val steps = recognizer(vertical).drag(path(centre, dx = 0f, dy = 300f, durationMs = 300))
        assertEquals(listOf(HomeGesture.PullDown), steps.fired())
    }

    @Test
    fun aGestureThatDoesNothingNeverFiresOrTakesTheTouch() {
        val upOnly = recognizer(setOf(HomeGesture.SwipeUp)).drag(path(centre, dx = 0f, dy = 100f, durationMs = 200))
        assertEquals(emptyList<HomeGesture>(), upOnly.fired())

        val none = recognizer(emptySet()).drag(path(centre, dx = 0f, dy = -100f, durationMs = 200))
        assertEquals(emptyList<HomeGesture>(), none.fired())
        assertTrue(none.letGo())
    }

    @Test
    fun aFollowedSwipeUpReportsTravelAndCommitsPastTheShareOfTheHeight() {
        val steps = recognizer(vertical, followsSwipeUp = true)
            .drag(path(centre, dx = 0f, dy = -160f, durationMs = 500, holdMs = 120))
        val follows = steps.filterIsInstance<GestureStep.Follow>()
        assertTrue(follows.isNotEmpty())
        assertEquals(160f * PX_PER_DP, follows.last().upwardPx, 1f)
        assertTrue(steps.endFollow().commit)
        assertEquals("the finger had stopped", 0f, steps.endFollow().upwardVelocityPx, 0.1f)
        assertEquals(emptyList<HomeGesture>(), steps.fired())
    }

    @Test
    fun aShortSlowFollowedSwipeUpCancels() {
        val steps = recognizer(vertical, followsSwipeUp = true)
            .drag(path(centre, dx = 0f, dy = -100f, durationMs = 600, holdMs = 120))
        assertFalse(steps.endFollow().commit)
    }

    @Test
    fun aShortRelaxedFlickUpCommitsTheFollow() {
        val steps = recognizer(vertical, followsSwipeUp = true).drag(path(centre, dx = 0f, dy = -70f, durationMs = 90))
        assertTrue(steps.endFollow().commit)
        val flick = SwipeUpRule.FlickVelocityDpPerSec * PX_PER_DP
        assertTrue("it hands on how fast it left", steps.endFollow().upwardVelocityPx > flick)
    }

    @Test
    fun aLongFollowedSwipeFlickedBackDownCancels() {
        val up = path(centre, dx = 0f, dy = -300f, durationMs = 400)
        val back = path(up.last(), dx = 0f, dy = 90f, durationMs = 100).drop(1)
        val end = recognizer(vertical, followsSwipeUp = true).drag(up + back).endFollow()
        assertFalse("well past the commit point, but on its way down", end.commit)
        assertTrue("the speed says which way it left, was ${end.upwardVelocityPx}", end.upwardVelocityPx < 0f)
    }

    @Test
    fun aSwipeRightOnTheFirstPageFiresWhenSet() {
        val enabled = vertical + HomeGesture.EdgeSwipeRight
        val steps = recognizer(enabled, room = firstOfTwo).drag(path(centre, dx = 90f, dy = 12f, durationMs = 250))
        assertEquals(listOf(HomeGesture.EdgeSwipeRight), steps.fired())
    }

    @Test
    fun aSwipeRightOnTheFirstPageIsLeftAloneWhenUnset() {
        val steps = recognizer(vertical, room = firstOfTwo).drag(path(centre, dx = 90f, dy = 12f, durationMs = 250))
        assertTrue(steps.letGo())
    }

    @Test
    fun aSwipeLeftOnTheFirstPageStillTurnsThePage() {
        val enabled = vertical + HomeGesture.EdgeSwipeLeft + HomeGesture.EdgeSwipeRight
        val steps = recognizer(enabled, room = firstOfTwo).drag(path(centre, dx = -90f, dy = 0f, durationMs = 250))
        assertTrue(steps.letGo())
        assertEquals(emptyList<HomeGesture>(), steps.fired())
    }

    @Test
    fun aSwipeLeftOnTheLastPageFires() {
        val steps = recognizer(setOf(HomeGesture.EdgeSwipeLeft), room = lastOfTwo)
            .drag(path(centre, dx = -90f, dy = 0f, durationMs = 250))
        assertEquals(listOf(HomeGesture.EdgeSwipeLeft), steps.fired())
    }

    @Test
    fun aShortSideFlickOnTheOnlyPageFiresOnRelease() {
        val steps = recognizer(setOf(HomeGesture.EdgeSwipeLeft)).drag(path(centre, dx = -40f, dy = 0f, durationMs = 70))
        assertEquals(listOf(HomeGesture.EdgeSwipeLeft), steps.fired())
    }

    @Test
    fun aSwipeFromTheLeftEdgeBeatsThePager() {
        val start = Point(10f, HEIGHT_DP / 2f)
        val steps = recognizer(vertical + HomeGesture.SwipeFromLeftEdge, room = middlePage)
            .drag(path(start, dx = 90f, dy = 20f, durationMs = 250))
        assertEquals(listOf(HomeGesture.SwipeFromLeftEdge), steps.fired())
    }

    @Test
    fun aSwipeFromTheRightEdgeFires() {
        val start = Point(WIDTH_DP - 8f, HEIGHT_DP / 3f)
        val steps = recognizer(setOf(HomeGesture.SwipeFromRightEdge), room = middlePage)
            .drag(path(start, dx = -90f, dy = 0f, durationMs = 250))
        assertEquals(listOf(HomeGesture.SwipeFromRightEdge), steps.fired())
    }

    @Test
    fun aSwipeStartingInsideThePageIsNotAnEdgeSwipe() {
        val start = Point(80f, HEIGHT_DP / 2f)
        val steps = recognizer(setOf(HomeGesture.SwipeFromLeftEdge), room = middlePage)
            .drag(path(start, dx = 120f, dy = 0f, durationMs = 250))
        assertTrue(steps.letGo())
    }

    @Test
    fun anUnsetEdgeLeavesTheSwipeToThePager() {
        val start = Point(10f, HEIGHT_DP / 2f)
        val steps = recognizer(vertical, room = middlePage).drag(path(start, dx = 120f, dy = 0f, durationMs = 250))
        assertTrue(steps.letGo())
    }

    @Test
    fun anEdgeStartGoingUpIsASwipeUp() {
        val start = Point(10f, HEIGHT_DP / 2f)
        val steps = recognizer(vertical + HomeGesture.SwipeFromLeftEdge).drag(path(start, dx = 8f, dy = -100f, durationMs = 300))
        assertEquals(listOf(HomeGesture.SwipeUp), steps.fired())
    }

    @Test
    fun twoFingersSwipingDownFireTheTwoFingerSwipeNotTheOneFingerOne() {
        val enabled = vertical + HomeGesture.TwoFingerSwipeDown
        val left = path(Point(170f, 300f), dx = 4f, dy = 90f, durationMs = 300, wobbleDp = 3f)
        val right = path(Point(230f, 304f), dx = -3f, dy = 86f, durationMs = 300)
        val steps = recognizer(enabled).twoFingerDrag(left, right)
        assertEquals(listOf(HomeGesture.TwoFingerSwipeDown), steps.fired())
    }

    @Test
    fun twoFingersSwipingUpFire() {
        val left = path(Point(170f, 500f), dx = 0f, dy = -90f, durationMs = 300)
        val right = path(Point(240f, 500f), dx = 0f, dy = -90f, durationMs = 300)
        val steps = recognizer(setOf(HomeGesture.TwoFingerSwipeUp)).twoFingerDrag(left, right)
        assertEquals(listOf(HomeGesture.TwoFingerSwipeUp), steps.fired())
    }

    @Test
    fun aPinchInFires() {
        val enabled = vertical + HomeGesture.PinchIn + HomeGesture.TwoFingerSwipeDown
        val left = path(Point(110f, 420f), dx = 60f, dy = 30f, durationMs = 300)
        val right = path(Point(310f, 460f), dx = -60f, dy = 10f, durationMs = 300)
        val steps = recognizer(enabled).twoFingerDrag(left, right)
        assertEquals(listOf(HomeGesture.PinchIn), steps.fired())
    }

    @Test
    fun aSecondFingerEndsAFollowedSwipeUpAsACancel() {
        val recognizer = recognizer(vertical + HomeGesture.PinchIn, followsSwipeUp = true)
        recognizer.down(FINGER, 200f * PX_PER_DP, 500f * PX_PER_DP, 0)
        val follow = recognizer.move(FINGER, 200f * PX_PER_DP, 470f * PX_PER_DP, 16)
        assertTrue(follow is GestureStep.Follow)
        assertTrue(recognizer.isFollowing)
        val second = recognizer.down(SECOND_FINGER, 300f * PX_PER_DP, 500f * PX_PER_DP, 24)
        assertEquals(GestureStep.EndFollow(commit = false, upwardVelocityPx = 0f), second)
        assertFalse(recognizer.isFollowing)
    }

    @Test
    fun withNoTwoFingerGestureSetASecondFingerIsIgnored() {
        val recognizer = recognizer(vertical)
        recognizer.down(FINGER, 200f * PX_PER_DP, 400f * PX_PER_DP, 0)
        recognizer.down(SECOND_FINGER, 260f * PX_PER_DP, 400f * PX_PER_DP, 8)
        var fired: GestureStep? = null
        for (step in 1..20) {
            val y = (400f + step * 5f) * PX_PER_DP
            recognizer.move(SECOND_FINGER, 260f * PX_PER_DP, y, step * 16L)
            val result = recognizer.move(FINGER, 200f * PX_PER_DP, y, step * 16L)
            if (result is GestureStep.Fire) fired = result
        }
        assertEquals(GestureStep.Fire(HomeGesture.PullDown), fired)
    }

    @Test
    fun aTapLetsGo() {
        val recognizer = recognizer(vertical)
        recognizer.down(FINGER, 100f, 100f, 0)
        assertEquals(GestureStep.Watch, recognizer.move(FINGER, 103f, 102f, 8))
        assertEquals(GestureStep.LetGo, recognizer.up(FINGER, 103f, 102f, 60))
    }

    @Test
    fun edgeBandsSitOnTheSetEdgesCentredAndCapped() {
        val bands = edgeSwipeBands(
            enabled = setOf(HomeGesture.SwipeFromLeftEdge, HomeGesture.SwipeFromRightEdge),
            widthPx = 1080f,
            heightPx = 2400f,
            pxPerDp = 3f,
        )
        assertEquals(listOf(PxRect(0f, 900f, 96f, 1500f), PxRect(984f, 900f, 1080f, 1500f)), bands)
        assertEquals(emptyList<PxRect>(), edgeSwipeBands(setOf(HomeGesture.SwipeUp), 1080f, 2400f, 3f))
        val short = edgeSwipeBands(setOf(HomeGesture.SwipeFromLeftEdge), 1080f, 400f, 3f)
        assertEquals(listOf(PxRect(0f, 0f, 96f, 400f)), short)
    }

    @Test
    fun theTuningKeepsAPinchFromReadingAsATwoFingerSwipe() {
        assertTrue(1f - HomeGestureTuning.PinchCloseRatio >= HomeGestureTuning.TwoFingerSpreadTolerance)
    }

    private companion object {
        const val PX_PER_DP = 3f
        const val SLOP_DP = 8f
        const val WIDTH_DP = 360f
        const val HEIGHT_DP = 800f
        const val STEP_MS = 8L
        const val FINGER = 0L
        const val SECOND_FINGER = 1L
    }
}
