package com.vijayabaskar.nlauncher.notes

import androidx.compose.ui.graphics.vector.ImageVector
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs

/** The kit glyphs that stand for what only a note does. */
internal object NoteGlyphs {
    val Text: ImageVector get() = V2Glyphs.Typeface
    val Heading: ImageVector get() = V2Glyphs.Heading
    val InlineCode: ImageVector get() = V2Glyphs.InlineCode
    val Quote: ImageVector get() = V2Glyphs.Quote
    val Link: ImageVector get() = V2Glyphs.Link
    val BulletList: ImageVector get() = V2Glyphs.List
    val NumberedList: ImageVector get() = V2Glyphs.NumberedList
    val TaskList: ImageVector get() = V2Glyphs.TaskList
    val Undo: ImageVector get() = V2Glyphs.Undo
    val Redo: ImageVector get() = V2Glyphs.Redo
    val Pin: ImageVector get() = V2Glyphs.Pin
    val Unpin: ImageVector get() = V2Glyphs.Unpin
    val Forward: ImageVector get() = V2Glyphs.ArrowRight
    val Up: ImageVector get() = V2Glyphs.ArrowUp
    val Down: ImageVector get() = V2Glyphs.ArrowDown

    /** Sheets that were torn off. */
    val Pile: ImageVector get() = V2Glyphs.Layers
    val Export: ImageVector get() = V2Glyphs.Upload
    val Duplicate: ImageVector get() = V2Glyphs.Duplicate
    val Hide: ImageVector get() = V2Glyphs.EyeOff
}
