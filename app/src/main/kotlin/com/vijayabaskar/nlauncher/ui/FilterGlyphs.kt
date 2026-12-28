package com.vijayabaskar.nlauncher.ui

import androidx.compose.ui.graphics.vector.ImageVector
import com.vijayabaskar.nlauncher.search.ResultFilter
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs

/** The kit glyphs for the filter button, the eye, the layouts and the kinds a filter names. */
internal object FilterGlyphs {
    val Filter: ImageVector get() = V2Glyphs.Filter

    /** An open eye: hidden items are showing. */
    val Eye: ImageVector get() = V2Glyphs.Eye

    /** An eye with a slash: hidden items stay hidden. */
    val EyeOff: ImageVector get() = V2Glyphs.EyeOff

    /** A padlock: a locked private space. */
    val Lock: ImageVector get() = V2Glyphs.Lock

    /** Four tiles: the grid layout. */
    val Grid: ImageVector get() = V2Glyphs.Grid

    /** Three lines with a dot each: the list layout. */
    val List: ImageVector get() = V2Glyphs.List

    fun of(filter: ResultFilter): ImageVector = when (filter) {
        ResultFilter.Apps -> V2Glyphs.Grid
        ResultFilter.Shortcuts -> V2Glyphs.Shortcut
        ResultFilter.Contacts -> V2Glyphs.Contact
        ResultFilter.Events -> V2Glyphs.Calendar
        ResultFilter.Files -> V2Glyphs.Document
        ResultFilter.Settings -> V2Glyphs.Settings
        ResultFilter.Articles -> V2Glyphs.Book
        ResultFilter.Websites -> V2Glyphs.Browser
        ResultFilter.Actions -> V2Glyphs.Bolt
        ResultFilter.Notes -> V2Glyphs.Note
    }
}
