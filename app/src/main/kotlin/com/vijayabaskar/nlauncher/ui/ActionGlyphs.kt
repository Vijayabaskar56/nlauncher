package com.vijayabaskar.nlauncher.ui

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder

/** Line glyphs for the action panel and the tag editor, drawn on the palette's 24-unit grid. */
internal object ActionGlyphs {
    val Open: ImageVector = glyph("action-open") {
        moveTo(7f, 17f)
        lineTo(17f, 7f)
        moveTo(9f, 7f)
        lineTo(17f, 7f)
        lineTo(17f, 15f)
    }

    /** Two sheets, one behind the other. */
    val Copy: ImageVector = glyph("action-copy") {
        moveTo(9f, 9f)
        lineTo(19f, 9f)
        lineTo(19f, 20f)
        lineTo(9f, 20f)
        close()
        moveTo(15f, 9f)
        lineTo(15f, 4f)
        lineTo(5f, 4f)
        lineTo(5f, 15f)
        lineTo(9f, 15f)
    }

    val Favourite: ImageVector = glyph("action-favourite") { star() }

    /** The star struck through, so removing reads differently from adding at a glance. */
    val Unfavourite: ImageVector = glyph("action-unfavourite") {
        star()
        moveTo(4f, 4f)
        lineTo(20f, 20f)
    }

    val Tag: ImageVector = glyph("action-tag") {
        moveTo(4f, 4f)
        lineTo(11f, 4f)
        lineTo(20f, 13f)
        lineTo(13f, 20f)
        lineTo(4f, 11f)
        close()
        moveTo(8f, 7f)
        arcToRelative(1f, 1f, 0f, true, true, 0f, 2f)
        arcToRelative(1f, 1f, 0f, true, true, 0f, -2f)
    }

    val Customise: ImageVector = glyph("action-customise") {
        moveTo(4f, 20f)
        lineTo(4f, 16f)
        lineTo(15f, 5f)
        lineTo(19f, 9f)
        lineTo(8f, 20f)
        close()
        moveTo(12.5f, 7.5f)
        lineTo(16.5f, 11.5f)
    }

    val Hide: ImageVector = glyph("action-hide") {
        moveTo(2.5f, 12f)
        curveTo(5f, 7.5f, 8.5f, 5.5f, 12f, 5.5f)
        curveTo(15.5f, 5.5f, 19f, 7.5f, 21.5f, 12f)
        curveTo(19f, 16.5f, 15.5f, 18.5f, 12f, 18.5f)
        curveTo(8.5f, 18.5f, 5f, 16.5f, 2.5f, 12f)
        close()
        moveTo(12f, 9f)
        arcToRelative(3f, 3f, 0f, true, true, 0f, 6f)
        arcToRelative(3f, 3f, 0f, true, true, 0f, -6f)
        moveTo(4f, 4f)
        lineTo(20f, 20f)
    }

    val Info: ImageVector = glyph("action-info") {
        moveTo(12f, 3f)
        arcToRelative(9f, 9f, 0f, true, true, 0f, 18f)
        arcToRelative(9f, 9f, 0f, true, true, 0f, -18f)
        moveTo(12f, 11f)
        lineTo(12f, 16.5f)
        // A zero-length stroke with round caps draws the dot.
        moveTo(12f, 7.5f)
        lineTo(12f, 7.5f)
    }

    val Uninstall: ImageVector = glyph("action-uninstall") {
        moveTo(4f, 7f)
        lineTo(20f, 7f)
        moveTo(9f, 7f)
        lineTo(9f, 4.5f)
        lineTo(15f, 4.5f)
        lineTo(15f, 7f)
        moveTo(6f, 7f)
        lineTo(7f, 20f)
        lineTo(17f, 20f)
        lineTo(18f, 7f)
        moveTo(10f, 11f)
        lineTo(10f, 16f)
        moveTo(14f, 11f)
        lineTo(14f, 16f)
    }

    val Add: ImageVector = glyph("action-add") {
        moveTo(12f, 5f)
        lineTo(12f, 19f)
        moveTo(5f, 12f)
        lineTo(19f, 12f)
    }
}

private fun PathBuilder.star() {
    moveTo(12f, 3.5f)
    lineTo(14.6f, 9f)
    lineTo(20.5f, 9.6f)
    lineTo(16f, 13.6f)
    lineTo(17.3f, 19.5f)
    lineTo(12f, 16.5f)
    lineTo(6.7f, 19.5f)
    lineTo(8f, 13.6f)
    lineTo(3.5f, 9.6f)
    lineTo(9.4f, 9f)
    close()
}
