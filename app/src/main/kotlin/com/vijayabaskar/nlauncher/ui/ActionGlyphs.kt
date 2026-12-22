package com.vijayabaskar.nlauncher.ui

import androidx.compose.ui.graphics.vector.ImageVector

/** The action panel's line glyphs that the kit has no twin for, drawn on the palette's 24-unit grid. */
internal object ActionGlyphs {
    val Open: ImageVector = glyph("action-open") {
        moveTo(7f, 17f)
        lineTo(17f, 7f)
        moveTo(9f, 7f)
        lineTo(17f, 7f)
        lineTo(17f, 15f)
    }

    /** The kit's star struck through, so removing reads differently from adding at a glance. */
    val Unfavourite: ImageVector = glyph("action-unfavourite") {
        moveTo(12f, 3.8f)
        lineTo(14.5f, 9f)
        lineTo(20.2f, 9.7f)
        lineTo(16f, 13.6f)
        lineTo(17.2f, 19.3f)
        lineTo(12f, 16.5f)
        lineTo(6.8f, 19.3f)
        lineTo(8f, 13.6f)
        lineTo(3.8f, 9.7f)
        lineTo(9.5f, 9f)
        close()
        moveTo(4f, 4f)
        lineTo(20f, 20f)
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
}
