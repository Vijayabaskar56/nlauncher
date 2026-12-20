package com.vijayabaskar.nlauncher.ui

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import com.vijayabaskar.nlauncher.search.ResultFilter
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.v2Glyph

/** Line glyphs for the filter button, the eye and the kinds a filter names. */
internal object FilterGlyphs {
    /** A funnel: the filter button. */
    val Filter: ImageVector = v2Glyph("filter") {
        moveTo(4f, 5f)
        lineTo(20f, 5f)
        lineTo(14f, 12.5f)
        lineTo(14f, 18.5f)
        lineTo(10f, 20f)
        lineTo(10f, 12.5f)
        close()
    }

    /** An open eye: hidden items are showing. */
    val Eye: ImageVector = v2Glyph("eye") {
        moveTo(3f, 12f)
        curveTo(5.5f, 7.5f, 8.5f, 5.5f, 12f, 5.5f)
        curveTo(15.5f, 5.5f, 18.5f, 7.5f, 21f, 12f)
        curveTo(18.5f, 16.5f, 15.5f, 18.5f, 12f, 18.5f)
        curveTo(8.5f, 18.5f, 5.5f, 16.5f, 3f, 12f)
        close()
        ring(12f, 12f, 3f)
    }

    /** An eye with a slash: hidden items stay hidden. */
    val EyeOff: ImageVector = SettingRowGlyphs.Hidden

    /** A square with an arrow leaving its corner: an app's shortcut. */
    val Shortcut: ImageVector = v2Glyph("filter_shortcut") {
        moveTo(11f, 4.5f)
        lineTo(6.5f, 4.5f)
        arcToRelative(2f, 2f, 0f, false, false, -2f, 2f)
        lineTo(4.5f, 17.5f)
        arcToRelative(2f, 2f, 0f, false, false, 2f, 2f)
        lineTo(17.5f, 19.5f)
        arcToRelative(2f, 2f, 0f, false, false, 2f, -2f)
        lineTo(19.5f, 13f)
        moveTo(14f, 4.5f)
        lineTo(19.5f, 4.5f)
        lineTo(19.5f, 10f)
        moveTo(19.5f, 4.5f)
        lineTo(11.5f, 12.5f)
    }

    /** A padlock: a locked private space. */
    val Lock: ImageVector = SettingRowGlyphs.Lock

    /** Four tiles: the grid layout. */
    val Grid: ImageVector = V2Glyphs.Grid

    /** Three lines with a dot each: the list layout. */
    val List: ImageVector = v2Glyph("layout_list") {
        moveTo(9f, 6.5f)
        lineTo(20f, 6.5f)
        moveTo(9f, 12f)
        lineTo(20f, 12f)
        moveTo(9f, 17.5f)
        lineTo(20f, 17.5f)
        ring(5f, 6.5f, 1f)
        ring(5f, 12f, 1f)
        ring(5f, 17.5f, 1f)
    }

    fun of(filter: ResultFilter): ImageVector = when (filter) {
        ResultFilter.Apps -> V2Glyphs.Grid
        ResultFilter.Shortcuts -> Shortcut
        ResultFilter.Contacts -> V2Glyphs.Contact
        ResultFilter.Events -> V2Glyphs.Calendar
        ResultFilter.Files -> V2Glyphs.Document
        ResultFilter.Settings -> V2Glyphs.Settings
        ResultFilter.Articles -> V2Glyphs.Book
        ResultFilter.Websites -> V2Glyphs.Globe
        ResultFilter.Places -> V2Glyphs.Map
        ResultFilter.Actions -> SettingRowGlyphs.Bolt
    }
}

/** A full circle of radius [r] around ([cx], [cy]). */
private fun PathBuilder.ring(cx: Float, cy: Float, r: Float) {
    moveTo(cx - r, cy)
    arcToRelative(r, r, 0f, true, true, r * 2f, 0f)
    arcToRelative(r, r, 0f, true, true, -r * 2f, 0f)
    close()
}
