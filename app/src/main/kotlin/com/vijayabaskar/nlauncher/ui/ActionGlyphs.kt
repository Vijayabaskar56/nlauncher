package com.vijayabaskar.nlauncher.ui

import androidx.compose.ui.graphics.vector.ImageVector
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs

/** The kit glyphs that stand for what the action panel does to a result. */
internal object ActionGlyphs {
    val Open: ImageVector get() = V2Glyphs.ArrowUpRight

    /** The star struck through, so removing reads differently from adding at a glance. */
    val Unfavourite: ImageVector get() = V2Glyphs.StarOff

    val Hide: ImageVector get() = V2Glyphs.EyeOff

    val Uninstall: ImageVector get() = V2Glyphs.Trash
}
