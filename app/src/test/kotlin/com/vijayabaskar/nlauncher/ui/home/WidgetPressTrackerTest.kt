package com.vijayabaskar.nlauncher.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetPressTrackerTest {
    private val slop = 10f

    private fun pressed(): WidgetPressTracker = WidgetPressTracker(slop).also { it.onDown(100f, 100f) }

    @Test
    fun aTapLeavesEveryEventToTheWidget() {
        val tracker = pressed()
        assertTrue(tracker.isWaiting)
        assertEquals(WidgetPressStep.Ignore, tracker.onMove(102f, 101f))
        assertEquals(WidgetPressStep.Ignore, tracker.onUp())
    }

    @Test
    fun movingPastSlopBeforeTheLongPressHandsTheGestureToThePageOrWidget() {
        val tracker = pressed()
        assertEquals(WidgetPressStep.Ignore, tracker.onMove(100f, 130f))
        assertFalse(tracker.isWaiting)
        assertFalse("a released press can no longer arm", tracker.onLongPress(canStart = true))
        assertEquals(WidgetPressStep.Ignore, tracker.onMove(100f, 200f))
        assertEquals(WidgetPressStep.Ignore, tracker.onUp())
    }

    @Test
    fun aHeldPressArmsAndClaimsEveryLaterEvent() {
        val tracker = pressed()
        assertTrue(tracker.onLongPress(canStart = true))
        assertTrue(tracker.isHeld)
        assertEquals(WidgetPressStep.Claim, tracker.onMove(103f, 104f))
    }

    @Test
    fun releasingAnArmedPressWithoutMovingOpensTheMenu() {
        val tracker = pressed()
        tracker.onLongPress(canStart = true)
        assertEquals(WidgetPressStep.OpenMenu, tracker.onUp())
        assertFalse(tracker.isHeld)
    }

    @Test
    fun movingAnArmedPressPastSlopStartsTheDragThenMovesIt() {
        val tracker = pressed()
        tracker.onLongPress(canStart = true)
        assertEquals(WidgetPressStep.StartDrag, tracker.onMove(100f, 140f))
        tracker.onDragStarted(owned = true)
        assertEquals(WidgetPressStep.DragMove, tracker.onMove(100f, 180f))
        assertEquals(WidgetPressStep.EndDrag, tracker.onUp())
    }

    @Test
    fun aRefusedDragStartDropsThePress() {
        val tracker = pressed()
        tracker.onLongPress(canStart = true)
        assertEquals(WidgetPressStep.StartDrag, tracker.onMove(100f, 140f))
        tracker.onDragStarted(owned = false)
        assertFalse(tracker.isHeld)
        assertEquals(WidgetPressStep.Ignore, tracker.onMove(100f, 180f))
        assertEquals(WidgetPressStep.Ignore, tracker.onUp())
    }

    @Test
    fun aLongPressWhileAnotherDragRunsDoesNotArm() {
        val tracker = pressed()
        assertFalse(tracker.onLongPress(canStart = false))
        assertEquals(WidgetPressStep.Ignore, tracker.onMove(100f, 140f))
        assertEquals(WidgetPressStep.Ignore, tracker.onUp())
    }

    @Test
    fun aCancelDuringADragCancelsItAndOnlyThen() {
        val dragging = pressed()
        dragging.onLongPress(canStart = true)
        dragging.onMove(100f, 140f)
        dragging.onDragStarted(owned = true)
        assertEquals(WidgetPressStep.CancelDrag, dragging.onCancel())
        assertEquals(WidgetPressStep.Ignore, dragging.onCancel())

        val armed = pressed()
        armed.onLongPress(canStart = true)
        assertEquals(WidgetPressStep.Release, armed.onCancel())
        assertFalse(armed.isHeld)

        assertEquals(WidgetPressStep.Ignore, pressed().onCancel())
    }

    @Test
    fun claimingStepsAreTheOnesThatConsumeTheTouch() {
        assertTrue(WidgetPressStep.Claim.consumes)
        assertTrue(WidgetPressStep.StartDrag.consumes)
        assertTrue(WidgetPressStep.DragMove.consumes)
        assertTrue(WidgetPressStep.OpenMenu.consumes)
        assertTrue(WidgetPressStep.EndDrag.consumes)
        assertFalse(WidgetPressStep.Ignore.consumes)
    }
}
