package com.vijayabaskar.nlauncher.ui

import androidx.compose.ui.graphics.vector.ImageVector
import com.vijayabaskar.nlauncher.commands.Calculation
import com.vijayabaskar.nlauncher.commands.Command
import com.vijayabaskar.nlauncher.commands.Conversion
import com.vijayabaskar.nlauncher.commands.CurrencyConversion
import com.vijayabaskar.nlauncher.commands.OpenLink
import com.vijayabaskar.nlauncher.commands.WebSearch
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs

/** Line glyphs for command rows, drawn on the palette's 24-unit grid. */
internal object CommandGlyphs {
    /** Plus over equals. */
    val Calculator: ImageVector = glyph("command-calculator") {
        moveTo(12f, 4f)
        lineTo(12f, 12f)
        moveTo(8f, 8f)
        lineTo(16f, 8f)
        moveTo(7f, 16f)
        lineTo(17f, 16f)
        moveTo(7f, 20f)
        lineTo(17f, 20f)
    }

    /** Two arrows, one each way. */
    val Conversion: ImageVector = glyph("command-conversion") {
        moveTo(4f, 8f)
        lineTo(20f, 8f)
        moveTo(16f, 4f)
        lineTo(20f, 8f)
        lineTo(16f, 12f)
        moveTo(20f, 16f)
        lineTo(4f, 16f)
        moveTo(8f, 12f)
        lineTo(4f, 16f)
        lineTo(8f, 20f)
    }

    /** A globe: a circle, its equator and one meridian. */
    val Web: ImageVector = glyph("command-web") {
        moveTo(12f, 4f)
        arcToRelative(8f, 8f, 0f, true, true, 0f, 16f)
        arcToRelative(8f, 8f, 0f, true, true, 0f, -16f)
        moveTo(4f, 12f)
        lineTo(20f, 12f)
        moveTo(12f, 4f)
        arcToRelative(4f, 8f, 0f, true, true, 0f, 16f)
        arcToRelative(4f, 8f, 0f, true, true, 0f, -16f)
    }

    /** Two chain links. */
    val Link: ImageVector = glyph("command-link") {
        moveTo(10f, 14f)
        lineTo(14f, 10f)
        moveTo(11f, 7f)
        lineTo(13f, 5f)
        arcToRelative(4.2f, 4.2f, 0f, false, true, 6f, 6f)
        lineTo(17f, 13f)
        moveTo(13f, 17f)
        lineTo(11f, 19f)
        arcToRelative(4.2f, 4.2f, 0f, false, true, -6f, -6f)
        lineTo(7f, 11f)
    }

    fun forCommand(command: Command): ImageVector = when (command) {
        is Calculation -> Calculator
        is Conversion -> Conversion
        is CurrencyConversion -> V2Glyphs.Bank
        is WebSearch -> Web
        is OpenLink -> Link
    }
}
