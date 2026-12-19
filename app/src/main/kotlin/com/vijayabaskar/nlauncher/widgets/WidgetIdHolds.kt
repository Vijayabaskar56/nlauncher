package com.vijayabaskar.nlauncher.widgets

/**
 * Host ids the launcher owns while the stored list does not name them: from allocation until an
 * add's write lands, and through a removal's Undo window. Reconciling never frees a held id, and
 * freeing an id releases it. A hold left on an id the list now names is harmless, since stored
 * ids are never freed as unknown either.
 */
class WidgetIdHolds {
    private val held = mutableSetOf<Int>()

    @Synchronized
    fun hold(appWidgetId: Int) {
        held += appWidgetId
    }

    @Synchronized
    fun release(appWidgetId: Int) {
        held -= appWidgetId
    }

    @Synchronized
    fun snapshot(): Set<Int> = held.toSet()
}
