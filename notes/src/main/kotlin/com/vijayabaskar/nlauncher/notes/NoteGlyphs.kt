package com.vijayabaskar.nlauncher.notes

import androidx.compose.ui.graphics.vector.ImageVector
import com.vijayabaskar.nlauncher.ui.components.v2Glyph

/** The writing signs only this app needs, in the kit's line. */
internal object NoteGlyphs {
    val Text: ImageVector = v2Glyph("text") {
        moveTo(5.5f, 8f); lineTo(5.5f, 5.5f); lineTo(18.5f, 5.5f); lineTo(18.5f, 8f)
        moveTo(12f, 5.5f); lineTo(12f, 18.5f); moveTo(9.5f, 18.5f); lineTo(14.5f, 18.5f)
    }
    val Heading: ImageVector = v2Glyph("heading") {
        moveTo(6.5f, 5.5f); lineTo(6.5f, 18.5f); moveTo(17.5f, 5.5f); lineTo(17.5f, 18.5f); moveTo(6.5f, 12f); lineTo(17.5f, 12f)
    }
    val InlineCode: ImageVector = v2Glyph("inline code") {
        moveTo(8.5f, 7f); lineTo(3.5f, 12f); lineTo(8.5f, 17f); moveTo(15.5f, 7f); lineTo(20.5f, 12f); lineTo(15.5f, 17f)
    }
    val Quote: ImageVector = v2Glyph("quote") {
        moveTo(5f, 5.5f); lineTo(5f, 18.5f); moveTo(9.5f, 8f); lineTo(19.5f, 8f); moveTo(9.5f, 12f); lineTo(19.5f, 12f); moveTo(9.5f, 16f); lineTo(15.5f, 16f)
    }
    val Link: ImageVector = v2Glyph("link") {
        moveTo(10f, 14f); lineTo(14f, 10f)
        moveTo(11f, 7.5f); lineTo(13f, 5.5f); curveTo(16f, 2.8f, 21.2f, 8f, 18.5f, 11f); lineTo(16.5f, 13f)
        moveTo(13f, 16.5f); lineTo(11f, 18.5f); curveTo(8f, 21.2f, 2.8f, 16f, 5.5f, 13f); lineTo(7.5f, 11f)
    }
    val BulletList: ImageVector = v2Glyph("bullet list") {
        for (y in listOf(6.5f, 12f, 17.5f)) { moveTo(4.6f, y); lineTo(4.7f, y); moveTo(9f, y); lineTo(20f, y) }
    }
    val NumberedList: ImageVector = v2Glyph("numbered list") {
        moveTo(4f, 5.5f); lineTo(5.2f, 4.8f); lineTo(5.2f, 9f)
        moveTo(3.8f, 15.6f); curveTo(4.2f, 14.2f, 6.6f, 14.6f, 6.3f, 16.2f); curveTo(6.1f, 17.2f, 4.4f, 18f, 3.8f, 19.2f); lineTo(6.5f, 19.2f)
        moveTo(10f, 7f); lineTo(20f, 7f); moveTo(10f, 17f); lineTo(20f, 17f)
    }
    val TaskList: ImageVector = v2Glyph("task list") {
        moveTo(3.8f, 6.8f); lineTo(5.3f, 8.3f); lineTo(8f, 5.3f); moveTo(11.5f, 7f); lineTo(20f, 7f)
        moveTo(4f, 14.5f); lineTo(8f, 14.5f); lineTo(8f, 18.5f); lineTo(4f, 18.5f); close(); moveTo(11.5f, 16.5f); lineTo(20f, 16.5f)
    }
    val Undo: ImageVector = v2Glyph("undo", autoMirror = true) {
        moveTo(8.5f, 5f); lineTo(4.5f, 9f); lineTo(8.5f, 13f)
        moveTo(4.5f, 9f); lineTo(14f, 9f); curveTo(21.3f, 9f, 21.3f, 18.5f, 14f, 18.5f); lineTo(9f, 18.5f)
    }
    val Redo: ImageVector = v2Glyph("redo", autoMirror = true) {
        moveTo(15.5f, 5f); lineTo(19.5f, 9f); lineTo(15.5f, 13f)
        moveTo(19.5f, 9f); lineTo(10f, 9f); curveTo(2.7f, 9f, 2.7f, 18.5f, 10f, 18.5f); lineTo(15f, 18.5f)
    }
    val Pin: ImageVector = v2Glyph("pin") {
        moveTo(8.5f, 4.5f); lineTo(15.5f, 4.5f); moveTo(9.5f, 4.5f); lineTo(9.5f, 10.5f); lineTo(6.5f, 14.5f); lineTo(17.5f, 14.5f)
        lineTo(14.5f, 10.5f); lineTo(14.5f, 4.5f); moveTo(12f, 14.5f); lineTo(12f, 20f)
    }
    val Unpin: ImageVector = v2Glyph("unpin") {
        moveTo(8.5f, 4.5f); lineTo(15.5f, 4.5f); moveTo(9.5f, 4.5f); lineTo(9.5f, 10.5f); lineTo(6.5f, 14.5f); lineTo(17.5f, 14.5f)
        lineTo(14.5f, 10.5f); lineTo(14.5f, 4.5f); moveTo(12f, 14.5f); lineTo(12f, 20f); moveTo(4.5f, 5f); lineTo(19.5f, 19.5f)
    }
    val Forward: ImageVector = v2Glyph("forward", autoMirror = true) {
        moveTo(4.5f, 12f); lineTo(19.5f, 12f); moveTo(13.5f, 6f); lineTo(19.5f, 12f); lineTo(13.5f, 18f)
    }
    val Up: ImageVector = v2Glyph("up") { moveTo(12f, 19f); lineTo(12f, 5f); moveTo(6f, 11f); lineTo(12f, 5f); lineTo(18f, 11f) }
    val Down: ImageVector = v2Glyph("down") { moveTo(12f, 5f); lineTo(12f, 19f); moveTo(6f, 13f); lineTo(12f, 19f); lineTo(18f, 13f) }
    /** Sheets that were torn off. */
    val Pile: ImageVector = v2Glyph("pile") {
        for (y in listOf(6.5f, 12f, 17.5f)) {
            moveTo(9f, y); lineTo(20f, y)
            moveTo(4f, y); arcToRelative(1f, 1f, 0f, true, true, 2f, 0f); arcToRelative(1f, 1f, 0f, true, true, -2f, 0f); close()
        }
    }
    val Export: ImageVector = v2Glyph("export") {
        moveTo(4f, 14f); lineTo(4f, 19.5f); lineTo(20f, 19.5f); lineTo(20f, 14f)
        moveTo(12f, 15f); lineTo(12f, 4f); moveTo(8.5f, 7.5f); lineTo(12f, 4f); lineTo(15.5f, 7.5f)
    }
    val Duplicate: ImageVector = v2Glyph("duplicate") {
        moveTo(8f, 8f); lineTo(19f, 8f); lineTo(19f, 20f); lineTo(8f, 20f); close()
        moveTo(5f, 16f); lineTo(5f, 4f); lineTo(16f, 4f)
    }
    val Eye: ImageVector = v2Glyph("eye") {
        moveTo(3f, 12f); curveTo(5.5f, 7.5f, 8.5f, 5.5f, 12f, 5.5f); curveTo(15.5f, 5.5f, 18.5f, 7.5f, 21f, 12f)
        curveTo(18.5f, 16.5f, 15.5f, 18.5f, 12f, 18.5f); curveTo(8.5f, 18.5f, 5.5f, 16.5f, 3f, 12f); close()
        moveTo(9f, 12f); arcToRelative(3f, 3f, 0f, true, true, 6f, 0f); arcToRelative(3f, 3f, 0f, true, true, -6f, 0f); close()
    }
}
