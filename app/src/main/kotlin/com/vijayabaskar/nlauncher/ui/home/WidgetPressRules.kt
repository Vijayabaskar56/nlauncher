package com.vijayabaskar.nlauncher.ui.home

/*
 * The long press on a hosted widget, as plain Kotlin so it runs in JVM tests. WidgetItems.kt
 * feeds it the touch stream ahead of the widget's own view and the page's gestures.
 */

/** What the widget wrapper does with one touch event. */
internal enum class WidgetPressStep(val consumes: Boolean) {
    /** Leave the event to the widget, the pager and the page gestures. */
    Ignore(false),

    /** The press is armed: take the event so nothing under or around the widget sees it. */
    Claim(true),
    StartDrag(true),
    DragMove(true),
    OpenMenu(true),
    EndDrag(true),
    CancelDrag(false),

    /** An armed press was cancelled before it moved; drop the lift. */
    Release(false),
}

/**
 * One finger on a hosted widget. Before the long-press timeout it takes nothing, so taps, the
 * widget's own scrolling and page swipes behave as usual, and a move past [touchSlop] gives the
 * press up for good. Once the timeout arms it, every later event is claimed: releasing in place
 * opens the widget's menu, and moving past [touchSlop] starts the Home drag.
 */
internal class WidgetPressTracker(private val touchSlop: Float) {
    private enum class Phase { Idle, Pressed, Armed, Dragging, Done }

    private var phase = Phase.Idle
    private var downX = 0f
    private var downY = 0f

    /** True from the long press until the drag or menu ends: the page must not take the finger. */
    val isHeld: Boolean get() = phase == Phase.Armed || phase == Phase.Dragging

    /** True while the finger is down and the press may still arm. */
    val isWaiting: Boolean get() = phase == Phase.Pressed

    fun onDown(x: Float, y: Float) {
        phase = Phase.Pressed
        downX = x
        downY = y
    }

    /** The long-press timeout passed with the finger still down; true when the press armed. */
    fun onLongPress(canStart: Boolean): Boolean {
        if (phase != Phase.Pressed) return false
        phase = if (canStart) Phase.Armed else Phase.Done
        return phase == Phase.Armed
    }

    fun onMove(x: Float, y: Float): WidgetPressStep {
        val dx = x - downX
        val dy = y - downY
        val pastSlop = dx * dx + dy * dy > touchSlop * touchSlop
        return when (phase) {
            Phase.Pressed -> {
                if (pastSlop) phase = Phase.Done
                WidgetPressStep.Ignore
            }
            Phase.Armed -> if (pastSlop) WidgetPressStep.StartDrag else WidgetPressStep.Claim
            Phase.Dragging -> WidgetPressStep.DragMove
            Phase.Idle, Phase.Done -> WidgetPressStep.Ignore
        }
    }

    /** Whether the Home drag took the [WidgetPressStep.StartDrag] the tracker asked for. */
    fun onDragStarted(owned: Boolean) {
        if (phase != Phase.Armed) return
        phase = if (owned) Phase.Dragging else Phase.Done
    }

    fun onUp(): WidgetPressStep {
        val step = when (phase) {
            Phase.Armed -> WidgetPressStep.OpenMenu
            Phase.Dragging -> WidgetPressStep.EndDrag
            Phase.Idle, Phase.Pressed, Phase.Done -> WidgetPressStep.Ignore
        }
        phase = Phase.Done
        return step
    }

    fun onCancel(): WidgetPressStep {
        val step = when (phase) {
            Phase.Dragging -> WidgetPressStep.CancelDrag
            Phase.Armed -> WidgetPressStep.Release
            Phase.Idle, Phase.Pressed, Phase.Done -> WidgetPressStep.Ignore
        }
        phase = Phase.Done
        return step
    }
}
