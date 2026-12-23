package com.vijayabaskar.nlauncher.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** What the one line over the search field shows. */
enum class FieldLine {
    /** Nothing is typed: the line takes no height. */
    Hidden,

    /**
     * The first letter is typed and its results are still to come. The line has its height but stays
     * empty, since the filters would show for a frame and give way to the query's actions.
     */
    Waiting,
    Actions,
    Filters,
}

/** What the button at the end of the line does. */
enum class FieldLineButton { ShowFilters, ShowActions, OpenSheet }

/**
 * The line for [query]: its quick actions first, and the filters when it has none or the user
 * [wantsFilters]. Without filters to offer ([hasFilters]) only actions ever show.
 */
fun fieldLine(query: String, mode: SearchListMode, hasActions: Boolean, hasFilters: Boolean, wantsFilters: Boolean): FieldLine = when {
    query.isBlank() -> FieldLine.Hidden
    !hasFilters -> if (hasActions) FieldLine.Actions else FieldLine.Hidden
    mode == SearchListMode.Browse -> FieldLine.Waiting
    hasActions && !wantsFilters -> FieldLine.Actions
    else -> FieldLine.Filters
}

/** With actions to swap with, the button swaps the line; without them it opens the filter sheet. */
fun fieldLineButton(line: FieldLine, hasActions: Boolean): FieldLineButton = when {
    line == FieldLine.Actions -> FieldLineButton.ShowFilters
    line == FieldLine.Filters && hasActions -> FieldLineButton.ShowActions
    else -> FieldLineButton.OpenSheet
}

/**
 * Whether the user asked for the filters in place of the actions. The wish belongs to the query it was
 * made on, so the next keystroke goes back to the actions.
 */
class FieldLineChoice {
    private var filtersFor by mutableStateOf<String?>(null)

    /** What is typed. A plain field, so the callbacks that read it stay the same across keystrokes. */
    private var query = ""

    /** The field changed to [text]; typing back to an earlier query does not bring its wish back. */
    fun typed(text: String) {
        query = text
        if (filtersFor != text) filtersFor = null
    }

    /** Whether Search, now composing [query], shows its filters. */
    fun wantsFilters(query: String): Boolean {
        this.query = query
        return filtersFor == query
    }

    /** Also for a tap on a filter: it can bring actions back, which must not take the filters' place under the finger. */
    fun showFilters() {
        filtersFor = query
    }

    fun showActions() {
        filtersFor = null
    }
}
