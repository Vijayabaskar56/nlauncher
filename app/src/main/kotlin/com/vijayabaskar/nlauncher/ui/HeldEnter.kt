package com.vijayabaskar.nlauncher.ui

/**
 * Enter in Search. Pressed over results that answer what is typed, it opens their top row; pressed
 * between a keystroke and its results, it is held and opens the top row they bring, once.
 *
 * What [press] reads is plain fields, not snapshot state: Search tells it what is on screen as it
 * composes, and the results a held press waits for compose Search anyway.
 */
internal class HeldEnter(private val nowMs: () -> Long) {
    /** What the field holds, which may be ahead of [query]. */
    private var typed = ""
    private var query = ""
    private var armed: LauncherResult? = null
    private var isAnswered = false
    private var heldUnderKeyboard = false
    private var openedHeldAtMs: Long? = null

    /** Whether a press is waiting for its results. */
    var isHeld = false
        private set

    /** Search shows [query], with [armed] for Enter to open; [isAnswered] once the results are for that query. */
    fun show(query: String, armed: LauncherResult?, isAnswered: Boolean) {
        typed(query)
        this.query = query
        this.armed = armed
        this.isAnswered = isAnswered
    }

    /** The field changed to [text], maybe before Search has composed it. */
    fun typed(text: String) {
        if (text == typed) return
        typed = text
        openedHeldAtMs = null
        drop()
    }

    /**
     * What the press opens now, or null when there is nothing to open or its results are still to come.
     * A press repeated because the first seemed to do nothing opens nothing if that one just has.
     */
    fun press(isKeyboardUp: Boolean): LauncherResult? {
        if (openedHeldAtMs?.let { at -> nowMs() - at < RepeatedPressMs } == true) return null
        if (isAnswered && typed == query) return armed
        isHeld = true
        heldUnderKeyboard = isKeyboardUp
        return null
    }

    /**
     * What a held press opens, now that Search has composed: null until its results are in. Results
     * with nothing to open end the wait, so a card that lands seconds later opens nothing. So does
     * Back, which reaches Search only as the keyboard going down.
     */
    fun takeHeld(isKeyboardUp: Boolean): LauncherResult? {
        if (heldUnderKeyboard && !isKeyboardUp) drop()
        if (!isHeld || !isAnswered) return null
        drop()
        if (armed != null) openedHeldAtMs = nowMs()
        return armed
    }

    fun drop() {
        isHeld = false
    }

    private companion object {
        /** How soon after a held press opened something another one is still the same request. */
        const val RepeatedPressMs = 500L
    }
}
