package com.vijayabaskar.nlauncher.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReorderRulesTest {
    private val abcd = ListOrder(listOf("a", "b", "c", "d"))

    // Which place a held row is over

    @Test
    fun aRowTakesTheNextPlaceOnceItIsHalfWayThere() {
        val others = listOf(50f, 50f, 50f)

        assertEquals(0, slotFor(heldTop = 0f, otherHeights = others, gap = 0f))
        assertEquals(0, slotFor(heldTop = 24f, otherHeights = others, gap = 0f))
        assertEquals(1, slotFor(heldTop = 26f, otherHeights = others, gap = 0f))
        assertEquals(2, slotFor(heldTop = 110f, otherHeights = others, gap = 0f))
        assertEquals(3, slotFor(heldTop = 150f, otherHeights = others, gap = 0f))
    }

    @Test
    fun aRowDraggedPastEitherEndTakesTheEndPlace() {
        val others = listOf(50f, 50f)

        assertEquals(0, slotFor(heldTop = -400f, otherHeights = others, gap = 1f))
        assertEquals(2, slotFor(heldTop = 4_000f, otherHeights = others, gap = 1f))
    }

    @Test
    fun aTallRowIsPassedAtHalfItsOwnHeight() {
        // A 90 high row, then a 52 high one.
        val others = listOf(90f, 52f)

        assertEquals(0, slotFor(heldTop = 44f, otherHeights = others, gap = 0f))
        assertEquals(1, slotFor(heldTop = 46f, otherHeights = others, gap = 0f))
        assertEquals(1, slotFor(heldTop = 115f, otherHeights = others, gap = 0f))
        assertEquals(2, slotFor(heldTop = 117f, otherHeights = others, gap = 0f))
    }

    @Test
    fun theOnlyRowStaysInPlace() {
        assertEquals(0, slotFor(heldTop = 300f, otherHeights = emptyList(), gap = 1f))
        assertEquals(0f, lastSlotTop(emptyList(), gap = 1f), 0f)
    }

    @Test
    fun theLastPlaceStartsBelowEveryOtherRowAndItsGap() {
        assertEquals(103f, lastSlotTop(listOf(50f, 51f), gap = 1f), 0f)
    }

    // One drag, one move

    @Test
    fun aDragOverSeveralRowsIsOneMove() {
        val dragged = abcd.lifted("a").heldAt(1).heldAt(2).heldAt(3)
        assertEquals(listOf("b", "c", "d", "a"), dragged.shown)

        val (dropped, move) = dragged.dropped()

        assertEquals(ListMove(key = "a", by = 3, after = "d"), move)
        assertNull(dropped.held)
        assertEquals(listOf("b", "c", "d", "a"), dropped.shown)
    }

    @Test
    fun aRowMovedToTheTopFollowsNothing() {
        val (_, move) = abcd.lifted("c").heldAt(0).dropped()

        assertEquals(ListMove(key = "c", by = -2, after = null), move)
    }

    @Test
    fun aRowPutBackWhereItWasIsNoMove() {
        val (dropped, move) = abcd.lifted("b").heldAt(3).heldAt(1).dropped()

        assertNull(move)
        assertEquals(abcd, dropped)
    }

    @Test
    fun aCancelledDragPutsTheRowBack() {
        assertEquals(abcd, abcd.lifted("b").heldAt(3).cancelled())
    }

    @Test
    fun aRowThatIsNotInTheListCannotBeLifted() {
        assertEquals(abcd, abcd.lifted("z"))
        assertEquals(abcd, abcd.heldAt(2))
        assertEquals(abcd to null, abcd.dropped())
    }

    @Test
    fun aSecondRowCannotBeLiftedWhileOneIsHeld() {
        val held = abcd.lifted("a")

        assertEquals(held, held.lifted("b"))
    }

    // Ahead of the store, which answers a few frames late

    @Test
    fun theNewOrderHoldsUntilTheStoreAnswers() {
        val (dropped, _) = abcd.lifted("a").heldAt(3).dropped()

        val waiting = dropped.storedIs(listOf("a", "b", "c", "d"))
        assertEquals(listOf("b", "c", "d", "a"), waiting.shown)

        val answered = waiting.storedIs(listOf("b", "c", "d", "a"))
        assertEquals(ListOrder(listOf("b", "c", "d", "a")), answered)
    }

    @Test
    fun aSecondMoveIsNotUndoneByTheAnswerToTheFirst() {
        val (first, _) = abcd.lifted("a").heldAt(3).dropped()
        val (second, move) = first.lifted("b").heldAt(1).dropped()
        assertEquals(ListMove(key = "b", by = 1, after = "c"), move)

        val halfAnswered = second.storedIs(listOf("b", "c", "d", "a"))
        assertEquals("the first answer leaves the second move on screen", listOf("c", "b", "d", "a"), halfAnswered.shown)

        assertEquals(ListOrder(listOf("c", "b", "d", "a")), halfAnswered.storedIs(listOf("c", "b", "d", "a")))
    }

    @Test
    fun aStoreThatAnswersSomethingElseWins() {
        val (dropped, _) = abcd.lifted("a").heldAt(3).dropped()

        assertEquals(ListOrder(listOf("d", "c", "b", "a")), dropped.storedIs(listOf("d", "c", "b", "a")))
    }

    // The list changes under a held row

    @Test
    fun anAnswerDuringTheNextDragLeavesTheHeldRowUnderTheFinger() {
        val (first, _) = abcd.lifted("a").heldAt(3).dropped()
        val dragging = first.lifted("c").heldAt(0)
        assertEquals(listOf("c", "b", "d", "a"), dragging.shown)

        val answered = dragging.storedIs(listOf("b", "c", "d", "a"))

        assertEquals(listOf("c", "b", "d", "a"), answered.shown)
        assertEquals(ListMove(key = "c", by = -1, after = null), answered.dropped().second)
    }

    @Test
    fun aRowAddedDuringADragLeavesTheHeldRowInItsPlace() {
        val changed = abcd.lifted("a").heldAt(2).storedIs(listOf("a", "b", "c", "d", "e"))

        assertEquals(listOf("b", "c", "a", "d", "e"), changed.shown)
        assertEquals(ListMove(key = "a", by = 2, after = "c"), changed.dropped().second)
    }

    @Test
    fun aRowRemovedDuringADragShortensTheMove() {
        val changed = abcd.lifted("a").heldAt(3).storedIs(listOf("a", "b", "c"))

        assertEquals(listOf("b", "c", "a"), changed.shown)
        assertEquals(ListMove(key = "a", by = 2, after = "c"), changed.dropped().second)
    }

    @Test
    fun theHeldRowGoingAwayEndsTheDrag() {
        val changed = abcd.lifted("b").heldAt(3).storedIs(listOf("a", "c", "d"))

        assertEquals(ListOrder(listOf("a", "c", "d")), changed)
    }

    // Scrolling near an edge

    private fun speedAt(fingerY: Float) =
        edgeScrollSpeed(fingerY = fingerY, viewportTop = 100f, viewportBottom = 900f, band = 80f, maxSpeed = 1_000f)

    @Test
    fun aFingerAwayFromTheEdgesScrollsNothing() {
        assertEquals(0f, speedAt(500f), 0f)
        assertEquals(0f, speedAt(180f), 0f)
        assertEquals(0f, speedAt(820f), 0f)
    }

    @Test
    fun theNearerTheEdgeTheFasterThePageScrolls() {
        assertEquals(-500f, speedAt(140f), 0.01f)
        assertEquals(500f, speedAt(860f), 0.01f)
        assertTrue(speedAt(880f) > speedAt(860f))
    }

    @Test
    fun aFingerPastTheEdgeScrollsAtFullSpeed() {
        assertEquals(-1_000f, speedAt(0f), 0f)
        assertEquals(1_000f, speedAt(1_200f), 0f)
    }

    @Test
    fun inAShortWindowTheEdgesNeverMeet() {
        val middle = edgeScrollSpeed(fingerY = 50f, viewportTop = 0f, viewportBottom = 100f, band = 80f, maxSpeed = 1_000f)

        assertEquals(0f, middle, 0f)
    }

    // Rows on their way out

    @Test
    fun aRowOnItsWayOutKeepsItsPlaceAmongTheOthers() {
        assertEquals(listOf("a", "b", "c"), withLeaving(shown = listOf("a", "b", "c"), live = listOf("a", "c")))
        assertEquals(listOf("a", "b", "c"), withLeaving(shown = listOf("a", "b", "c"), live = listOf("b", "c")))
        assertEquals(listOf("a", "b"), withLeaving(shown = listOf("a", "b"), live = emptyList()))
    }

    @Test
    fun severalRowsOnTheirWayOutKeepTheirOrder() {
        assertEquals(listOf("a", "b", "c", "d"), withLeaving(shown = listOf("a", "b", "c", "d"), live = listOf("a", "d")))
    }

    @Test
    fun aNewRowTakesItsOwnPlace() {
        assertEquals(listOf("a", "x", "b"), withLeaving(shown = listOf("a", "b"), live = listOf("a", "x", "b")))
    }

    @Test
    fun rowsThatMovedCarryTheOnesLeavingAfterThem() {
        assertEquals(listOf("c", "a", "b"), withLeaving(shown = listOf("a", "b", "c"), live = listOf("c", "a")))
    }
}
