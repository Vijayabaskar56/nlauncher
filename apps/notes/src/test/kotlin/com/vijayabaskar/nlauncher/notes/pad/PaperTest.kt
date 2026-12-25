package com.vijayabaskar.nlauncher.notes.pad

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PaperTest {
    private val paper = Paper(388f, 748f)

    private fun assertNear(expected: Spot, actual: Spot, within: Float = 0.5f) =
        assertTrue("$expected but was $actual", (expected - actual).length <= within)

    private fun area(shape: List<Spot>): Float =
        abs(shape.indices.map { i -> shape[i] to shape[(i + 1) % shape.size] }.sumOf { (a, b) -> (a.x * b.y - b.x * a.y).toDouble() }.toFloat()) / 2

    @Test
    fun theTopEdgeNeverFoldsWhereverTheCornerIsDragged() {
        val random = Random(1)
        for (sheet in listOf(paper, Paper(700f, 250f), Paper(388f, 400f))) repeat(2_000) {
            val spot = Spot(random.nextFloat() * 3_000 - 1_500, random.nextFloat() * 4_000 - 2_000)
            val fold = sheet.fold(spot) ?: return@repeat
            for (top in listOf(Spot(0f, 0f), Spot(sheet.width, 0f))) {
                assertTrue("$sheet $spot $top", fold.flat.any { at -> (at - top).length < sheet.height * 0.01f })
            }
            assertEquals(sheet.width * sheet.height, area(fold.flat) + area(fold.back), sheet.width * sheet.height * 0.001f)
        }
    }

    @Test
    fun aPlaceThePageReachesIsKeptAsItIs() {
        for (spot in listOf(Spot(250f, 600f), Spot(230f, 120f), paper.corner, paper.folded, paper.over)) assertNear(spot, paper.hold(spot))
        val far = paper.hold(Spot(-900f, 700f))
        assertTrue(hypot(far.x - 388f, far.y) <= 748.5f)
    }

    @Test
    fun theFoldedCornerLiesWhereItWasPut() {
        val spot = Spot(250f, 600f)

        val fold = paper.fold(spot)!!

        assertTrue(fold.back.any { at -> (at - spot).length < 0.5f })
        assertNear(Spot(319f, 674f), fold.crease)
        assertNull(paper.fold(paper.corner))
        // Turned right over, nothing of it is left on the pad.
        assertTrue(area(paper.fold(paper.over)!!.flat) < 2f)
    }

    @Test
    fun theCornerComesUnderTheFingerWithoutAJump() {
        val down = Spot(370f, 735f)
        val from = paper.folded

        assertNear(from, paper.draggedByCorner(from, down, Spot(0f, 0f)))
        assertNear(from + Spot(-1f, -1f), paper.draggedByCorner(from, down, Spot(-1f, -1f)), within = 2f)
        assertNear(down + Spot(-120f, -200f), paper.draggedByCorner(from, down, Spot(-120f, -200f)))
    }

    @Test
    fun aSidewaysDragLeadsTheCornerOver() {
        assertNear(paper.along(0.04f), paper.draggedSideways(Turn.Next, 30f))
        assertNear(paper.along(0.5f), paper.draggedSideways(Turn.Next, -213.4f))
        assertNear(paper.over, paper.draggedSideways(Turn.Next, -900f))
        assertNear(paper.over, paper.draggedSideways(Turn.Previous, -50f))
        assertNear(paper.along(0.5f), paper.draggedSideways(Turn.Previous, 213.4f))
        assertNear(paper.corner, paper.draggedSideways(Turn.Previous, 900f))
        // The last page lifts a little and no more.
        assertNear(paper.along(0.05f), paper.draggedSideways(Turn.Last, -900f))
        assertNear(paper.corner, paper.draggedSideways(Turn.Last, 100f))
    }

    @Test
    fun aTurnThatRunsByItselfStartsAndEndsInPlace() {
        assertNear(paper.folded, paper.between(paper.folded, paper.over, 0f))
        assertNear(paper.over, paper.between(paper.folded, paper.over, 1f))
        assertTrue(paper.between(paper.folded, paper.over, 0.5f).x < 230)
        assertEquals(371f, paper.between(paper.folded, paper.corner, 0.5f).x, 0.5f)
    }

    @Test
    fun aPageTurnsPastTheDistanceOrOnAFlingAndFallsBackOtherwise() {
        val still = Spot(0f, 0f)
        fun next(dx: Float, speed: Float = 0f) = turnsWhenLetGo(Turn.Next, false, Spot(dx, 5f), Spot(speed, 0f))
        assertTrue(next(-111f))
        assertFalse(next(-109f))
        assertTrue(next(-40f, speed = -700f))
        assertFalse(next(-20f, speed = -700f))
        assertFalse("the finger is on its way back", next(-200f, speed = 700f))
        assertFalse("the finger came back", next(30f, speed = 700f))
        assertTrue(turnsWhenLetGo(Turn.Previous, false, Spot(120f, 0f), still))
        assertFalse(turnsWhenLetGo(Turn.Previous, false, Spot(-120f, 0f), still))
        assertFalse(turnsWhenLetGo(Turn.Last, false, Spot(-300f, 0f), Spot(-3_000f, 0f)))
        assertTrue(turnsWhenLetGo(Turn.Next, true, Spot(-60f, -120f), still))
        assertTrue(turnsWhenLetGo(Turn.Next, true, Spot(10f, -120f), still))
        assertFalse(turnsWhenLetGo(Turn.Next, true, Spot(-150f, 30f), still))
        assertFalse(turnsWhenLetGo(Turn.Next, true, still, still))
    }

    @Test
    fun aCaughtPageGoesOnFromWhereItIs() {
        val still = Spot(0f, 0f)
        assertTrue(paper.turnsWhenCaught(paper.along(0.4f), still))
        assertFalse(paper.turnsWhenCaught(paper.along(0.2f), still))
        assertFalse(paper.turnsWhenCaught(paper.along(0.4f), Spot(0f, 900f)))
        assertTrue(paper.turnsWhenCaught(paper.along(0.2f), Spot(0f, -900f)))
        assertTrue(paper.turnsWhenCaught(paper.along(0.2f), Spot(-900f, 700f)))
        assertFalse(paper.turnsWhenCaught(paper.along(0.4f), Spot(900f, -700f)))
    }

    @Test
    fun goingTheSameWayAgainMeansTheNextPage() {
        assertTrue(startsAnother(Turn.Next, Touch.Page, Spot(-9f, 3f)))
        assertTrue(startsAnother(Turn.Previous, Touch.Page, Spot(9f, 3f)))
        assertFalse("back again", startsAnother(Turn.Next, Touch.Page, Spot(9f, 3f)))
        assertFalse("holding on to it", startsAnother(Turn.Next, Touch.Page, Spot(-3f, 9f)))
        assertTrue(startsAnother(Turn.Next, Touch.Corner, Spot(1f, -9f)))
        assertFalse(startsAnother(Turn.Next, Touch.Corner, Spot(1f, 9f)))
        assertFalse(startsAnother(Turn.Previous, Touch.Corner, Spot(-9f, -9f)))
        assertFalse(startsAnother(Turn.Last, Touch.Page, Spot(-9f, 0f)))
    }

    @Test
    fun aTornPageFallsOutOfSightOnAnyScreen() {
        assertEquals(960f, paper.fall, 0f)
        for (tall in listOf(Paper(336f, 1_100f), Paper(800f, 1_200f), Paper(1_200f, 700f))) {
            // Its upper corner rises as the page tilts by 9 degrees round the middle of its top edge.
            assertTrue("$tall", tall.fall - tall.width / 2 * 0.157f > tall.height + 60f)
        }
    }

    @Test
    fun aPullHoldsAtFirstAndThenComesWithTheFinger() {
        assertEquals(24.5f, PullLook(70f).drop, 0.01f)
        assertEquals(52.5f, PullLook(150f).drop, 0.01f)
        assertEquals("one for one past the tear", 80f, PullLook(230f).drop - PullLook(150f).drop, 0.01f)
        assertEquals(1.5f, PullLook(150f).tilt, 0.01f)
        assertEquals(listOf(0, 11, 24, 24), listOf(0f, 70f, 150f, 230f).map { PullLook(it).tornHoles })
        assertEquals(listOf(false, false, true), listOf(0f, 149f, 150f).map { PullLook(it).isReady })
    }

    @Test
    fun oneFingerHasOneJob() {
        fun move(touch: Touch, x: Float, y: Float, held: Boolean = false, canPull: Boolean = true, canTurn: Boolean = true) =
            padMove(touch, Spot(x, y), slop = 8f, isHeld = held, canPull = canPull, canTurn = canTurn)

        assertEquals(PadMove.Undecided, move(Touch.Page, 5f, 5f))
        assertEquals(PadMove.Turn, move(Touch.Page, -9f, 3f))
        assertEquals("scrolling", PadMove.Other, move(Touch.Page, -3f, 9f))
        assertEquals("selecting", PadMove.Other, move(Touch.Page, -9f, 3f, held = true))
        assertEquals("the keyboard is up", PadMove.Other, move(Touch.Page, -9f, 3f, canTurn = false))
        assertEquals(PadMove.Pull, move(Touch.Strip, 3f, 9f))
        assertEquals("only down", PadMove.Other, move(Touch.Strip, 3f, -9f))
        assertEquals(PadMove.Other, move(Touch.Strip, 9f, 3f))
        assertEquals(PadMove.Other, move(Touch.Strip, 3f, 9f, canPull = false))
        assertEquals(PadMove.Pull, move(Touch.Strip, 3f, 9f, held = true))
        assertEquals(PadMove.Pull, move(Touch.Edge, 3f, 9f))
        assertEquals("selecting", PadMove.Other, move(Touch.Edge, 3f, 9f, held = true))
        assertEquals("scrolling", PadMove.Other, move(Touch.Edge, 3f, -9f))
        assertEquals(PadMove.Turn, move(Touch.Edge, -9f, 3f))
        assertEquals(PadMove.Turn, move(Touch.Corner, 1f, -9f))
    }

    @Test
    fun aPinchHoldsAtTheUsualSizeAndStopsAtBothEnds() {
        assertEquals(1.25f, pinched(1f, 100f, 125f), 0f)
        assertEquals(1f, pinched(1f, 100f, 103f), 0f)
        assertEquals(1f, pinched(1.2f, 100f, 84f), 0f)
        assertEquals(1.45f, pinched(1f, 100f, 500f), 0f)
        assertEquals(0.9f, pinched(1f, 100f, 10f), 0f)
        assertNotNull(pinched(1f, 0f, 0f))
    }
}
